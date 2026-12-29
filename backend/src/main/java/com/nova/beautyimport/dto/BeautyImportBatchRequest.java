package com.nova.beautyimport.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BeautyImportBatchRequest(
        @NotBlank @Size(max = 500) String sourceReference,
        @NotEmpty @Size(max = 100) List<@Valid BeautyImportProposal> products) {}
