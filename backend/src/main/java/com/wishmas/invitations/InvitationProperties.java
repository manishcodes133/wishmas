package com.wishmas.invitations;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Invitation policy bound from {@code wishmas.invitations.*}. The frontend URL and mail sender come from the auth settings. */
@Validated
@ConfigurationProperties(prefix = "wishmas.invitations")
public record InvitationProperties(
        @DefaultValue("7d") @NotNull Duration ttl,
        @DefaultValue("60s") @NotNull Duration resendCooldown,
        @DefaultValue("20") @Min(1) int maxRecipientsPerRequest,
        @DefaultValue("500") @Min(1) int maxPendingPerOrganization,
        @DefaultValue("100") @Min(1) int createPerUserPerHour,
        @DefaultValue("20") @Min(1) int resendPerUserPerHour,
        @DefaultValue("20") @Min(1) int respondPerUserPerMinute,
        @DefaultValue("60") @Min(1) int lookupPerIpPerMinute) {}
