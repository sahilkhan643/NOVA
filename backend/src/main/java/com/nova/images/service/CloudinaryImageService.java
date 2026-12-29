package com.nova.images.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@ConditionalOnProperty(prefix = "nova.images", name = "provider", havingValue = "cloudinary", matchIfMissing = true)
public class CloudinaryImageService implements ProductImageStorage {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final ObjectMapper objectMapper;

    public CloudinaryImageService(@Value("${nova.cloudinary.cloud-name:}") String cloudName,
                                  @Value("${nova.cloudinary.api-key:}") String apiKey,
                                  @Value("${nova.cloudinary.api-secret:}") String apiSecret,
                                  ObjectMapper objectMapper) {
        this.cloudName = cloudName;
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
        this.objectMapper = objectMapper;
    }

    @Override
    public ProductImageStorage.UploadedImage upload(MultipartFile file, long productId) {
        if (cloudName.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary is not configured on the server");
        }
        if (!cloudName.matches("[A-Za-z0-9_-]{1,80}")) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary configuration is invalid");
        }
        if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image file up to 5 MB");
        }
        try {
            byte[] bytes = file.getBytes();
            ImageType type = detectType(bytes);
            String boundary = "NOVA-" + UUID.randomUUID();
            String publicId = "nova/products/" + productId;
            byte[] body = multipartBody(boundary, bytes, type, publicId);
            String credentials = Base64.getEncoder().encodeToString((apiKey + ":" + apiSecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.cloudinary.com/v1_1/" + cloudName + "/image/upload"))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Basic " + credentials)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cloudinary rejected the image upload");
            }
            JsonNode result = objectMapper.readTree(response.body());
            String secureUrl = result.path("secure_url").asString("");
            String returnedPublicId = result.path("public_id").asString("");
            if (!secureUrl.startsWith("https://res.cloudinary.com/") || returnedPublicId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cloudinary returned an incomplete image reference");
            }
            return new ProductImageStorage.UploadedImage(secureUrl, returnedPublicId);
        } catch (ResponseStatusException error) {
            throw error;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary upload was interrupted");
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary upload could not be completed");
        }
    }

    private byte[] multipartBody(String boundary, byte[] fileBytes, ImageType type, String publicId) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream(fileBytes.length + 1024);
        write(body, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"product-image." + type.extension() + "\"\r\n");
        write(body, "Content-Type: " + type.contentType() + "\r\n\r\n");
        body.write(fileBytes);
        write(body, "\r\n");
        writeField(body, boundary, "public_id", publicId);
        writeField(body, boundary, "overwrite", "true");
        writeField(body, boundary, "invalidate", "true");
        write(body, "--" + boundary + "--\r\n");
        return body.toByteArray();
    }

    private void writeField(ByteArrayOutputStream body, String boundary, String name, String value) throws IOException {
        write(body, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n");
    }

    private void write(ByteArrayOutputStream output, String value) throws IOException {
        output.write(value.getBytes(StandardCharsets.UTF_8));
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
}
