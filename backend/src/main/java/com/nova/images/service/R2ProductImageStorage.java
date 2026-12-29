package com.nova.images.service;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

/** Cloudflare R2 adapter for public media and private user documents. Secrets remain server-side. */
@Service
@ConditionalOnProperty(prefix = "nova.images", name = "provider", havingValue = "r2")
public class R2ProductImageStorage implements ProductImageStorage, MediaObjectStorage {
    private static final long STORAGE_WARNING_BYTES = 8L * 1024 * 1024 * 1024;
    private static final long STORAGE_LIMIT_BYTES = 9L * 1024 * 1024 * 1024;
    private static final long USAGE_CACHE_MILLIS = 60_000L;
    @Value("${nova.images.max-image-bytes:5242880}")
    private long maxImageBytes = 5L * 1024 * 1024;
    @Value("${nova.images.read-only:false}")
    private boolean readOnly;
    private final String accountId;
    private final String accessKeyId;
    private final String secretAccessKey;
    private final String endpoint;
    private final String bucket;
    private final String privateBucket;
    private final String publicBaseUrl;
    private final AtomicLong classAOperations = new AtomicLong();
    private final AtomicLong classBOperations = new AtomicLong();
    private volatile UsageSnapshot cachedUsage;
    private volatile S3Client client;
    private volatile S3Presigner presigner;

    public R2ProductImageStorage(@Value("${nova.images.r2.account-id:}") String accountId,
                                 @Value("${nova.images.r2.access-key-id:}") String accessKeyId,
                                 @Value("${nova.images.r2.secret-access-key:}") String secretAccessKey,
                                 @Value("${nova.images.r2.endpoint:}") String endpoint,
                                 @Value("${nova.images.r2.public-bucket:quickcommerce-public}") String bucket,
                                 @Value("${nova.images.r2.private-bucket:}") String privateBucket,
                                 @Value("${nova.images.r2.public-base-url:}") String publicBaseUrl) {
        this.accountId = accountId;
        this.accessKeyId = accessKeyId;
        this.secretAccessKey = secretAccessKey;
        this.endpoint = endpoint;
        this.bucket = bucket;
        this.privateBucket = privateBucket;
        this.publicBaseUrl = publicBaseUrl;
    }

    @Override
    public ProductImageStorage.UploadedImage upload(MultipartFile file, long productId) {
        MediaObjectStorage.StoredObject stored = storePublicImage(file, "products");
        return new ProductImageStorage.UploadedImage(stored.publicUrl(), stored.objectKey());
    }

