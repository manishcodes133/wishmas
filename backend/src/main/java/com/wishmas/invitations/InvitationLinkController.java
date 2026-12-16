package com.wishmas.invitations;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for the holder of an invitation link. The token in the path is the credential. */
@RestController
@RequestMapping("/api/v1/invitations/{token}")
@Tag(name = "Invitations", description = "Inviting people to an organization")
public class InvitationLinkController {

    private final InvitationLinkService links;

    public InvitationLinkController(InvitationLinkService links) {
        this.links = links;
    }

    @GetMapping
    @Operation(summary = "Safe preview of an invitation (public; the unguessable token is the credential)")
    public ResponseEntity<InvitationPreview> preview(@PathVariable String token, HttpServletRequest http) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(links.preview(token, http.getRemoteAddr()));
    }

    @PostMapping("/accept")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
    @Operation(summary = "Accept an invitation. The signed-in, verified account must be the invited address")
    public InvitationAcceptance accept(@AuthenticationPrincipal Jwt jwt, @PathVariable String token) {
        return links.accept(token, CurrentUser.id(jwt));
    }

    @PostMapping("/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
    @Operation(summary = "Decline an invitation")
    public void decline(@AuthenticationPrincipal Jwt jwt, @PathVariable String token) {
        links.decline(token, CurrentUser.id(jwt));
    }
}
