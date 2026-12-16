package com.wishmas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.validation.StrongPassword;
import com.wishmas.common.validation.StrongPasswordValidator;
import com.wishmas.users.AvatarProcessor;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Pure unit tests (no Spring, no containers) for the security building blocks. */
class SecurityPrimitivesTests {

    record Holder(@StrongPassword String password) {}

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<ConstraintViolation<Holder>> check(String password) {
        return validator.validate(new Holder(password));
    }

    @Test
    void passwordPolicyEnforcesLengthByteLimitAndCommonPasswords() {
        assertThat(check("correct horse battery staple")).isEmpty();
        assertThat(check("0123456789abcdef")).isEmpty(); // no composition rules
        assertThat(check("åäö-üñí-çéø-ß£€")).isEmpty(); // 15 chars but < 72 bytes

        assertThat(check("short")).hasSize(1);
        assertThat(check("Password123")).hasSize(1); // case-insensitive common-password check
        assertThat(check("          ")).hasSize(1); // only whitespace
        assertThat(check("x".repeat(StrongPasswordValidator.MAX_BYTES + 1))).hasSize(1);
        // 40 two-byte characters = 80 bytes: short in characters, too long in bytes.
        assertThat(check("é".repeat(40))).hasSize(1);
        assertThat(check(null)).isEmpty(); // @NotBlank reports null
    }

    @Test
    void generatedTokensAreLongUrlSafeAndUnique() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String token = TokenGenerator.newToken();
            assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+"); // 256 bits, Base64url without padding
            assertThat(seen.add(token)).isTrue();
        }
    }

    @Test
    void tokenHashIsAStableSha256HexDigestThatRevealsNothingAboutTheToken() {
        String token = "abc";
        assertThat(TokenGenerator.hash(token))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
                .doesNotContain(token);
        assertThat(TokenGenerator.hash(token)).isEqualTo(TokenGenerator.hash(token));
    }

    @Test
    void avatarProcessorReEncodesToASquarePngAndRejectsEverythingElse() throws Exception {
        AvatarProcessor processor = new AvatarProcessor();

        AvatarProcessor.Processed processed = processor.process(image("jpg", 800, 200));
        assertThat(processed.contentType()).isEqualTo("image/png");
        BufferedImage out = ImageIO.read(new ByteArrayInputStream(processed.data()));
        assertThat(out.getWidth()).isEqualTo(256);
        assertThat(out.getHeight()).isEqualTo(256);

        assertThatThrownBy(() -> processor.process(null)).isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> processor.process(new byte[0])).isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> processor.process("GIF89a not really".getBytes())).isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> processor.process(image("gif", 10, 10))).isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> processor.process(new byte[(int) AvatarProcessor.MAX_UPLOAD_BYTES + 1]))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("2 MB");
    }

    @Test
    void avatarProcessorRefusesDecompressionBombs() throws Exception {
        // A tiny file that declares enormous dimensions must be rejected before it is decoded.
        byte[] huge = image("png", 5000, 5000);
        assertThatThrownBy(() -> new AvatarProcessor().process(huge))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("4096");
    }

    private static byte[] image(String format, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }
}
