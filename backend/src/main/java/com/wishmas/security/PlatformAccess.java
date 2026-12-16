package com.wishmas.security;

import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.users.PlatformRole;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Platform-level authorization, separate from organization roles. The role is read from the
 * database on every call (not trusted from the access token), so a demotion or suspension applies
 * immediately.
 */
@Component
public class PlatformAccess {

    private final JdbcTemplate jdbc;

    PlatformAccess(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The caller's platform role; USER for anyone without staff rights or not ACTIVE. */
    public PlatformRole roleOf(UUID userId) {
        return jdbc.query("select platform_role from users where id = ? and status = 'ACTIVE'",
                        (rs, i) -> PlatformRole.valueOf(rs.getString(1)), userId)
                .stream().findFirst().orElse(PlatformRole.USER);
    }

    /** Moderator or admin. */
    public PlatformRole requireStaff(UUID userId) {
        PlatformRole role = roleOf(userId);
        if (!role.isStaff()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Platform staff only");
        }
        return role;
    }

    public void requireAdmin(UUID userId) {
        if (roleOf(userId) != PlatformRole.PLATFORM_ADMIN) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Platform administrators only");
        }
    }
}
