package com.wishmas.participants;

import com.wishmas.common.api.PageResponse;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.participants.ParticipantDtos.AddParticipantRequest;
import com.wishmas.participants.ParticipantDtos.DecisionRequest;
import com.wishmas.participants.ParticipantDtos.JoinLinkCreated;
import com.wishmas.participants.ParticipantDtos.JoinLinkStatus;
import com.wishmas.participants.ParticipantDtos.JoinRequest;
import com.wishmas.participants.ParticipantDtos.MyEvent;
import com.wishmas.participants.ParticipantDtos.MyParticipation;
import com.wishmas.participants.ParticipantDtos.ParticipantView;
import com.wishmas.participants.ParticipantDtos.Summary;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Event participants", description = "Registration and participant management")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class ParticipantController {

    private static final String BASE = "/api/v1/events/{eventId}/participants";

    private final ParticipantService service;

    public ParticipantController(ParticipantService service) {
        this.service = service;
    }

    @PostMapping(BASE + "/join")
    @Operation(summary = "Register for the event (organization members; optional join-link token)")
    public MyParticipation join(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody(required = false) JoinRequest request) {
        return service.join(eventId, CurrentUser.id(jwt), request == null ? null : request.linkToken());
    }

    @PostMapping(BASE + "/leave")
    @Operation(summary = "Withdraw from the event, or cancel a pending request")
    public MyParticipation leave(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.leave(eventId, CurrentUser.id(jwt));
    }

    @GetMapping(BASE + "/me")
    @Operation(summary = "The caller's participation and what they can do now")
    public MyParticipation me(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.me(eventId, CurrentUser.id(jwt));
    }

    @PostMapping(BASE + "/me/onboarding")
    @Operation(summary = "Mark the caller's onboarding as complete")
    public MyParticipation completeOnboarding(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.completeOnboarding(eventId, CurrentUser.id(jwt));
    }

    @GetMapping(BASE)
    @Operation(summary = "Participants (organizers: all, filterable; confirmed participants: approved names only)")
    public PageResponse<ParticipantView> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID eventId,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(eventId, CurrentUser.id(jwt), status, search, page, size);
    }

    @GetMapping(BASE + "/summary")
    @Operation(summary = "Counts, capacity and minimum (status breakdown for organizers only)")
    public Summary summary(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.summary(eventId, CurrentUser.id(jwt));
    }

    @PostMapping(BASE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an organization member as an approved participant (organizers)")
    public ParticipantView add(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody AddParticipantRequest request) {
        return service.add(eventId, request.userId(), CurrentUser.id(jwt));
    }

    @PostMapping(BASE + "/{participantId}/approve")
    @Operation(summary = "Approve a pending registration (organizers)")
    public ParticipantView approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID participantId) {
        return service.approve(eventId, participantId, CurrentUser.id(jwt));
    }

    @PostMapping(BASE + "/{participantId}/reject")
    @Operation(summary = "Reject a pending registration (organizers; optional reason)")
    public ParticipantView reject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID eventId,
            @PathVariable UUID participantId,
            @Valid @RequestBody(required = false) DecisionRequest request) {
        return service.reject(eventId, participantId, CurrentUser.id(jwt), request == null ? null : request.reason());
    }

    @PostMapping(BASE + "/{participantId}/remove")
    @Operation(summary = "Remove a participant before matching (organizers; optional reason)")
    public ParticipantView remove(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID eventId,
            @PathVariable UUID participantId,
            @Valid @RequestBody(required = false) DecisionRequest request) {
        return service.remove(eventId, participantId, CurrentUser.id(jwt), request == null ? null : request.reason());
    }

    @GetMapping("/api/v1/events/{eventId}/join-link")
    @Operation(summary = "Whether a shareable join link exists (organizers)")
    public JoinLinkStatus joinLink(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.joinLink(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/api/v1/events/{eventId}/join-link")
    @Operation(summary = "Create a new join link; the token is shown once and any older link stops working")
    public JoinLinkCreated createJoinLink(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.createJoinLink(eventId, CurrentUser.id(jwt));
    }

    @DeleteMapping("/api/v1/events/{eventId}/join-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Disable the join link")
    public void disableJoinLink(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        service.disableJoinLink(eventId, CurrentUser.id(jwt));
    }

    @GetMapping("/api/v1/users/me/events")
    @Operation(summary = "Events the caller takes part in (scope=active|all)")
    public PageResponse<MyEvent> myEvents(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "active") String scope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.myEvents(CurrentUser.id(jwt), scope, page, size);
    }
}
