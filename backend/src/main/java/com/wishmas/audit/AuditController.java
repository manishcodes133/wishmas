package com.wishmas.audit;

import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import com.wishmas.security.PlatformAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit")
@Tag(name = "Audit log", description = "Platform admins: the append-only record of privileged actions")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class AuditController {

    private final AuditReader reader;
    private final PlatformAccess platform;

    public AuditController(AuditReader reader, PlatformAccess platform) {
        this.reader = reader;
        this.platform = platform;
    }

    @GetMapping
    @Operation(summary = "Search the audit log (newest first)")
    public PageResponse<AuditEntry> search(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) UUID targetId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @AuthenticationPrincipal Jwt jwt) {
        platform.requireAdmin(CurrentUser.id(jwt));
        if (action != null && !action.isBlank() && Arrays.stream(AuditAction.values()).noneMatch(a -> a.name().equals(action))) {
            throw new FieldValidationException("action", "is not a known action");
        }
        if (scope != null && !scope.isBlank() && Arrays.stream(AuditScope.values()).noneMatch(s -> s.name().equals(scope))) {
            throw new FieldValidationException("scope", "is not a known scope");
        }
        return reader.search(new AuditReader.Filter(blank(action), blank(scope), actorId, organizationId, targetId, from, to),
                Math.max(0, page), Math.min(Math.max(size, 1), 100));
    }

    @GetMapping("/actions")
    @Operation(summary = "The recorded action names, for filters")
    public AuditAction[] actions(@AuthenticationPrincipal Jwt jwt) {
        platform.requireAdmin(CurrentUser.id(jwt));
        return AuditAction.values();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
