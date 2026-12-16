package com.wishmas.users;

import com.wishmas.common.exception.FieldValidationException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Turns an uploaded picture into a safe, small, square PNG.
 *
 * <p>The upload is never stored or served as received: it is decoded (PNG or JPEG only, judged by
 * content and not by the client-supplied type or file name), size-checked before decoding to defeat
 * decompression bombs, centre-cropped and re-encoded. That strips metadata and any payload
 * smuggled into the file.
 */
@Component
public class AvatarProcessor {

    public static final long MAX_UPLOAD_BYTES = 2L * 1024 * 1024;
    static final int MAX_SOURCE_DIMENSION = 4096;
    static final int OUTPUT_SIZE = 256;
    private static final Set<String> ALLOWED_FORMATS = Set.of("png", "jpeg");

    public record Processed(String contentType, byte[] data) {}

    public Processed process(byte[] upload) {
        if (upload == null || upload.length == 0) {
            throw new FieldValidationException("file", "Choose an image to upload");
        }
        if (upload.length > MAX_UPLOAD_BYTES) {
            throw new FieldValidationException("file", "Image must be 2 MB or smaller");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalid();
            }
            ImageReader reader = readers.next();
            try {
                if (!ALLOWED_FORMATS.contains(reader.getFormatName().toLowerCase())) {
                    throw invalid();
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_SOURCE_DIMENSION || height > MAX_SOURCE_DIMENSION) {
                    throw new FieldValidationException("file", "Image dimensions must be at most 4096 x 4096 pixels");
                }
                BufferedImage source = reader.read(0);
                return new Processed("image/png", encode(cropAndScale(source)));
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException ex) {
            if (ex instanceof FieldValidationException fve) {
                throw fve;
            }
            throw invalid();
        }
    }

    private static BufferedImage cropAndScale(BufferedImage source) {
        int side = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - side) / 2;
        int y = (source.getHeight() - side) / 2;
        BufferedImage out = new BufferedImage(OUTPUT_SIZE, OUTPUT_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, OUTPUT_SIZE, OUTPUT_SIZE, x, y, x + side, y + side, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static byte[] encode(BufferedImage image) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", bytes)) {
            throw new IOException("PNG writer unavailable");
        }
        return bytes.toByteArray();
    }

    private static FieldValidationException invalid() {
        return new FieldValidationException("file", "Upload a PNG or JPEG image");
    }
}
