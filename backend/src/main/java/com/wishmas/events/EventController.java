package com.wishmas.events;

import com.wishmas.common.api.PageResponse;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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

/**
 * Event endpoints. Controllers never decide permissions or change statuses: services do. Lifecycle
 * transitions are explicit actions (publish, open/close registration, cancel), not a status field.
 */
@RestController
@Tag(name = "Events", description = "Christmas events of an organization")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class EventController {

    private final EventService events;
    private final EventLifecycle lifecycle;

    public EventController(EventService events, EventLifecycle lifecycle) {
        this.events = events;
        this.lifecycle = lifecycle;
    }

    @PostMapping("/api/v1/organizations/{organizationId}/events")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an event (owner/admin). Saved as a draft unless publish=true")
    public EventResponse create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @Valid @RequestBody EventRequest request) {
        return events.create(organizationId, CurrentUser.id(jwt), request);
    }

    @GetMapping("/api/v1/organizations/{organizationId}/events")
    @Operation(summary = "List the organization's events (members; drafts for organizers only)")
    public PageResponse<EventSummary> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String type,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "created") String sort,
            @RequestParam(defaultValue = "desc") String order,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return events.list(organizationId, CurrentUser.id(jwt), status, type, search, sort, order, page, size);
    }

    @GetMapping("/api/v1/events/{eventId}")
    @Operation(summary = "Event details, with the caller's permissions")
    public EventResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return events.get(eventId, CurrentUser.id(jwt));
    }

    @PutMapping("/api/v1/events/{eventId}")
    @Operation(summary = "Update the event's configuration (organizers). What may change depends on the status")
    public EventResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody EventRequest request) {
        return events.update(eventId, CurrentUser.id(jwt), request);
    }

    @GetMapping("/api/v1/events/{eventId}/dashboard")
    @Operation(summary = "Event overview: progress, milestones, things needing attention")
    public EventDashboard dashboard(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return events.dashboard(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/api/v1/events/{eventId}/publish")
    @Operation(summary = "Publish a draft (DRAFT → UPCOMING, or straight to REGISTRATION_OPEN if its opening time passed)")
    public EventResponse publish(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        lifecycle.publish(eventId, CurrentUser.id(jwt));
        return events.get(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/api/v1/events/{eventId}/registration/open")
    @Operation(summary = "Open registration. Before its scheduled time this needs override=true, which is recorded")
    public EventResponse openRegistration(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @RequestParam(defaultValue = "false") boolean override) {
        lifecycle.openRegistration(eventId, CurrentUser.id(jwt), override);
        return events.get(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/api/v1/events/{eventId}/registration/close")
    @Operation(summary = "Close registration")
    public EventResponse closeRegistration(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        lifecycle.closeRegistration(eventId, CurrentUser.id(jwt));
        return events.get(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/api/v1/events/{eventId}/cancel")
    @Operation(summary = "Cancel the event (reason required). The event and its history are kept")
    public EventResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody CancelEventRequest request) {
        lifecycle.cancel(eventId, CurrentUser.id(jwt), request.reason());
        return events.get(eventId, CurrentUser.id(jwt));
    }
}
