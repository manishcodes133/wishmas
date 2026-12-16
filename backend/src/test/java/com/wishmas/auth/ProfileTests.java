package com.wishmas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/** Acceptance criterion 11: users can view and update their profile. */
class ProfileTests extends AuthIntegrationTest {

    private String auth(MvcResult session) throws Exception {
        return bearer(session);
    }

    private static byte[] image(String format, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, (x * 7 + y * 13) & 0xFFFFFF);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    @Test
    void viewingTheProfileNeverExposesSecrets() throws Exception {
        String email = uniqueEmail();
        MvcResult session = registerVerifyLogin(email);

        String body = mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, auth(session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.displayName").doesNotExist())
                .andExpect(jsonPath("$.effectiveName").value("Test User"))
                .andExpect(jsonPath("$.hasAvatar").value(false))
                .andExpect(jsonPath("$.preferences.timeZone").value("UTC"))
                .andExpect(jsonPath("$.preferences.emailNotifications").value(true))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContainIgnoringCase("password").doesNotContainIgnoringCase("hash").doesNotContain("bcrypt");
    }

    @Test
    void nameAndDisplayNameCanBeEditedAndCleared() throws Exception {
        MvcResult session = registerVerifyLogin(uniqueEmail());

        mvc.perform(patch("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, auth(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "  Amelia Santos ", "displayName", "Mia")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Amelia Santos"))
                .andExpect(jsonPath("$.displayName").value("Mia"))
                .andExpect(jsonPath("$.effectiveName").value("Mia"));

        mvc.perform(patch("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, auth(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "Amelia Santos", "displayName", "  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").doesNotExist())
                .andExpect(jsonPath("$.effectiveName").value("Amelia Santos"));

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, auth(session)))
                .andExpect(jsonPath("$.fullName").value("Amelia Santos"));
    }

    @Test
    void invalidNamesAreRejected() throws Exception {
        MvcResult session = registerVerifyLogin(uniqueEmail());

        mvc.perform(patch("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, auth(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "", "displayName", "<script>")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("fullName")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("displayName")));
    }

    @Test
    void preferencesAreStoredAndValidated() throws Exception {
        MvcResult session = registerVerifyLogin(uniqueEmail());

        mvc.perform(put("/api/v1/users/me/preferences")
                        .header(HttpHeaders.AUTHORIZATION, auth(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("timeZone", "Europe/London", "emailNotifications", "false", "reminderEmails", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferences.timeZone").value("Europe/London"))
                .andExpect(jsonPath("$.preferences.emailNotifications").value(false))
                .andExpect(jsonPath("$.preferences.reminderEmails").value(true));

        mvc.perform(put("/api/v1/users/me/preferences")
                        .header(HttpHeaders.AUTHORIZATION, auth(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("timeZone", "Mars/Olympus", "emailNotifications", "true", "reminderEmails", "true")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("timeZone"));
    }

    @Test
    void profilePictureCanBeUploadedServedReplacedAndRemoved() throws Exception {
        MvcResult session = registerVerifyLogin(uniqueEmail());
        String auth = auth(session);

        mvc.perform(get("/api/v1/users/me/avatar").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isNotFound());

        MockMultipartFile jpeg = new MockMultipartFile("file", "me.jpg", "image/jpeg", image("jpg", 640, 480));
        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/users/me/avatar").file(jpeg).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasAvatar").value(true))
                .andExpect(jsonPath("$.avatarVersion").isNumber());

        MvcResult served = mvc.perform(get("/api/v1/users/me/avatar").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn();
        // Re-encoded to a 256x256 square PNG, whatever was uploaded.
        BufferedImage stored = ImageIO.read(new ByteArrayInputStream(served.getResponse().getContentAsByteArray()));
        assertThat(stored.getWidth()).isEqualTo(256);
        assertThat(stored.getHeight()).isEqualTo(256);

        MockMultipartFile png = new MockMultipartFile("file", "me.png", "image/png", image("png", 100, 300));
        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/users/me/avatar").file(png).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasAvatar").value(true));

        mvc.perform(delete("/api/v1/users/me/avatar").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasAvatar").value(false));
        mvc.perform(get("/api/v1/users/me/avatar").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadsThatAreNotGenuinePngOrJpegImagesAreRejected() throws Exception {
        MvcResult session = registerVerifyLogin(uniqueEmail());
        String auth = auth(session);

        // A script that merely claims to be an image.
        MockMultipartFile disguised = new MockMultipartFile("file", "x.png", "image/png", "<script>alert(1)</script>".getBytes());
        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/users/me/avatar").file(disguised).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("file"));

        // A real image in a format outside the allow-list.
        MockMultipartFile gif = new MockMultipartFile("file", "x.gif", "image/gif", image("gif", 32, 32));
        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/users/me/avatar").file(gif).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest());

        MockMultipartFile empty = new MockMultipartFile("file", "x.png", "image/png", new byte[0]);
        mvc.perform(multipart(HttpMethod.PUT, "/api/v1/users/me/avatar").file(empty).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.hasAvatar").value(false));
    }

    @Test
    void oversizedUploadsAreRejected() throws Exception {
        MvcResult session = registerVerifyLogin(uniqueEmail());
        MockMultipartFile big = new MockMultipartFile("file", "big.png", "image/png", new byte[3 * 1024 * 1024]);

        int status = mvc.perform(multipart(HttpMethod.PUT, "/api/v1/users/me/avatar").file(big).header(HttpHeaders.AUTHORIZATION, auth(session)))
                .andReturn().getResponse().getStatus();
        assertThat(status).isIn(400, 413);
    }

    @Test
    void profileEndpointsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/users/me/preferences").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/me/avatar")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/users/me/avatar")).andExpect(status().isUnauthorized());
    }

    @Test
    void usersOnlyEverSeeTheirOwnProfile() throws Exception {
        MvcResult alice = registerVerifyLogin(uniqueEmail());
        String bobEmail = uniqueEmail();
        MvcResult bob = registerVerifyLogin(bobEmail);

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, auth(bob)))
                .andExpect(jsonPath("$.email").value(bobEmail));
        mvc.perform(patch("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, auth(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "Alice Only", "displayName", null)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, auth(bob)))
                .andExpect(jsonPath("$.fullName").value("Test User"));
    }
}
