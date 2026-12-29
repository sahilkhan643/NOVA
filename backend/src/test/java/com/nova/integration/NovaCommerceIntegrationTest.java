package com.nova.integration;

import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.repository.RoleRepository;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.service.AuthService;
import com.nova.cart.dto.CartItemRequest;
import com.nova.cart.service.CartService;
import com.nova.catalog.repository.ProductRepository;
import com.nova.orders.dto.PlaceOrderRequest;
import com.nova.orders.dto.ShippingAddressRequest;
import com.nova.orders.service.OrderService;
import com.nova.support.IsolatedDatabaseSupport;
import com.nova.wishlist.service.WishlistService;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("cloud")
@EnabledIfEnvironmentVariable(named = "NOVA_ISOLATED_TEST_DATABASE", matches = "true")
class NovaCommerceIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired Flyway flyway;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired AuthService auth;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired ProductRepository products;
    @Autowired CartService cart;
    @Autowired WishlistService wishlist;
    @Autowired OrderService orders;

    @Test
    void migrationsValidateAgainstAvailableScriptsAndJpaSchema() {
        flyway.validate();
        assertNotNull(flyway.info().current());
        assertTrue(flyway.info().applied().length > 0);
        assertEquals(0, flyway.info().pending().length);
        assertEquals(0L, jdbc.queryForObject("select count(*) from flyway_schema_history where not success", Long.class));
    }

    @Test
    void trustedOriginCanUseWishlistPut() throws Exception {
        mvc.perform(options("/api/v1/wishlist/1").header("Origin", "http://127.0.0.1:4201")
                        .header("Access-Control-Request-Method", "PUT")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:4201"));
        mvc.perform(options("/api/v1/wishlist/1").header("Origin", "https://untrusted.example.test")
                        .header("Access-Control-Request-Method", "PUT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreateProductAndDuplicateReturnsConflict() throws Exception {
        String email = "admin-" + UUID.randomUUID() + "@example.test";
        String password = "Isolated-Test-Password-492!";
        auth.register(new RegisterRequest(email, password, "Admin test", null));
        var user = users.findByEmailIgnoreCase(email).orElseThrow();
        user.getRoles().add(roles.findByName("ADMIN").orElseThrow());
        users.save(user);
        String token = auth.login(new com.nova.auth.dto.LoginRequest(email, password), "127.0.0.1").accessToken();
        String category = jdbc.queryForObject("select slug from categories where active order by id limit 1", String.class);
        String brand = jdbc.queryForObject("select name from brands where active order by id limit 1", String.class);
        String body = """
                {"slug":"test-%s","name":"Test product","brand":"%s","categorySlug":"%s",
                 "description":"Disposable test product","price":49,"currency":"INR","stockQuantity":10,
                 "imageTone":"green","priceSource":"test"}
                """.formatted(UUID.randomUUID(), brand, category);
        mvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token)
                .contentType(APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token)
                .contentType(APPLICATION_JSON).content(body)).andExpect(status().isConflict());
    }

    @Test
    void customerCartWishlistAndOrderPersist() throws Exception {
        String email = "customer-" + UUID.randomUUID() + "@example.test";
        var session = auth.register(new RegisterRequest(email, "Isolated-Test-Password-492!", "Customer test", null)).session();
        Long userId = users.findByEmailIgnoreCase(email).orElseThrow().getId();
        String category = jdbc.queryForObject("select slug from categories where active order by id limit 1", String.class);
        String brand = jdbc.queryForObject("select name from brands where active order by id limit 1", String.class);
        var product = products.save(publishedFixture(new com.nova.catalog.entity.Product("flow-" + UUID.randomUUID(), "Flow test", brand,
                category, "Disposable product", null, java.math.BigDecimal.TEN, "INR", 10, "green")));
        cart.add(userId, new CartItemRequest(product.getId(), 2));
        wishlist.add(userId, product.getId());
        mvc.perform(get("/api/v1/wishlist").header("Authorization", "Bearer " + session.accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(product.getId()));
        var order = orders.place(userId, UUID.randomUUID().toString(), new PlaceOrderRequest(
                new ShippingAddressRequest("Test user", "Test road", null, "Delhi", "Delhi", "110001", "IN")));
        assertEquals("PLACED", order.status());
        assertEquals(8, products.findById(product.getId()).orElseThrow().getStockQuantity());
    }
}
