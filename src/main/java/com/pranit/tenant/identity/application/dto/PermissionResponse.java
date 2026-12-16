package com.pranit.tenant.identity.application.dto;

import com.pranit.tenant.identity.api.PermissionName;
import lombok.Builder;

import java.util.UUID;

/**
 * Immutable DTO representing a tenant-scoped permission.
 */
@Builder
public record PermissionResponse(
        UUID id,
        PermissionName name,
        String description
) {
}
