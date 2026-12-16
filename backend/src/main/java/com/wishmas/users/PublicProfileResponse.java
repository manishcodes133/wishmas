package com.wishmas.users;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * What another user may see: only what is needed to recognise someone inside a shared organization.
 * Never contains e-mail, phone number, legal name, time zone, language or account state.
 */
@Schema(name = "PublicProfile")
public record PublicProfileResponse(UUID userId, String displayName, String username, String bio, boolean hasAvatar, Long avatarVersion) {}
