package com.nova.auth.dto;

import jakarta.validation.constraints.NotNull;

public record AdminUserRoleRequest(@NotNull Boolean admin) {}
