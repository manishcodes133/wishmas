package com.wishmas.auth;

import com.wishmas.common.exception.ConflictException;
import com.wishmas.config.AuthProperties;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.User;
import com.wishmas.users.UserProfileResponse;
import com.wishmas.users.UserRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService verification;
    private final AuthProperties properties;
    private final Clock clock;

    RegistrationService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            EmailVerificationService verification,
            AuthProperties properties,
            Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.verification = verification;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Creates an unverified account and sends the verification e-mail. Duplicate addresses are
     * rejected explicitly (a product requirement); the endpoint is rate limited to keep that from
     * being a cheap account-enumeration oracle.
     */
    @Transactional
    public UserProfileResponse register(RegisterRequest request) {
        String email = EmailAddresses.normalize(request.email());
        if (users.existsByEmail(email)) {
            throw duplicate();
        }
        User user = new User(
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                Instant.now(clock),
                properties.termsVersion());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw duplicate(); // lost a race with a concurrent registration of the same address
        }
        verification.issueFor(user);
        return UserProfileResponse.from(user, null);
    }

    private static ConflictException duplicate() {
        return new ConflictException("An account with this email address already exists");
    }
}
