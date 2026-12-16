package com.wishmas.christmaswall;

import com.wishmas.christmaswall.WallDtos.Comment;
import com.wishmas.christmaswall.WallDtos.CreateComment;
import com.wishmas.christmaswall.WallDtos.CreatePost;
import com.wishmas.christmaswall.WallDtos.CursorPage;
import com.wishmas.christmaswall.WallDtos.Filter;
import com.wishmas.christmaswall.WallDtos.Like;
import com.wishmas.christmaswall.WallDtos.ModerationItem;
import com.wishmas.christmaswall.WallDtos.ModerationRequest;
import com.wishmas.christmaswall.WallDtos.Post;
import com.wishmas.christmaswall.WallDtos.ReportRequest;
import com.wishmas.christmaswall.WallDtos.UpdatePost;
import com.wishmas.christmaswall.WallDtos.WallInfo;
import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/events/{eventId}/wall")
@Tag(name = "Christmas Wall", description = "Event feed: posts, photos, comments, likes, announcements and moderation (see docs/CHRISTMAS_WALL.md)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class WallController {

    private final WallService wall;

    public WallController(WallService wall) {
        this.wall = wall;
    }

    @GetMapping
    @Operation(summary = "Wall status, the caller's permissions, pinned announcements and the newest announcement")
    public ResponseEntity<WallInfo> info(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(wall.info(eventId, CurrentUser.id(jwt)));
    }

    @GetMapping("/posts")
    @Operation(summary = "Feed, newest first. ALL excludes pinned and archived posts; ARCHIVED is organizer-only. Pass nextCursor as cursor")
    public ResponseEntity<CursorPage<Post>> feed(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID eventId,
            @RequestParam(defaultValue = "ALL") Filter filter,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(wall.feed(eventId, CurrentUser.id(jwt), filter, cursor, size));
    }

    @PostMapping(value = "/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a post with an optional photo (PNG/JPEG, max 5 MB): parts `post` (JSON) and `image`")
    public Post createWithImage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID eventId,
            @Valid @RequestPart("post") CreatePost post,
            @RequestPart(value = "image", required = false) MultipartFile image) throws IOException {
        return wall.create(eventId, CurrentUser.id(jwt), post, image == null || image.isEmpty() ? null : image.getBytes());
    }

    @PostMapping(value = "/posts", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a text post or (organizers) an announcement")
    public Post create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody CreatePost post) {
        return wall.create(eventId, CurrentUser.id(jwt), post, null);
    }

    @PutMapping("/posts/{postId}")
    @Operation(summary = "Edit your own post's text (organizers: any announcement)")
    public Post update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId, @Valid @RequestBody UpdatePost post) {
        return wall.update(eventId, postId, CurrentUser.id(jwt), post);
    }

    @DeleteMapping("/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete your own post (organizers: any post). Comments, likes and the photo go with it")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        wall.delete(eventId, postId, CurrentUser.id(jwt));
    }

    @GetMapping("/posts/{postId}/image")
    @Operation(summary = "The post's photo (re-encoded by the server)")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        WallService.StoredImage image = wall.image(eventId, postId, CurrentUser.id(jwt));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", "inline")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .body(image.data());
    }

    @PutMapping("/posts/{postId}/like")
    public Like like(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        return wall.like(eventId, postId, CurrentUser.id(jwt), true);
    }

    @DeleteMapping("/posts/{postId}/like")
    public Like unlike(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        return wall.like(eventId, postId, CurrentUser.id(jwt), false);
    }

    @PutMapping("/posts/{postId}/pin")
    @Operation(summary = "Organizers: pin an announcement (at most 3)")
    public Post pin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        return wall.pin(eventId, postId, CurrentUser.id(jwt), true);
    }

    @DeleteMapping("/posts/{postId}/pin")
    public Post unpin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        return wall.pin(eventId, postId, CurrentUser.id(jwt), false);
    }

    @PutMapping("/posts/{postId}/archive")
    @Operation(summary = "Organizers: archive an announcement (hidden from participants, unpinned)")
    public Post archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        return wall.archive(eventId, postId, CurrentUser.id(jwt), true);
    }

    @DeleteMapping("/posts/{postId}/archive")
    public Post unarchive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId) {
        return wall.archive(eventId, postId, CurrentUser.id(jwt), false);
    }

    @GetMapping("/posts/{postId}/comments")
    @Operation(summary = "Comments, oldest first. Pass nextCursor as cursor")
    public ResponseEntity<CursorPage<Comment>> comments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID eventId,
            @PathVariable UUID postId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(wall.comments(eventId, postId, CurrentUser.id(jwt), cursor, size));
    }

    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public Comment comment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId, @Valid @RequestBody CreateComment comment) {
        return wall.comment(eventId, postId, CurrentUser.id(jwt), comment);
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID commentId) {
        wall.deleteComment(eventId, commentId, CurrentUser.id(jwt));
    }

    @PostMapping("/posts/{postId}/report")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Report a post to the organizers. The author is not told who reported it")
    public void reportPost(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId, @Valid @RequestBody ReportRequest report) {
        wall.reportPost(eventId, postId, CurrentUser.id(jwt), report);
    }

    @PostMapping("/comments/{commentId}/report")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reportComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID commentId, @Valid @RequestBody ReportRequest report) {
        wall.reportComment(eventId, commentId, CurrentUser.id(jwt), report);
    }

    @GetMapping("/moderation")
    @Operation(summary = "Organizers: reported and hidden posts and comments. Reporters and anonymous authors are never included")
    public ResponseEntity<List<ModerationItem>> moderation(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(wall.moderationQueue(eventId, CurrentUser.id(jwt)));
    }

    @PostMapping("/moderation/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Organizers: HIDE, RESTORE, DISMISS (close reports) or DELETE a post")
    public void moderatePost(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID postId, @Valid @RequestBody ModerationRequest request) {
        wall.moderatePost(eventId, postId, CurrentUser.id(jwt), request.action());
    }

    @PostMapping("/moderation/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moderateComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID commentId, @Valid @RequestBody ModerationRequest request) {
        wall.moderateComment(eventId, commentId, CurrentUser.id(jwt), request.action());
    }
}
