package com.wishmas.cards;

import com.wishmas.cards.CardDtos.CardSettings;
import com.wishmas.cards.CardDtos.Person;
import com.wishmas.cards.CardDtos.ReceivedCard;
import com.wishmas.cards.CardDtos.SendCard;
import com.wishmas.cards.CardDtos.SentCard;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events/{eventId}/cards")
@Tag(name = "Greeting cards", description = "Christmas cards between an event's participants, now or scheduled (see docs/GAMES_AND_CARDS.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class CardController {

    private final CardService cards;

    public CardController(CardService cards) {
        this.cards = cards;
    }

    @GetMapping("/settings")
    @Operation(summary = "Whether cards are on, anonymous cards allowed, the caller can send, and the templates")
    public ResponseEntity<CardSettings> settings(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cards.settings(eventId, CurrentUser.id(jwt)));
    }

    @GetMapping("/recipients")
    public List<Person> recipients(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return cards.recipients(eventId, CurrentUser.id(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send a card now, or schedule it with deliverAt")
    public SentCard send(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody SendCard request) {
        return cards.send(eventId, CurrentUser.id(jwt), request);
    }

    @GetMapping("/received")
    public ResponseEntity<List<ReceivedCard>> received(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cards.received(eventId, CurrentUser.id(jwt)));
    }

    @GetMapping("/sent")
    public ResponseEntity<List<SentCard>> sent(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cards.sent(eventId, CurrentUser.id(jwt)));
    }

    @PostMapping("/{cardId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID cardId) {
        cards.markRead(eventId, cardId, CurrentUser.id(jwt));
    }

    @DeleteMapping("/{cardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Recipient: remove a received card. Sender: cancel a scheduled card")
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID cardId) {
        cards.remove(eventId, cardId, CurrentUser.id(jwt));
    }
}
