package com.nova.catalog.dto;

public record AdminDashboardSummaryResponse(long activeProducts, long totalProducts,
                                            long activeCustomers, long totalCustomers,
                                            long placedOrders, long pendingReviews,
                                            long pendingMedia) implements java.io.Serializable {}
