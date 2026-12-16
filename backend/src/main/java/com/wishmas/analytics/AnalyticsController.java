package com.wishmas.analytics;

import com.wishmas.analytics.AnalyticsDtos.OrganizationAnalytics;
import com.wishmas.analytics.AnalyticsDtos.PlatformAnalytics;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Analytics", description = "Aggregate statistics only (see docs/PLATFORM_ADMIN.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class AnalyticsController {

    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/api/v1/organizations/{organizationId}/analytics")
    @Operation(summary = "Owners and admins: aggregate statistics for the organization")
    public OrganizationAnalytics organization(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt) {
        return analytics.organization(organizationId, CurrentUser.id(jwt));
    }

    @GetMapping("/api/v1/admin/analytics")
    @Operation(summary = "Platform staff: platform totals and daily trends")
    public PlatformAnalytics platform(@RequestParam(defaultValue = "30") int days, @AuthenticationPrincipal Jwt jwt) {
        return analytics.platform(CurrentUser.id(jwt), days);
    }
}
