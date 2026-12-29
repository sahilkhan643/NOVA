package com.nova.integration;

import com.nova.auth.dto.LoginRequest;
import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.repository.RoleRepository;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.service.AuthService;
import com.nova.cart.dto.CartItemRequest;
import com.nova.cart.service.CartService;
import com.nova.catalog.repository.ProductRepository;
import com.nova.catalog.entity.Product;
import com.nova.orders.dto.PlaceOrderRequest;
import com.nova.orders.dto.ShippingAddressRequest;
import com.nova.orders.service.OrderService;
import com.nova.support.IsolatedDatabaseSupport;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("cloud")
@EnabledIfEnvironmentVariable(named = "NOVA_ISOLATED_TEST_DATABASE", matches = "true")
class BusinessWorkflowIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired ProductRepository products;
    @Autowired CartService cart;
    @Autowired OrderService orders;
    @Autowired JdbcTemplate jdbc;
    private static final String PASSWORD = "Isolated-Test-Password-492!";

    record Account(long id, String token) {}

    private Account account(boolean admin) {
        String email = UUID.randomUUID() + "@example.test";
        auth.register(new RegisterRequest(email, PASSWORD, "Test shopper", null));
        var user = users.findByEmailIgnoreCase(email).orElseThrow();
        if (admin) {
            user.getRoles().add(roles.findByName("ADMIN").orElseThrow());
            users.save(user);
        }
        return new Account(user.getId(), auth.login(new LoginRequest(email, PASSWORD), "127.0.0.1").accessToken());
    }

    private Product product() {
        String category = jdbc.queryForObject("select slug from categories where active order by id limit 1", String.class);
        String brand = jdbc.queryForObject("select name from brands where active order by id limit 1", String.class);
        return products.save(publishedFixture(new Product("workflow-" + UUID.randomUUID(), "Workflow test", brand, category,
                "Isolated test listing", null, BigDecimal.TEN, "INR", 10, "green")));
    }

    private String call(MockHttpServletRequestBuilder request, Account account, int expected, String body) throws Exception {
        request.header("Authorization", "Bearer " + account.token());
        if (body != null) request.contentType(APPLICATION_JSON).content(body);
        return mvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
    }

    @Test
    void profileAndAddressAreOwnedAndPersisted() throws Exception {
        var owner = account(false);
        var other = account(false);
        call(patch("/api/v1/users/me/profile"), owner, 200,
                "{\"displayName\":\"Updated shopper\",\"locale\":\"en-IN\",\"shoppingInterests\":[\"Beauty\"]}");
        assertEquals("Updated shopper", jdbc.queryForObject("select display_name from users where id=?", String.class, owner.id()));
        String address = "{\"recipientName\":\"Test shopper\",\"line1\":\"Test road\",\"city\":\"Delhi\","
                + "\"region\":\"Delhi\",\"postalCode\":\"110001\",\"country\":\"IN\",\"isDefault\":true}";
        String created = call(post("/api/v1/users/me/addresses"), owner, 201, address);
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();
        assertEquals(1L, jdbc.queryForObject("select count(*) from addresses where id=? and user_id=?", Long.class, id, owner.id()));
        call(delete("/api/v1/users/me/addresses/" + id), other, 404, null);
        call(delete("/api/v1/users/me/addresses/" + id), owner, 204, null);
        assertEquals(0L, jdbc.queryForObject("select count(*) from addresses where id=?", Long.class, id));
    }

    @Test
    void reviewRequiresPurchaseAndAdminModeration() throws Exception {
        var buyer = account(false);
        var other = account(false);
        var admin = account(true);
        var product = product();
        String body = "{\"rating\":5,\"title\":\"Useful\",\"body\":\"Worked as listed.\"}";
        String path = "/api/v1/products/" + product.getId() + "/reviews";
        call(post(path), buyer, 403, body);
        cart.add(buyer.id(), new CartItemRequest(product.getId(), 2));
        orders.place(buyer.id(), UUID.randomUUID().toString(), new PlaceOrderRequest(
                new ShippingAddressRequest("Test shopper", "Test road", null, "Delhi", "Delhi", "110001", "IN")));
        String created = call(post(path), buyer, 200, body);
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();
        call(post(path), buyer, 409, body);
        call(post("/api/v1/admin/reviews/" + id + "/APPROVED"), other, 403, null);
        call(post("/api/v1/admin/reviews/" + id + "/APPROVED"), admin, 200, null);
        assertEquals("APPROVED", jdbc.queryForObject("select status from reviews where id=?", String.class, id));
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(id));
    }

    @Test
    void budgetsAlertsAndPrivateGroupsPersistAndEnforceOwnership() throws Exception {
        var owner = account(false);
        var other = account(false);
        var product = product();
        String budget = call(post("/api/v1/budgets"), owner, 201,
                "{\"name\":\"Monthly\",\"amount\":100,\"currency\":\"INR\",\"priorities\":\"daily\"}");
        long budgetId = ((Number) JsonPath.read(budget, "$.id")).longValue();
        call(get("/api/v1/budgets/" + budgetId), other, 404, null);
        call(post("/api/v1/budgets/" + budgetId + "/items"), owner, 200,
                "{\"productId\":" + product.getId() + ",\"quantity\":2}");
        assertEquals(1L, jdbc.queryForObject("select count(*) from budget_items where budget_id=?", Long.class, budgetId));
        call(post("/api/v1/price-alerts"), owner, 201,
                "{\"productId\":" + product.getId() + ",\"targetPrice\":5,\"currency\":\"INR\"}");
        assertEquals(1L, jdbc.queryForObject("select count(*) from price_alerts where user_id=?", Long.class, owner.id()));
        String group = call(post("/api/v1/social/groups"), owner, 201, "{\"name\":\"Private group\"}");
        long groupId = ((Number) JsonPath.read(group, "$.id")).longValue();
        call(get("/api/v1/social/groups/" + groupId), other, 404, null);
        assertEquals(1L, jdbc.queryForObject("select count(*) from social_groups where id=?", Long.class, groupId));
    }

    private long id(String response) {
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    @Test
    void adminCatalogueLifecycleAndPermissionsPersist() throws Exception {
        var admin = account(true);
        var customer = account(false);
        String suffix = UUID.randomUUID().toString();
        String category = "test-category-" + suffix;
        String brand = "Test brand " + suffix;
        String brandSlug = "test-brand-" + suffix;
        String categoryBody = "{\"slug\":\"" + category + "\",\"name\":\"Test category\"}";
        String brandBody = "{\"slug\":\"" + brandSlug + "\",\"name\":\"" + brand + "\"}";
        call(post("/api/v1/admin/categories"), customer, 403, categoryBody);
        long categoryId = id(call(post("/api/v1/admin/categories"), admin, 201, categoryBody));
        long brandId = id(call(post("/api/v1/admin/brands"), admin, 201, brandBody));
        call(patch("/api/v1/admin/categories/" + categoryId), admin, 200,
                "{\"slug\":\"" + category + "\",\"name\":\"Updated category\"}");
        call(patch("/api/v1/admin/brands/" + brandId), admin, 200,
                "{\"slug\":\"" + brandSlug + "\",\"name\":\"" + brand + "\"}");
        String slug = "test-product-" + suffix;
        String productBody = """
                {"slug":"%s","name":"Test product","brand":"%s","categorySlug":"%s",
                 "description":"Isolated admin workflow","price":19,"currency":"INR",
                 "stockQuantity":12,"imageTone":"green","priceSource":"test"}
                """.formatted(slug, brand, category);
        long productId = id(call(post("/api/v1/admin/products"), admin, 201, productBody));
        mvc.perform(get("/api/v1/products/" + slug)).andExpect(status().isNotFound());
        call(patch("/api/v1/admin/products/" + productId + "/status"), admin, 200, "{\"active\":true}");
        call(patch("/api/v1/admin/categories/" + categoryId + "/status"), admin, 409, "{\"active\":false}");
        call(patch("/api/v1/admin/brands/" + brandId + "/status"), admin, 409, "{\"active\":false}");
        call(patch("/api/v1/admin/products/" + productId), admin, 200, productBody.replace("\"price\":19", "\"price\":21"));
        call(post("/api/v1/admin/products/" + productId + "/price-observations"), admin, 200,
                "{\"price\":21,\"currency\":\"INR\",\"source\":\"isolated test\"}");
        mvc.perform(get("/api/v1/products/" + slug)).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(21));
        call(patch("/api/v1/admin/products/" + productId + "/status"), admin, 200, "{\"active\":false}");
        call(patch("/api/v1/admin/categories/" + categoryId + "/status"), admin, 200, "{\"active\":false}");
        call(patch("/api/v1/admin/brands/" + brandId + "/status"), admin, 200, "{\"active\":false}");
        assertEquals(0L, jdbc.queryForObject("select count(*) from products where id=? and active", Long.class, productId));
        call(get("/api/v1/admin/dashboard/summary"), admin, 200, null);
        call(get("/api/v1/admin/dashboard/summary"), customer, 403, null);
    }

    @Test
    void adminOrderAndAccountControlsEnforceTransitions() throws Exception {
        var admin = account(true);
        var buyer = account(false);
        var product = product();
        cart.add(buyer.id(), new CartItemRequest(product.getId(), 2));
        var order = orders.place(buyer.id(), UUID.randomUUID().toString(), new PlaceOrderRequest(
                new ShippingAddressRequest("Test shopper", "Test road", null, "Delhi", "Delhi", "110001", "IN")));
        String statusPath = "/api/v1/admin/orders/" + order.id() + "/status";
        call(patch(statusPath), buyer, 403, "{\"status\":\"CONFIRMED\"}");
        call(patch(statusPath), admin, 409, "{\"status\":\"FULFILLED\"}");
        call(patch(statusPath), admin, 200, "{\"status\":\"CONFIRMED\"}");
        call(patch(statusPath), admin, 200, "{\"status\":\"CANCELLED\"}");
        assertEquals(10, products.findById(product.getId()).orElseThrow().getStockQuantity());
        call(patch(statusPath), admin, 409, "{\"status\":\"CANCELLED\"}");
        String userPath = "/api/v1/admin/users/" + buyer.id();
        call(patch(userPath + "/status"), admin, 200, "{\"status\":\"SUSPENDED\"}");
        call(get("/api/v1/users/me"), buyer, 401, null);
        call(patch(userPath + "/status"), admin, 200, "{\"status\":\"ACTIVE\"}");
        call(patch(userPath + "/role"), admin, 200, "{\"admin\":true}");
        assertEquals(1L, jdbc.queryForObject("""
                select count(*) from user_roles ur join roles r on r.id=ur.role_id
                where ur.user_id=? and r.name='ADMIN'
                """, Long.class, buyer.id()));
        call(patch("/api/v1/admin/users/" + admin.id() + "/role"), admin, 400, "{\"admin\":false}");
    }

    @Test
    void beautyImportRequiresVerifiedFactsAndSupportsReview() throws Exception {
        var admin = account(true);
        var customer = account(false);
        String category = jdbc.queryForObject("select slug from categories where active order by id limit 1", String.class);
        String brand = jdbc.queryForObject("select name from brands where active order by id limit 1", String.class);
        String slug = "import-" + UUID.randomUUID();
        String body = """
                {"sourceReference":"Isolated fixture","products":[
                  {"slug":"%s","name":"Test beauty item","brand":"%s","categorySlug":"%s","description":"Test item"},
                  {"slug":"%s-rejected","name":"Rejected item","brand":"%s","categorySlug":"%s","description":"Test item"}]}
                """.formatted(slug, brand, category, slug, brand, category);
        String base = "/api/v1/admin/beauty-import/batches";
        call(post(base), customer, 403, body);
        long batchId = id(call(post(base), admin, 201, body));
        String items = call(get(base + "/" + batchId + "/items"), admin, 200, null);
        long first = ((Number) JsonPath.read(items, "$[0].id")).longValue();
        long second = ((Number) JsonPath.read(items, "$[1].id")).longValue();
        String approve = base + "/" + batchId + "/items/" + first + "/approve";
        String facts = """
                {"confirmedPrice":20,"currency":"INR","confirmedStockQuantity":5,
                 "priceSourceReference":"Test price","stockSourceReference":"Test stock",
                 "priceConfirmed":false,"stockConfirmed":true}
                """;
        call(post(approve), admin, 400, facts);
        call(post(approve), admin, 200, facts.replace("false", "true"));
        call(post(base + "/" + batchId + "/items/" + second + "/reject"), admin, 200, null);
        assertEquals(1L, jdbc.queryForObject("select count(*) from products where slug=?", Long.class, slug));
        call(post(approve), admin, 409, facts.replace("false", "true"));
    }

    @Test
    void socialReportModerationIsRestrictedAndPersistent() throws Exception {
        var admin = account(true);
        var owner = account(false);
        var reporter = account(false);
        long group = id(call(post("/api/v1/social/groups"), owner, 201, "{\"name\":\"Isolated group\"}"));
        String invite = call(post("/api/v1/social/groups/" + group + "/invites"), owner, 201, "{\"expiresInDays\":1}");
        String token = JsonPath.read(invite, "$.token");
        call(post("/api/v1/social/invites/" + token + "/accept"), reporter, 200, null);
        String messages = "/api/v1/social/groups/" + group + "/messages";
        long message = id(call(post(messages), owner, 201, "{\"message\":\"Isolated test message\"}"));
        long report = id(call(post(messages + "/" + message + "/reports"), reporter, 201,
                "{\"reason\":\"TEST\",\"details\":\"Isolated report\"}"));
        String moderation = "/api/v1/admin/social/message-reports/" + report + "/REMOVE_MESSAGE";
        call(post(moderation), reporter, 403, null);
        call(post(moderation), admin, 200, null);
        assertEquals("MESSAGE_REMOVED", jdbc.queryForObject(
                "select status from social_message_reports where id=?", String.class, report));
        call(post(moderation), admin, 409, null);
    }
}
