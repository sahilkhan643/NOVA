package com.nova.integration;

import com.nova.auth.dto.LoginRequest;
import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.repository.RoleRepository;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.service.AuthService;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.images.service.R2ProductImageStorage;
import com.nova.support.IsolatedDatabaseSupport;
import com.jayway.jsonpath.JsonPath;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Opt-in live test. Only runs against a disposable local database and new random R2 objects. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "NOVA_R2_AUDIT_ENABLED", matches = "true")
class R2LiveLifecycleIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired ProductRepository products;
    @Autowired JdbcTemplate jdbc;
    @Autowired R2ProductImageStorage storage;
    @Value("${nova.images.r2.endpoint}") String endpoint;
    @Value("${nova.images.r2.access-key-id}") String accessKey;
    @Value("${nova.images.r2.secret-access-key}") String secretKey;
    @Value("${nova.images.r2.public-bucket}") String bucket;
    @Value("${nova.images.r2.public-base-url}") String publicBase;

    private String token(boolean admin) {
        String email = UUID.randomUUID() + "@example.test";
        String password = "Isolated-Test-Password-492!";
        auth.register(new RegisterRequest(email, password, "Isolated media test", null));
        var user = users.findByEmailIgnoreCase(email).orElseThrow();
        if (admin) {
            user.getRoles().add(roles.findByName("ADMIN").orElseThrow());
            users.save(user);
        }
        return auth.login(new LoginRequest(email, password), "127.0.0.1").accessToken();
    }

    private Product product() {
        String category = jdbc.queryForObject("select slug from categories where active order by id limit 1", String.class);
        String brand = jdbc.queryForObject("select name from brands where active order by id limit 1", String.class);
        return products.saveAndFlush(publishedFixture(new Product("media-audit-" + UUID.randomUUID(), "Isolated media audit",
                brand, category, "Temporary isolated test", null, BigDecimal.TEN, "INR", 2, "green")));
    }

    private byte[] png() throws Exception {
        var random = new SecureRandom();
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) image.setRGB(x, y, random.nextInt());
        var bytes = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, "png", bytes));
        return bytes.toByteArray();
    }

    private String key(byte[] bytes) throws Exception {
        return "nova/products/" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)) + ".png";
    }

    private HeadObjectResponse head(S3Client s3, String key) {
        try {
            return s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (S3Exception error) {
            if (error.statusCode() == 404) return null;
            throw new AssertionError("R2 object inspection failed with HTTP " + error.statusCode());
        }
    }

    private MockMultipartHttpServletRequestBuilder upload(long id, byte[] bytes) {
        return upload(id, bytes, true);
    }

    private MockMultipartHttpServletRequestBuilder upload(long id, byte[] bytes, boolean rightsConfirmed) {
        return multipart("/api/v1/admin/products/" + id + "/image")
                .file(new MockMultipartFile("file", "audit.png", "image/png", bytes))
                .param("altText", "Isolated media audit")
                .param("sourceType", "LICENSED_ILLUSTRATIVE")
                .param("sourceReference", "Original synthetic test fixture")
                .param("rightsConfirmed", Boolean.toString(rightsConfirmed));
    }

    private void request(org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request,
                         String token, int expected, String stage) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        int status = mvc.perform(request).andReturn().getResponse().getStatus();
        assertEquals(expected, status, stage);
    }

    private void decision(long id, String token, String path, String json, int expected) throws Exception {
        request(patch("/api/v1/admin/products/" + id + "/image/" + path).contentType(APPLICATION_JSON).content(json),
                token, expected, "image " + path);
    }

    private void assertPublicProduct(Product product, boolean visible) throws Exception {
        var result = mvc.perform(get("/api/v1/products/" + product.getSlug())).andReturn().getResponse();
        assertEquals(200, result.getStatus(), "public product lookup");
        String body = result.getContentAsString();
        assertEquals(visible, body.contains("\"imageUrl\":\""), "public image visibility");
    }

    private boolean publicBytesMatch(String key, byte[] expected) {
        try {
            URI uri = URI.create(publicBase.replaceAll("/+$", "") + "/" + key);
            assertEquals("https", uri.getScheme(), "public image must use HTTPS");
            var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12))
                    .followRedirects(HttpClient.Redirect.NORMAL).build();
            var response = client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            return response.statusCode() == 200 && java.util.Arrays.equals(expected, response.body());
        } catch (Exception error) {
            return false;
        }
    }

    @Test
    void uploadModerateReplaceAndDeleteWithoutRemovingSharedObjects() throws Exception {
        assertFalse(bucket.isBlank() || endpoint.isBlank() || accessKey.isBlank()
                || secretKey.isBlank() || publicBase.isBlank(), "R2 audit configuration required");
        byte[] first = png(), replacement = png();
        String firstKey = key(first), replacementKey = key(replacement);
        assertNotEquals(firstKey, replacementKey);
        try (S3Client s3 = S3Client.builder().region(Region.of("auto"))
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(25))).build()) {
            // Never overwrite or delete an object that existed before this test.
            assertNull(head(s3, firstKey), "first object must be absent");
            assertNull(head(s3, replacementKey), "replacement object must be absent");
            var one = product();
            var two = product();
            String admin = token(true), customer = token(false);
            boolean publicFirst = false, publicReplacement = false;
            try {
                request(upload(one.getId(), first), null, 401, "anonymous upload denied");
                request(upload(one.getId(), first), customer, 403, "customer upload denied");
                request(upload(one.getId(), new byte[] {1, 2, 3}), admin, 400, "invalid image denied");
                request(upload(one.getId(), new byte[5 * 1024 * 1024 + 1]), admin, 400, "oversized image denied");
                request(upload(one.getId(), first, false), admin, 400, "rights required");
                request(upload(one.getId(), first), admin, 200, "first upload");
                request(upload(two.getId(), first), admin, 200, "shared upload");
                assertEquals(firstKey, products.findById(one.getId()).orElseThrow().getImagePublicId());
                assertEquals(firstKey, products.findById(two.getId()).orElseThrow().getImagePublicId());
                assertNotNull(head(s3, firstKey), "uploaded object must exist");
                assertPublicProduct(one, false);
                decision(one.getId(), admin, "status", "{\"visible\":true}", 409);
                decision(one.getId(), admin, "moderation", "{\"moderationStatus\":\"REJECTED\"}", 200);
                decision(one.getId(), admin, "status", "{\"visible\":true}", 409);
                for (Product p : new Product[] {one, two}) {
                    decision(p.getId(), admin, "moderation", "{\"moderationStatus\":\"APPROVED\"}", 200);
                    decision(p.getId(), admin, "status", "{\"visible\":true}", 200);
                    assertPublicProduct(p, true);
                }
                publicFirst = publicBytesMatch(firstKey, first);
                request(upload(one.getId(), replacement), admin, 200, "replace image");
                assertPublicProduct(one, false);
                assertNotNull(head(s3, firstKey), "shared image must survive replacement");
                assertNotNull(head(s3, replacementKey), "replacement object must exist");
                decision(one.getId(), admin, "moderation", "{\"moderationStatus\":\"APPROVED\"}", 200);
                decision(one.getId(), admin, "status", "{\"visible\":true}", 200);
                publicReplacement = publicBytesMatch(replacementKey, replacement);
                request(delete("/api/v1/admin/products/" + one.getId() + "/image"), admin, 409, "visible delete denied");
                decision(one.getId(), admin, "status", "{\"visible\":false}", 200);
                request(delete("/api/v1/admin/products/" + one.getId() + "/image"), admin, 200, "delete replacement");
                assertNull(head(s3, replacementKey), "replacement object removed");
                assertNotNull(head(s3, firstKey), "shared object remains");
                decision(two.getId(), admin, "status", "{\"visible\":false}", 200);
                request(delete("/api/v1/admin/products/" + two.getId() + "/image"), admin, 200, "delete last reference");
                assertNull(head(s3, firstKey), "last reference removed");
                assertNull(products.findById(one.getId()).orElseThrow().getImagePublicId());
                assertNull(products.findById(two.getId()).orElseThrow().getImagePublicId());
                assertTrue(publicFirst && publicReplacement, "Public R2 URLs must return the original image bytes");
            } finally {
                // Keys were absent before the test and contain cryptographically random fixture bytes.
                for (String candidate : new String[] {firstKey, replacementKey}) {
                    HeadObjectResponse object = head(s3, candidate);
                    if (object != null && candidate.contains("/" + object.metadata().getOrDefault("sha256", "") + ".")) {
                        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(candidate).build());
                    }
                }
            }
        }
    }

    private record MediaFixture(String type, String owner, String prefix, byte[] bytes, String key, String publicPath) {}

    private MediaFixture mediaFixture(String type, String owner, String prefix, String publicPath) throws Exception {
        byte[] bytes = png();
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        return new MediaFixture(type, owner, prefix, bytes, "nova/" + prefix + "/" + digest + ".png", publicPath);
    }

    private String response(org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request,
                            String token, int expected) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        var result = mvc.perform(request).andReturn().getResponse();
        assertEquals(expected, result.getStatus(), "media endpoint status");
        return result.getContentAsString();
    }

    private void mediaStatus(long id, String token, String status) throws Exception {
        response(patch("/api/v1/admin/media/" + id + "/status").contentType(APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}"), token, 200);
    }

    @Test
    void managedCategoriesBrandsAndCampaignsRemainAvailableAfterModeration() throws Exception {
        assertFalse(bucket.isBlank() || endpoint.isBlank() || accessKey.isBlank()
                || secretKey.isBlank() || publicBase.isBlank(), "R2 audit configuration required");
        String category = jdbc.queryForObject("select id from categories where active order by id limit 1", String.class);
        String brand = jdbc.queryForObject("select id from brands where active order by id limit 1", String.class);
        var fixtures = new MediaFixture[] {
            mediaFixture("CATEGORY_IMAGE", category, "categories", "/api/v1/categories"),
            mediaFixture("BRAND_LOGO", brand, "brands", "/api/v1/brands"),
            mediaFixture("BEAUTY_BANNER", "beauty", "beauty/banners", "/api/v1/storefront/campaigns?placement=beauty"),
            mediaFixture("HOMEPAGE_PROMOTION", "home", "banners/homepage", "/api/v1/storefront/campaigns?placement=home")
        };
        try (S3Client s3 = S3Client.builder().region(Region.of("auto"))
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(25))).build()) {
            for (var fixture : fixtures) assertNull(head(s3, fixture.key()), "test object must be absent");
            String admin = token(true), customer = token(false);
            try {
                for (var fixture : fixtures) {
                    var upload = multipart("/api/v1/admin/media/" + fixture.type() + "/" + fixture.owner())
                            .file(new MockMultipartFile("file", "fixture.png", "image/png", fixture.bytes()))
                            .param("altText", "Original audit fixture").param("sourceType", "LICENSED_ILLUSTRATIVE")
                            .param("sourceReference", "Original synthetic test fixture").param("rightsConfirmed", "true");
                    response(multipart("/api/v1/admin/media/" + fixture.type() + "/" + fixture.owner()), customer, 403);
                    String created = response(upload, admin, 201);
                    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
                    assertNotNull(head(s3, fixture.key()), "media object must exist");
                    String url = publicBase.replaceAll("/+$", "") + "/" + fixture.key();
                    assertFalse(response(get(fixture.publicPath()), null, 200).contains(url), "pending asset is private");
                    mediaStatus(id, admin, "APPROVED");
                    assertTrue(response(get(fixture.publicPath()), null, 200).contains(url), "approved asset is visible");
                    assertTrue(publicBytesMatch(fixture.key(), fixture.bytes()), "public asset must load");
                    mediaStatus(id, admin, "HIDDEN");
                    assertNotNull(head(s3, fixture.key()), "hidden asset must remain available for review");
                    assertFalse(response(get(fixture.publicPath()), null, 200).contains(url), "hidden asset is not visible");
                    mediaStatus(id, admin, "APPROVED");
                    assertTrue(response(get(fixture.publicPath()), null, 200).contains(url), "asset can be approved again");
                    mediaStatus(id, admin, "REJECTED");
                    assertNotNull(head(s3, fixture.key()), "rejected asset must remain available for review");
                    response(delete("/api/v1/admin/media/" + id), admin, 204);
                    assertNull(head(s3, fixture.key()), "explicit deletion removes the unreferenced test object");
                }
            } finally {
                for (var fixture : fixtures) {
                    HeadObjectResponse object = head(s3, fixture.key());
                    if (object != null && fixture.key().contains("/" + object.metadata().getOrDefault("sha256", "") + ".")) {
                        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(fixture.key()).build());
                    }
                }
            }
        }
    }
}
