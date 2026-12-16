package com.wishmas.christmaswall;

import com.wishmas.common.exception.FieldValidationException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.stereotype.Component;

/**
 * Turns an uploaded wall photo into a safe image.
 *
 * <p>The upload is never stored as received: the format is judged by content (PNG or JPEG only),
 * size and dimensions are checked before the pixels are decoded (no decompression bombs), the picture
 * is scaled to at most {@value #MAX_OUTPUT_DIMENSION} px and re-encoded. Re-encoding drops metadata
 * (EXIF location included) and anything smuggled into the file.
 */
@Component
class WallImageProcessor {

    static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;
    static final int MAX_SOURCE_DIMENSION = 4096;
    static final int MAX_OUTPUT_DIMENSION = 1600;
    private static final Set<String> ALLOWED_FORMATS = Set.of("png", "jpeg");

    record Processed(String contentType, byte[] data, int width, int height) {}

    Processed process(byte[] upload) {
        if (upload == null || upload.length == 0) {
            throw new FieldValidationException("image", "Choose an image to upload");
        }
        if (upload.length > MAX_UPLOAD_BYTES) {
            throw new FieldValidationException("image", "Image must be 5 MB or smaller");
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
                    throw new FieldValidationException("image", "Image dimensions must be at most 4096 x 4096 pixels");
                }
                BufferedImage source = reader.read(0);
                boolean alpha = source.getColorModel().hasAlpha();
                BufferedImage scaled = scale(source, alpha);
                byte[] data = alpha ? png(scaled) : jpeg(scaled);
                if (data.length > MAX_UPLOAD_BYTES) {
                    throw new FieldValidationException("image", "Image is too large after processing; try a smaller picture");
                }
                return new Processed(alpha ? "image/png" : "image/jpeg", data, scaled.getWidth(), scaled.getHeight());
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

    private static BufferedImage scale(BufferedImage source, boolean alpha) {
        double factor = Math.min(1.0, (double) MAX_OUTPUT_DIMENSION / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * factor));
        int height = Math.max(1, (int) Math.round(source.getHeight() * factor));
        BufferedImage out = new BufferedImage(width, height, alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            if (!alpha) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, width, height);
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", bytes)) {
            throw new IOException("PNG writer unavailable");
        }
        return bytes.toByteArray();
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("JPEG writer unavailable");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.85f);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    private static FieldValidationException invalid() {
        return new FieldValidationException("image", "Upload a PNG or JPEG image");
    }
}
