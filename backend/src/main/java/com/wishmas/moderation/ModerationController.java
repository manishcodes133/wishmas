package com.wishmas.moderation;

import com.wishmas.common.api.PageResponse;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.moderation.ModerationDtos.CaseView;
import com.wishmas.moderation.ModerationDtos.JustificationRequest;
import com.wishmas.moderation.ModerationDtos.NoteRequest;
import com.wishmas.moderation.ModerationDtos.Person;
import com.wishmas.moderation.ModerationDtos.QueueItem;
import com.wishmas.moderation.ModerationDtos.ReportedContent;
import com.wishmas.moderation.ModerationDtos.Source;
import com.wishmas.moderation.ModerationDtos.StatusRequest;
import com.wishmas.moderation.ModerationDtos.SuspendRequest;
import com.wishmas.moderation.ModerationDtos.UserReportRequest;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Moderation", description = "Platform moderation queue and user reports (see docs/PLATFORM_ADMIN.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class ModerationController {

    private static final String BASE = "/api/v1/admin/moderation";

    private final ModerationService moderation;

    public ModerationController(ModerationService moderation) {
        this.moderation = moderation;
    }

    @GetMapping(BASE)
    @Operation(summary = "Staff: the moderation queue (metadata only)")
    public PageResponse<QueueItem> queue(
            @RequestParam(defaultValue = "active") String view,
            @RequestParam(required = false) Source source,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return moderation.queue(CurrentUser.id(jwt), view, source, page, size);
    }

    @GetMapping(BASE + "/{source}/{reportId}")
    @Operation(summary = "Staff: one case with notes and history")
    public CaseView view(@PathVariable Source source, @PathVariable UUID reportId, @AuthenticationPrincipal Jwt jwt) {
        return moderation.view(CurrentUser.id(jwt), source, reportId);
    }

    @PutMapping(BASE + "/{source}/{reportId}/status")
    @Operation(summary = "Staff: set the review status (and resolution when resolving)")
    public CaseView status(@PathVariable Source source, @PathVariable UUID reportId, @Valid @RequestBody StatusRequest request, @AuthenticationPrincipal Jwt jwt) {
        return moderation.setStatus(CurrentUser.id(jwt), source, reportId, request.status(), request.resolution(), request.note());
    }

    @PostMapping(BASE + "/{source}/{reportId}/notes")
    @Operation(summary = "Staff: add a moderator note")
    public CaseView note(@PathVariable Source source, @PathVariable UUID reportId, @Valid @RequestBody NoteRequest request, @AuthenticationPrincipal Jwt jwt) {
        return moderation.addNote(CurrentUser.id(jwt), source, reportId, request.body());
    }

    @PostMapping(BASE + "/{source}/{reportId}/content")
    @Operation(summary = "Staff: read the reported item's text (justification required, audited)")
    public ResponseEntity<ReportedContent> content(
            @PathVariable Source source, @PathVariable UUID reportId, @Valid @RequestBody JustificationRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(moderation.content(CurrentUser.id(jwt), source, reportId, request.justification()));
    }

    @PostMapping(BASE + "/{source}/{reportId}/author")
    @Operation(summary = "Admins: who wrote the reported item (justification required, audited)")
    public ResponseEntity<Person> author(
            @PathVariable Source source, @PathVariable UUID reportId, @Valid @RequestBody JustificationRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(moderation.revealAuthor(CurrentUser.id(jwt), source, reportId, request.justification()));
    }

    @PostMapping(BASE + "/{source}/{reportId}/hide")
    @Operation(summary = "Staff: hide reported Christmas Wall content and resolve the case")
    public CaseView hide(@PathVariable Source source, @PathVariable UUID reportId, @RequestBody(required = false) NoteRequest request, @AuthenticationPrincipal Jwt jwt) {
        return moderation.hide(CurrentUser.id(jwt), source, reportId, request == null ? null : request.body());
    }

    @PostMapping(BASE + "/{source}/{reportId}/suspend")
    @Operation(summary = "Admins: suspend the reported user or author and resolve the case")
    public CaseView suspend(@PathVariable Source source, @PathVariable UUID reportId, @Valid @RequestBody SuspendRequest request, @AuthenticationPrincipal Jwt jwt) {
        return moderation.suspendAuthor(CurrentUser.id(jwt), source, reportId, request.reason());
    }

    @PostMapping("/api/v1/users/{userId}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Report a member of one of your organizations to Wishmas moderators")
    public void reportUser(@PathVariable UUID userId, @Valid @RequestBody UserReportRequest request, @AuthenticationPrincipal Jwt jwt) {
        moderation.reportUser(CurrentUser.id(jwt), userId, request);
    }
}
