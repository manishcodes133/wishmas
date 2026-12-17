package com.wishmas.auth;

import com.wishmas.config.AuthProperties;
import com.wishmas.users.EmailAddresses;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sign in with Google. Google has already verified the e-mail address, so:
 * <ul>
 *   <li>an existing account with that address is signed in (and marked verified if it was not);</li>
 *   <li>otherwise a new, already-verified account is created. It gets an unusable random password;
 *       the owner can set a real one later through "Forgot your password?".</li>
 * </ul>
 */
@Service
public class GoogleSignInService {

    private static final int MAX_NAME_LENGTH = 100;

    private final GoogleIdTokenVerifier verifier;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final AuthProperties properties;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    GoogleSignInService(
            GoogleIdTokenVerifier verifier,
            UserRepository users,
            PasswordEncoder passwordEncoder,
            SessionService sessions,
            AuthProperties properties,
            TransactionTemplate transactions,
            Clock clock) {
        this.verifier = verifier;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.properties = properties;
        this.transactions = transactions;
        this.clock = clock;
    }

    public SessionService.SessionResult signIn(GoogleIdTokenVerifier.GoogleIdentity identity) {
        String email = EmailAddresses.normalize(identity.email());
        User user;
        try {
            user = transactions.execute(status -> findOrCreate(email, identity.name()));
        } catch (DataIntegrityViolationException ex) {
            // Lost a race with a concurrent sign-up of the same address: that account now exists.
            user = transactions.execute(status -> findOrCreate(email, identity.name()));
        }
        return sessions.startSession(user);
    }

    private User findOrCreate(String email, String googleName) {
        Instant now = Instant.now(clock);
        User existing = users.findByEmail(email).orElse(null);
        if (existing != null) {
            existing.markEmailVerified(now); // Google vouches for the address
            return existing;
        }
        User created = new User(email, passwordEncoder.encode(randomSecret()), displayName(googleName, email), now,
                properties.termsVersion());
        created.markEmailVerified(now);
        return users.saveAndFlush(created);
    }

    private String randomSecret() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String displayName(String googleName, String email) {
        String name = googleName == null ? "" : googleName.replaceAll("[\\p{Cntrl}<>]", " ").trim();
        if (name.isEmpty()) {
            name = email.substring(0, email.indexOf('@'));
        }
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }
}
