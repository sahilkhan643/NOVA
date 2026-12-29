package com.nova.beautyimport.service;

import com.nova.beautyimport.dto.BeautyImportApprovalRequest;
import com.nova.beautyimport.dto.BeautyImportBatchRequest;
import com.nova.beautyimport.dto.BeautyImportBatchResponse;
import com.nova.beautyimport.dto.BeautyImportItemResponse;
import com.nova.beautyimport.dto.BeautyImportProposal;
import com.nova.beautyimport.entity.BeautyImportBatch;
import com.nova.beautyimport.entity.BeautyImportItem;
import com.nova.beautyimport.repository.BeautyImportBatchRepository;
import com.nova.beautyimport.repository.BeautyImportItemRepository;
import com.nova.catalog.dto.AdminProductRequest;
import com.nova.catalog.service.CatalogService;
import java.math.BigDecimal;
import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BeautyImportService {
    private final BeautyImportBatchRepository batches;
    private final BeautyImportItemRepository items;
    private final CatalogService catalog;

    public BeautyImportService(BeautyImportBatchRepository batches, BeautyImportItemRepository items,
                               CatalogService catalog) {
        this.batches = batches;
        this.items = items;
        this.catalog = catalog;
    }

    @Transactional
    public BeautyImportBatchResponse stage(BeautyImportBatchRequest request, long adminId) {
        if (request.products() == null || request.products().isEmpty() || request.products().size() > 100) {
            throw badRequest("A batch must contain between 1 and 100 proposals");
        }
        Set<String> slugs = new HashSet<>();
        List<BeautyImportProposal> proposals = request.products();
        for (BeautyImportProposal proposal : proposals) {
            validateProposal(proposal);
            if (!slugs.add(proposal.slug().strip().toLowerCase(Locale.ROOT))) {
                throw badRequest("A batch cannot contain duplicate product slugs");
            }
        }
        BeautyImportBatch batch = batches.save(new BeautyImportBatch(request.sourceReference().strip(), adminId));
        for (BeautyImportProposal proposal : proposals) {
            items.save(new BeautyImportItem(batch.getId(), proposal.slug().strip().toLowerCase(Locale.ROOT),
                    proposal.name().strip(), proposal.brand().strip(), proposal.categorySlug().strip().toLowerCase(Locale.ROOT),
                    proposal.description().strip(), clean(proposal.featureSummary()), safeHttpsUrl(proposal.externalProductUrl()),
                    safeHttpsUrl(proposal.externalImageUrl()), proposal.proposedPrice(), currency(proposal.proposedCurrency()),
                    proposal.proposedStockQuantity()));
        }
        return batchResponse(batch);
    }

    @Transactional(readOnly = true)
    public List<BeautyImportBatchResponse> batches() {
        return batches.findAllByOrderByCreatedAtDesc().stream().map(this::batchResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<BeautyImportItemResponse> items(long batchId) {
        if (!batches.existsById(batchId)) throw notFound("Import batch not found");
        return items.findAllByBatchIdOrderByIdAsc(batchId).stream().map(BeautyImportItemResponse::from).toList();
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public BeautyImportItemResponse approve(long batchId, long itemId, BeautyImportApprovalRequest approval, long adminId) {
        BeautyImportBatch batch = batches.findById(batchId).orElseThrow(() -> notFound("Import batch not found"));
        if (!batch.getStatus().equals("PENDING")) throw conflict("This import batch is already closed");
        BeautyImportItem item = items.findForUpdate(batchId, itemId)
                .orElseThrow(() -> notFound("Import proposal not found"));
        if (!item.getStatus().equals("PENDING")) throw conflict("This proposal has already been reviewed");
        if (!approval.priceConfirmed() || !approval.stockConfirmed()) {
            throw badRequest("Confirm the current price and stock before importing this proposal");
        }
        if (approval.confirmedPrice() == null || approval.confirmedPrice().compareTo(BigDecimal.ZERO) <= 0
                || approval.confirmedPrice().precision() > 12 || approval.confirmedPrice().scale() > 2) {
            throw badRequest("Enter a current price with up to two decimal places");
        }
        if (approval.confirmedStockQuantity() == null || approval.confirmedStockQuantity() < 0
                || approval.confirmedStockQuantity() > 1_000_000) {
            throw badRequest("Enter verified stock between 0 and 1,000,000");
        }
        String priceSource = requiredSource(approval.priceSourceReference(), "price");
        String stockSource = requiredSource(approval.stockSourceReference(), "stock");
        String currency = currency(approval.currency());

        var product = catalog.createProduct(new AdminProductRequest(item.getSlug(), item.getName(), item.getBrand(),
                item.getCategorySlug(), item.getDescription(), item.getFeatureSummary(), approval.confirmedPrice(),
                currency, approval.confirmedStockQuantity(), "beauty-import", priceSource));
        item.markImported(approval.confirmedPrice(), currency, approval.confirmedStockQuantity(),
                priceSource, stockSource, adminId, product.id());
        completeIfReviewed(batch);
        return BeautyImportItemResponse.from(item);
    }

    @Transactional
    public BeautyImportItemResponse reject(long batchId, long itemId, long adminId) {
        BeautyImportBatch batch = batches.findById(batchId).orElseThrow(() -> notFound("Import batch not found"));
        if (!batch.getStatus().equals("PENDING")) throw conflict("This import batch is already closed");
        BeautyImportItem item = items.findForUpdate(batchId, itemId)
                .orElseThrow(() -> notFound("Import proposal not found"));
        if (!item.getStatus().equals("PENDING")) throw conflict("This proposal has already been reviewed");
        item.reject(adminId);
        completeIfReviewed(batch);
        return BeautyImportItemResponse.from(item);
    }

    private void validateProposal(BeautyImportProposal proposal) {
        if (proposal == null) throw badRequest("Import proposals cannot be empty entries");
        if (proposal.slug() == null || !proposal.slug().strip().matches("[a-z0-9]+(?:-[a-z0-9]+)*") || proposal.slug().length() > 140) {
            throw badRequest("Product slug must use lowercase letters, numbers, and single hyphens");
        }
        if (proposal.name() == null || proposal.name().isBlank() || proposal.name().strip().length() > 180
                || proposal.brand() == null || proposal.brand().isBlank() || proposal.brand().strip().length() > 120
                || proposal.categorySlug() == null || proposal.categorySlug().isBlank() || proposal.categorySlug().strip().length() > 80
                || proposal.description() == null || proposal.description().isBlank() || proposal.description().strip().length() > 2000
                || (proposal.featureSummary() != null && proposal.featureSummary().strip().length() > 1000)) {
            throw badRequest("Product name, brand, category, or description is invalid");
        }
        if (proposal.proposedPrice() != null && (proposal.proposedPrice().compareTo(BigDecimal.ZERO) <= 0
                || proposal.proposedPrice().precision() > 12 || proposal.proposedPrice().scale() > 2)) {
            throw badRequest("Proposed price must be positive with up to two decimal places");
        }
        if (proposal.proposedStockQuantity() != null && (proposal.proposedStockQuantity() < 0
                || proposal.proposedStockQuantity() > 1_000_000)) {
            throw badRequest("Proposed stock must be between 0 and 1,000,000");
        }
        if (proposal.proposedCurrency() != null && !proposal.proposedCurrency().matches("(?i)[A-Z]{3}")) {
            throw badRequest("Proposed currency must be a three-letter currency code");
        }
    }

    private void completeIfReviewed(BeautyImportBatch batch) {
        if (items.countByBatchIdAndStatus(batch.getId(), "PENDING") == 0) batch.complete();
    }

    private BeautyImportBatchResponse batchResponse(BeautyImportBatch batch) {
        return BeautyImportBatchResponse.from(batch,
                items.countByBatchIdAndStatus(batch.getId(), "PENDING"),
                items.countByBatchIdAndStatus(batch.getId(), "IMPORTED"),
                items.countByBatchIdAndStatus(batch.getId(), "REJECTED"));
    }

    private String safeHttpsUrl(String value) {
        String clean = clean(value);
        if (clean == null) return null;
        try {
            URI uri = URI.create(clean);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) throw new IllegalArgumentException();
            return uri.toASCIIString();
        } catch (IllegalArgumentException invalid) {
            throw badRequest("External product and image links must use HTTPS");
        }
    }

    private String requiredSource(String value, String label) {
        if (value == null || value.isBlank() || value.strip().length() > 200) {
            throw badRequest("Provide a source reference for the verified " + label);
        }
        return value.strip();
    }

    private String currency(String value) {
        String code = value == null || value.isBlank() ? "INR" : value.strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z]{3}")) throw badRequest("Currency must be a three-letter currency code");
        return code;
    }

    private String clean(String value) { return value == null || value.isBlank() ? null : value.strip(); }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
}
