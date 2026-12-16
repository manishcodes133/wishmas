package com.wishmas.matching;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.matching.MatchingDtos.Configuration;
import com.wishmas.matching.MatchingDtos.ConfigurationRequest;
import com.wishmas.matching.MatchingDtos.ExclusionRequest;
import com.wishmas.matching.MatchingDtos.ExecuteRequest;
import com.wishmas.matching.MatchingDtos.MyAssignment;
import com.wishmas.matching.MatchingDtos.Readiness;
import com.wishmas.matching.MatchingDtos.Status;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events/{eventId}/matching")
@Tag(name = "Matching", description = "Secret Santa matching. No endpoint returns the full assignment mapping")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class MatchingController {

    private final MatchingService matching;
    private final AssignmentService assignments;

    public MatchingController(MatchingService matching, AssignmentService assignments) {
        this.matching = matching;
        this.assignments = assignments;
    }

    @GetMapping("/configuration")
    @Operation(summary = "Matching rules and exclusions (organizers)")
    public Configuration configuration(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return matching.configuration(eventId, CurrentUser.id(jwt));
    }

    @PutMapping("/configuration")
    public Configuration updateConfiguration(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody ConfigurationRequest request) {
        return matching.updateConfiguration(eventId, CurrentUser.id(jwt), request);
    }

    @PostMapping("/exclusions")
    public Configuration addExclusion(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody ExclusionRequest request) {
        return matching.addExclusion(eventId, CurrentUser.id(jwt), request);
    }

    @DeleteMapping("/exclusions/{exclusionId}")
    public Configuration removeExclusion(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID exclusionId) {
        return matching.removeExclusion(eventId, exclusionId, CurrentUser.id(jwt));
    }

    @PostMapping("/validate")
    @Operation(summary = "Readiness check with a dry run (organizers). Nothing is stored")
    public Readiness validate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return matching.validate(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/execute")
    @Operation(summary = "Run the matching (organizers; idempotent). Rematch: owner only, with a reason")
    public Status execute(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody ExecuteRequest request) {
        return matching.execute(eventId, CurrentUser.id(jwt), request);
    }

    @GetMapping("/status")
    @Operation(summary = "Whether the event is matched (organizers also get readiness and the audit trail)")
    public Status status(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return matching.status(eventId, CurrentUser.id(jwt));
    }

    @GetMapping("/me")
    @Operation(summary = "The caller's own recipient and their wishlist. Never cached")
    public ResponseEntity<MyAssignment> me(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(assignments.mine(eventId, CurrentUser.id(jwt)));
    }
}
