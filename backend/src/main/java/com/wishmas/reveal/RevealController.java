package com.wishmas.reveal;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.reveal.RevealDtos.GuessRequest;
import com.wishmas.reveal.RevealDtos.RevealView;
import com.wishmas.reveal.RevealDtos.UpdateSettings;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events/{eventId}/reveal")
@Tag(name = "Reveal", description = "Guess Your Santa and the final reveal (see docs/REVEAL.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class RevealController {

    private final RevealService reveals;

    public RevealController(RevealService reveals) {
        this.reveals = reveals;
    }

    @GetMapping
    @Operation(summary = "The reveal state for the caller: countdown, own guesses, and after the reveal their own Santa only")
    public RevealView view(@PathVariable UUID eventId, @AuthenticationPrincipal Jwt jwt) {
        return reveals.view(eventId, CurrentUser.id(jwt));
    }

    @PostMapping("/guesses")
    @Operation(summary = "Guess who your Secret Santa is (the response never says whether it is right)")
    public RevealView guess(@PathVariable UUID eventId, @Valid @RequestBody GuessRequest request, @AuthenticationPrincipal Jwt jwt) {
        return reveals.guess(eventId, CurrentUser.id(jwt), request.guessedUserId());
    }

    @PutMapping("/settings")
    @Operation(summary = "Organizers: guessing, reveal date and mode, reveal message and post-reveal behaviour")
    public RevealView updateSettings(@PathVariable UUID eventId, @Valid @RequestBody UpdateSettings request, @AuthenticationPrincipal Jwt jwt) {
        return reveals.updateSettings(eventId, CurrentUser.id(jwt), request);
    }

    @PostMapping
    @Operation(summary = "Organizers: reveal now. Idempotent: repeating it returns the revealed state")
    public RevealView reveal(@PathVariable UUID eventId, @AuthenticationPrincipal Jwt jwt) {
        return reveals.reveal(eventId, CurrentUser.id(jwt));
    }
}
