package com.wishmas.organizations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

/** The extended profile and what other people may see of it. */
class ExtendedProfileTests extends OrganizationIntegrationTest {

    private static final String PROFILE = "/api/v1/users/me/profile";

    private String body(String first, String last, String display, String username, String phone, String bio) {
        return """
                {"firstName":%s,"lastName":%s,"displayName":%s,"username":%s,"phoneNumber":%s,"bio":%s,
                 "timeZone":"Europe/Paris","preferredLanguage":"fr"}
                """.formatted(q(first), q(last), q(display), q(username), q(phone), q(bio));
    }

    private static String q(String value) {
        return value == null ? "null" : "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private byte[] png() throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    // ---------------------------------------------------------------- own profile

    @Test
    void viewingMyProfileDerivesNamesFromRegistrationAndNeverLeaksSecrets() throws Exception {
        Account alice = newAccount();

        String json = mvc.perform(getAs(alice, PROFILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(alice.email()))
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.lastName").value("User"))
                .andExpect(jsonPath("$.timeZone").value("UTC"))
                .andExpect(jsonPath("$.preferredLanguage").value("en"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContainIgnoringCase("password").doesNotContainIgnoringCase("hash").doesNotContain("bcrypt").doesNotContainIgnoringCase("token");
    }

    @Test
    void updatingMyProfileSavesEveryPermittedFieldAndKeepsTheAccountInStep() throws Exception {
        Account alice = newAccount();

        mvc.perform(putAs(alice, PROFILE, body("Alice", "Liddell", "Ali", "Alice_L", "+33 1 23 45 67 89", "Loves tea.\nAnd chess.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Alice"))
                .andExpect(jsonPath("$.lastName").value("Liddell"))
                .andExpect(jsonPath("$.fullName").value("Alice Liddell"))
                .andExpect(jsonPath("$.displayName").value("Ali"))
                .andExpect(jsonPath("$.effectiveName").value("Ali"))
                .andExpect(jsonPath("$.username").value("alice_l"))
                .andExpect(jsonPath("$.phoneNumber").value("+33 1 23 45 67 89"))
                .andExpect(jsonPath("$.bio").value("Loves tea.\nAnd chess."))
                .andExpect(jsonPath("$.timeZone").value("Europe/Paris"))
                .andExpect(jsonPath("$.preferredLanguage").value("fr"));

        // The account endpoint from the authentication phase sees the same data.
        mvc.perform(getAs(alice, "/api/v1/users/me"))
                .andExpect(jsonPath("$.fullName").value("Alice Liddell"))
                .andExpect(jsonPath("$.displayName").value("Ali"))
                .andExpect(jsonPath("$.preferences.timeZone").value("Europe/Paris"));

        // Blank optional fields clear the value.
        mvc.perform(putAs(alice, PROFILE, body("Alice", "", "", "", "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").doesNotExist())
                .andExpect(jsonPath("$.displayName").doesNotExist())
                .andExpect(jsonPath("$.username").doesNotExist())
                .andExpect(jsonPath("$.bio").doesNotExist())
                .andExpect(jsonPath("$.fullName").value("Alice"));
    }

    @Test
    void theEmailAddressCannotBeChangedThroughTheProfile() throws Exception {
        Account alice = newAccount();
        String attack = """
                {"firstName":"Alice","timeZone":"UTC","preferredLanguage":"en",
                 "email":"attacker@example.com","emailVerified":false,"role":"ADMIN","platformRole":"ADMIN","passwordHash":"x","id":"%s"}
                """.formatted(UUID.randomUUID());

        mvc.perform(putAs(alice, PROFILE, attack)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(alice.email()));

        assertThat(jdbc.queryForObject("select email from users where id = ?", String.class, alice.id())).isEqualTo(alice.email());
        assertThat(jdbc.queryForObject("select platform_role from users where id = ?", String.class, alice.id())).isEqualTo("USER");
        assertThat(jdbc.queryForObject("select email_verified_at is not null from users where id = ?", Boolean.class, alice.id())).isTrue();
        assertThat(jdbc.queryForObject("select password_hash like '{bcrypt}%' from users where id = ?", Boolean.class, alice.id())).isTrue();
    }

    @Test
    void invalidProfileInputIsRejected() throws Exception {
        Account alice = newAccount();
        for (String bad : new String[] {
            body("", null, null, null, null, null),
            body("<b>Alice</b>", null, null, null, null, null),
            body("Alice", null, null, "x", null, null),
            body("Alice", null, null, "has space", null, null),
            body("Alice", null, null, null, "call-me-maybe", null),
            body("Alice", null, null, null, null, "<script>alert(1)</script>"),
            body("Alice", null, null, null, null, "x".repeat(501)),
            body("Alice", null, null, null, null, null).replace("Europe/Paris", "Mars/Olympus"),
            body("Alice", null, null, null, null, null).replace("\"fr\"", "\"not a language\""),
        }) {
            mvc.perform(putAs(alice, PROFILE, bad)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void usernamesAreUniqueCaseInsensitivelyButYouMayKeepYourOwn() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        String name = "user_" + UUID.randomUUID().toString().substring(0, 8);

        mvc.perform(putAs(alice, PROFILE, body("Alice", null, null, name, null, null))).andExpect(status().isOk());
        mvc.perform(putAs(alice, PROFILE, body("Alice", null, null, name, null, "saved again"))).andExpect(status().isOk());

        mvc.perform(putAs(bob, PROFILE, body("Bob", null, null, name.toUpperCase(), null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("username"))
                .andExpect(jsonPath("$.errors[0].message").value(containsString("already taken")));
    }

    @Test
    void thereIsNoWayToWriteSomeoneElsesProfile() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();

        mvc.perform(put("/api/v1/users/" + bob.id() + "/profile")
                        .header(HttpHeaders.AUTHORIZATION, alice.authorization())
                        .contentType("application/json")
                        .content(body("Hacked", null, "Hacked", null, null, null)))
                .andExpect(status().is4xxClientError());
        // A body naming another user does not redirect the write either: it always lands on the caller.
        mvc.perform(putAs(alice, PROFILE, "{\"userId\":\"" + bob.id() + "\",\"firstName\":\"Mine\",\"timeZone\":\"UTC\",\"preferredLanguage\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(alice.id().toString()));

        assertThat(jdbc.queryForObject("select full_name from users where id = ?", String.class, bob.id())).isEqualTo("Test User");
    }

    @Test
    void profileEndpointsRequireAuthentication() throws Exception {
        mvc.perform(get(PROFILE)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/" + UUID.randomUUID() + "/profile")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/" + UUID.randomUUID() + "/avatar")).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- what others may see

    @Test
    void peopleInASharedOrganizationSeeOnlyTheNarrowPublicProfile() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        mvc.perform(putAs(alice, PROFILE, body("Alice", "Liddell", "Ali", "ali_l", "+33 1 23 45 67 89", "Hello there")))
                .andExpect(status().isOk());
        UUID org = createPrivateOrg(alice);
        addMember(org, bob, "MEMBER");

        String json = mvc.perform(getAs(bob, "/api/v1/users/" + alice.id() + "/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(alice.id().toString()))
                .andExpect(jsonPath("$.displayName").value("Ali"))
                .andExpect(jsonPath("$.username").value("ali_l"))
                .andExpect(jsonPath("$.bio").value("Hello there"))
                .andReturn().getResponse().getContentAsString();

        assertThat(json)
                .doesNotContain(alice.email())
                .doesNotContain("+33")
                .doesNotContain("Liddell")
                .doesNotContain("Europe/Paris")
                .doesNotContainIgnoringCase("email")
                .doesNotContainIgnoringCase("phone")
                .doesNotContainIgnoringCase("timeZone")
                .doesNotContainIgnoringCase("language");
    }

    @Test
    void strangersAndFormerMembersCannotSeeAProfileAtAll() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        Account stranger = newAccount();
        UUID org = createPrivateOrg(alice);
        addMember(org, bob, "MEMBER");

        mvc.perform(getAs(stranger, "/api/v1/users/" + alice.id() + "/profile")).andExpect(status().isNotFound());
        mvc.perform(getAs(stranger, "/api/v1/users/" + UUID.randomUUID() + "/profile")).andExpect(status().isNotFound());

        mvc.perform(getAs(bob, "/api/v1/users/" + alice.id() + "/profile")).andExpect(status().isOk());
        mvc.perform(postAs(bob, "/api/v1/organizations/" + org + "/leave", "{}")).andExpect(status().isNoContent());
        mvc.perform(getAs(bob, "/api/v1/users/" + alice.id() + "/profile")).andExpect(status().isNotFound());

        // Sharing only a SUSPENDED membership is not sharing.
        Account carol = newAccount();
        addMember(org, carol, "MEMBER", "SUSPENDED");
        mvc.perform(getAs(carol, "/api/v1/users/" + alice.id() + "/profile")).andExpect(status().isNotFound());
    }

    @Test
    void theOwnPublicViewIsAlwaysAvailable() throws Exception {
        Account alice = newAccount();
        mvc.perform(getAs(alice, "/api/v1/users/" + alice.id() + "/profile")).andExpect(status().isOk());
    }

    @Test
    void anotherMembersPictureFollowsTheSameVisibilityRule() throws Exception {
        Account alice = newAccount();
        Account bob = newAccount();
        Account stranger = newAccount();
        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/users/me/avatar")
                        .file(new MockMultipartFile("file", "a.png", "image/png", png()))
                        .header(HttpHeaders.AUTHORIZATION, alice.authorization()))
                .andExpect(status().isOk());
        UUID org = createPrivateOrg(alice);
        addMember(org, bob, "MEMBER");

        mvc.perform(getAs(bob, "/api/v1/users/" + alice.id() + "/avatar")).andExpect(status().isOk());
        mvc.perform(getAs(bob, "/api/v1/users/" + alice.id() + "/profile")).andExpect(jsonPath("$.hasAvatar").value(true));
        mvc.perform(getAs(stranger, "/api/v1/users/" + alice.id() + "/avatar")).andExpect(status().isNotFound());
    }
}
