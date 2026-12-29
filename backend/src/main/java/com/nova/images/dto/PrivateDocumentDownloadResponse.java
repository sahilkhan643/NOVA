package com.nova.images.dto;

import java.time.Instant;

public record PrivateDocumentDownloadResponse(String url, Instant expiresAt) {}
