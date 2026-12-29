package com.nova.integration;

import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.service.AuthService;
import com.nova.cart.dto.CartItemRequest;
import com.nova.cart.service.CartService;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.orders.dto.PlaceOrderRequest;
import com.nova.orders.dto.ShippingAddressRequest;
import com.nova.orders.service.OrderService;
import com.nova.support.IsolatedDatabaseSupport;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("cloud")
@EnabledIfEnvironmentVariable(named = "NOVA_ISOLATED_TEST_DATABASE", matches = "true")
class OrderConcurrencyIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired AuthService auth;
    @Autowired UserAccountRepository users;
    @Autowired ProductRepository products;
    @Autowired CartService cart;
    @Autowired OrderService orders;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate jdbc;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void cancellationRestoresStockOnce(boolean secondRequestIsAdmin) throws Exception {
        String email = "race-" + UUID.randomUUID() + "@example.test";
        auth.register(new RegisterRequest(email, "Isolated-Test-Password-492!", "Race test", null));
        Long userId = users.findByEmailIgnoreCase(email).orElseThrow().getId();
        String category = jdbc.queryForObject("select slug from categories where active order by id limit 1", String.class);
        String brand = jdbc.queryForObject("select name from brands where active order by id limit 1", String.class);
        Product product = products.save(publishedFixture(new Product("race-" + UUID.randomUUID(), "Race fixture", brand, category,
                "Disposable test product", null, BigDecimal.TEN, "INR", 10, "green")));
        Long productId = product.getId();
        cart.add(userId, new CartItemRequest(productId, 2));
        var address = new ShippingAddressRequest("Test user", "Test road", null, "Delhi", "Delhi", "110001", "IN");
        Long orderId = orders.place(userId, UUID.randomUUID().toString(), new PlaceOrderRequest(address)).id();
        assertEquals(8, products.findById(productId).orElseThrow().getStockQuantity());

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            @SuppressWarnings("unchecked") Future<Integer>[] results = new Future[2];
            transactions.executeWithoutResult(transaction -> {
                products.findByIdForUpdate(productId).orElseThrow();
                results[0] = workers.submit(() -> status(() -> orders.cancel(userId, orderId)));
                results[1] = workers.submit(() -> status(() -> {
                    if (secondRequestIsAdmin) orders.adminSetStatus(orderId, "CANCELLED");
                    else orders.cancel(userId, orderId);
                }));
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
                while (System.nanoTime() < deadline) {
                    // PostgreSQL caches statistics snapshots inside a transaction.
                    jdbc.execute("select pg_stat_clear_snapshot()");
                    Integer waiting = jdbc.queryForObject("select count(*) from pg_stat_activity where datname = current_database() and wait_event_type = 'Lock'", Integer.class);
                    if (waiting != null && waiting >= 2) return;
                    try { Thread.sleep(25); } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt(); throw new IllegalStateException(interrupted);
                    }
                }
                throw new AssertionError("Both cancellation transactions did not reach the lock");
            });
            var statuses = java.util.stream.Stream.of(results[0].get(10, TimeUnit.SECONDS), results[1].get(10, TimeUnit.SECONDS)).sorted().toList();
            assertEquals(java.util.List.of(200, 409), statuses);
            assertEquals(10, products.findById(productId).orElseThrow().getStockQuantity());
            assertEquals(1, jdbc.queryForObject("select count(*) from order_status_history where order_id = ? and status = 'CANCELLED'", Integer.class, orderId));
        } finally {
            workers.shutdownNow();
        }
    }

    private static int status(Runnable operation) {
        try { operation.run(); return 200; }
        catch (ResponseStatusException conflict) { return conflict.getStatusCode().value(); }
    }
}