    @Override
    public synchronized MediaObjectStorage.StoredObject storePublicImage(MultipartFile file, String namespace) {
        requireWritable();
        if (namespace == null || !namespace.matches("products|category-images|brand-logos|beauty-banners|homepage-promotions|review-images")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The media namespace is invalid");
        }
        if (file == null || file.isEmpty() || file.getSize() > maxImageBytes) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image within the configured size limit");
        }
        ImageType type;
        byte[] bytes;
        try {
            bytes = file.getBytes();
            type = detectType(bytes);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The image could not be read");
        }
        requireConfigured(true);
        String digest = sha256(bytes);
        String key = "nova/" + objectPrefix(namespace) + "/" + digest + "." + type.extension();
        try {
            S3Client client = s3();
            try {
                classBOperations.incrementAndGet();
                client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
                return new MediaObjectStorage.StoredObject(bucket, key, publicUrl(key), type.contentType(), bytes.length, digest);
            } catch (S3Exception missing) {
                if (missing.statusCode() != 404) throw missing;
            }
            UsageSnapshot usage = usageSnapshot(false);
            if (usage.totalBytes() + bytes.length > STORAGE_LIMIT_BYTES) {
                throw new ResponseStatusException(HttpStatus.INSUFFICIENT_STORAGE,
                        "R2 public media reached the configured 9 GB application limit");
            }
            client.putObject(PutObjectRequest.builder().bucket(bucket).key(key)
                            .contentType(type.contentType()).contentLength((long) bytes.length)
                            .cacheControl("public, max-age=3600, immutable")
                            .metadata(Map.of("sha256", digest)).build(),
                    RequestBody.fromBytes(bytes));
            classAOperations.incrementAndGet();
            cachedUsage = new UsageSnapshot(usage.objectCount() + 1, usage.totalBytes() + bytes.length,
                    System.currentTimeMillis());
            return new MediaObjectStorage.StoredObject(bucket, key, publicUrl(key), type.contentType(), bytes.length, digest);
        } catch (ResponseStatusException error) {
            throw error;
        } catch (SdkException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "R2 could not store the public media asset");
        }
    }

    @Override
    public MediaObjectStorage.StoredObject storePrivateDocument(MultipartFile file, long ownerUserId) {
        requireWritable();
        if (ownerUserId < 1 || file == null || file.isEmpty() || file.getSize() > 10L * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a PDF or image document up to 10 MB");
        }
        byte[] bytes;
        String contentType;
        String extension;
        try {
            bytes = file.getBytes();
            if (bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-') {
                contentType = "application/pdf";
                extension = "pdf";
            } else {
                ImageType image = detectType(bytes);
                contentType = image.contentType();
                extension = image.extension();
            }
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The document could not be read");
        }
        requireConfigured(false);
        String digest = sha256(bytes);
        String key = "nova/private-documents/" + ownerUserId + "/" + UUID.randomUUID() + "." + extension;
        try {
            s3().putObject(PutObjectRequest.builder().bucket(privateBucket).key(key)
                            .contentType(contentType).contentLength((long) bytes.length)
                            .cacheControl("private, no-store")
                            .metadata(Map.of("sha256", digest)).build(),
                    RequestBody.fromBytes(bytes));
            classAOperations.incrementAndGet();
            return new MediaObjectStorage.StoredObject(privateBucket, key, null, contentType, bytes.length, digest);
        } catch (SdkException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "R2 could not store the private document");
        }
    }

    @Override
    public String privateDownloadUrl(String objectKey, Duration lifetime) {
        requireWritable();
        if (objectKey == null || !objectKey.matches("nova/private-documents/[0-9]+/[a-f0-9-]{36}\\.(pdf|png|jpg|webp)")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The private document key is invalid");
        }
        requireConfigured(false);
        Duration safeLifetime = lifetime == null ? Duration.ofMinutes(3)
                : lifetime.compareTo(Duration.ofMinutes(5)) > 0 ? Duration.ofMinutes(5) : lifetime;
        try {
            PresignedGetObjectRequest signed = presigner().presignGetObject(GetObjectPresignRequest.builder()
                    .signatureDuration(safeLifetime)
                    .getObjectRequest(GetObjectRequest.builder().bucket(privateBucket).key(objectKey)
                            .responseContentDisposition("attachment").build()).build());
            return signed.url().toString();
        } catch (SdkException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "R2 could not authorize the private download");
        }
    }

    private String publicUrl(String key) {
        return publicBaseUrl.replaceAll("/+$", "") + "/" + key;
    }

    @Override
    public byte[] readPublicImage(String objectKey) {
        if (objectKey == null || !objectKey.matches("nova/(brands|categories|products)/[a-f0-9]{64}\\.(png|jpg|webp)")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found");
        }
        requireConfigured(true);
        try {
            classBOperations.incrementAndGet();
            return s3().getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(objectKey).build()).asByteArray();
        } catch (S3Exception error) {
            if (error.statusCode() == 404) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Image storage is unavailable");
        } catch (SdkException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Image storage is unavailable");
        }
    }

    private String objectPrefix(String namespace) {
        return switch (namespace) {
            case "products" -> "products";
            case "category-images" -> "categories";
            case "brand-logos" -> "brands";
            case "beauty-banners" -> "beauty/banners";
            case "homepage-promotions" -> "banners/homepage";
            case "review-images" -> "reviews";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The media namespace is invalid");
        };
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    @Override
    public boolean supportsDelete() {
        return !readOnly;
    }

    @Override
    public void delete(String publicId) {
        deleteObject(publicId);
    }

    @Override
    public void deleteObject(String objectKey) {
        requireWritable();
        if (objectKey == null || !objectKey.matches("nova/(products|categories|brands|beauty/banners|banners/homepage|reviews)/[a-f0-9]{64}\\.(png|jpg|webp)|nova/private-documents/[0-9]+/[a-f0-9-]{36}\\.(pdf|png|jpg|webp)")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The stored R2 image key is invalid");
        }
        boolean privateObject = objectKey.startsWith("nova/private-documents/");
        requireConfigured(!privateObject);
        String targetBucket = privateObject ? privateBucket : bucket;
        try {
            s3().deleteObject(DeleteObjectRequest.builder().bucket(targetBucket).key(objectKey).build());
            classAOperations.incrementAndGet();
            cachedUsage = null;
        } catch (SdkException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "R2 could not remove the managed object");
        }
    }

    private void requireConfigured(boolean needsPublicBaseUrl) {
        boolean missingBucketSettings = needsPublicBaseUrl
                ? bucket.isBlank() || publicBaseUrl.isBlank()
                : privateBucket.isBlank();
        if (accountId.isBlank() || accessKeyId.isBlank() || secretAccessKey.isBlank()
                || endpoint.isBlank() || missingBucketSettings) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "R2 image storage is not fully configured on the server");
        }
    }

    private void requireWritable() {
        if (readOnly) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Media storage is read-only in this environment");
        }
    }

    public synchronized StorageUsage storageUsage() {
        requireConfigured(true);
        try {
            UsageSnapshot usage = usageSnapshot(false);
            return new StorageUsage(bucket, usage.objectCount(), usage.totalBytes(),
                    STORAGE_WARNING_BYTES, STORAGE_LIMIT_BYTES,
                    usage.totalBytes() >= STORAGE_WARNING_BYTES,
                    classAOperations.get(), classBOperations.get(), Instant.now());
        } catch (SdkException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "R2 storage usage could not be read");
        }
    }

    private UsageSnapshot usageSnapshot(boolean refresh) {
        long now = System.currentTimeMillis();
        UsageSnapshot snapshot = cachedUsage;
        if (!refresh && snapshot != null && now - snapshot.checkedAtMillis() < USAGE_CACHE_MILLIS) return snapshot;
        long objects = 0;
        long bytes = 0;
        String continuation = null;
        do {
            ListObjectsV2Request.Builder request = ListObjectsV2Request.builder()
                    .bucket(bucket).maxKeys(1000);
            if (continuation != null) request.continuationToken(continuation);
            ListObjectsV2Response page = s3().listObjectsV2(request.build());
            classAOperations.incrementAndGet();
            List<S3Object> items = page.contents();
            objects += items.size();
            bytes += items.stream().mapToLong(item -> item.size() == null ? 0 : item.size()).sum();
            continuation = Boolean.TRUE.equals(page.isTruncated()) ? page.nextContinuationToken() : null;
            if (Boolean.TRUE.equals(page.isTruncated()) && continuation == null) {
                throw new IllegalStateException("R2 usage listing was truncated without a continuation token");
            }
        } while (continuation != null);
        snapshot = new UsageSnapshot(objects, bytes, System.currentTimeMillis());
        cachedUsage = snapshot;
        return snapshot;
    }

    private S3Client s3() {
        S3Client existing = client;
        if (existing != null) return existing;
        synchronized (this) {
            if (client == null) {
                URI endpointUri;
                try {
                    endpointUri = URI.create(endpoint);
                    if (!"https".equalsIgnoreCase(endpointUri.getScheme()) || endpointUri.getHost() == null) {
                        throw new IllegalArgumentException("R2 endpoint must use HTTPS");
                    }
                } catch (IllegalArgumentException invalidEndpoint) {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "R2 endpoint configuration is invalid");
                }
                client = S3Client.builder().region(Region.of("auto"))
                        .endpointOverride(endpointUri)
                        .credentialsProvider(StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
                        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                        .build();
            }
            return client;
        }
    }

    private S3Presigner presigner() {
        S3Presigner existing = presigner;
        if (existing != null) return existing;
        synchronized (this) {
            if (presigner == null) {
                URI endpointUri = URI.create(endpoint);
                presigner = S3Presigner.builder().region(Region.of("auto"))
                        .endpointOverride(endpointUri)
                        .credentialsProvider(StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
                        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                        .build();
            }
            return presigner;
        }
    }

    @PreDestroy
    public void close() {
        if (client != null) client.close();
        if (presigner != null) presigner.close();
    }

    private ImageType detectType(byte[] bytes) {
        if (bytes.length >= 8 && (bytes[0] & 0xff) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return new ImageType("png", "image/png");
        }
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff) {
            return new ImageType("jpg", "image/jpeg");
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new ImageType("webp", "image/webp");
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a JPEG, PNG, or WebP image");
    }

    private record ImageType(String extension, String contentType) {}
    private record UsageSnapshot(long objectCount, long totalBytes, long checkedAtMillis) {}

    public record StorageUsage(String bucket, long objectCount, long totalBytes,
                               long warningThresholdBytes, long uploadLimitBytes,
                               boolean warningThresholdReached,
                               long classAOperationsSinceRestart,
                               long classBOperationsSinceRestart,
                               Instant checkedAt) {}
}
