package com.nova.storefront.service;
import com.nova.catalog.repository.ProductRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@Service
public class ProductViewService {
    private final ProductRepository products; private final JdbcTemplate jdbc;
    public ProductViewService(ProductRepository products,JdbcTemplate jdbc){this.products=products;this.jdbc=jdbc;}
    @Transactional
    public void record(long id,UUID session) {
        if (session==null || products.findById(id).filter(p->p.isActive() && "PUBLISHED".equals(p.getPublicationStatus())).isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try {
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(session.toString().getBytes(StandardCharsets.UTF_8)));
            jdbc.update("INSERT INTO product_view_events(product_id,session_hash,view_hour,viewed_at) VALUES (?,?,?,now()) ON CONFLICT DO NOTHING",
                id,hash,java.sql.Timestamp.from(Instant.now().truncatedTo(ChronoUnit.HOURS)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    @Scheduled(cron="0 15 3 * * *",zone="UTC")
    public void expireEvents() { jdbc.update("DELETE FROM product_view_events WHERE viewed_at < now() - interval '366 days'"); }
}
