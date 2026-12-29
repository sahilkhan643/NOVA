package com.nova.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ProfileUpdateRequest(
        @NotBlank @Size(min = 2, max = 120) String displayName,
        @Size(max = 40) String phone,
        @NotBlank @Pattern(regexp = "[a-zA-Z]{2}(-[a-zA-Z]{2,8})?") String locale,
        @Size(max = 6) List<@Size(max = 80) String> shoppingInterests) {}
