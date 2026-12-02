package com.labelly.util;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;

public final class SignatureUtil {

    public static final String PNG_PREFIX = "data:image/png;base64,";
    public static final int MAX_BYTES = 500_000;
    public static final int MIN_INK_PIXELS = 200;
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G'};

    private SignatureUtil() {
    }

    public static byte[] decode(String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith(PNG_PREFIX)) {
            throw new IllegalArgumentException("Invalid signature.");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(dataUrl.substring(PNG_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid signature.");
        }
        if (bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("Signature image is too large.");
        }
        if (bytes.length < PNG_MAGIC.length) {
            throw new IllegalArgumentException("Invalid signature.");
        }
        for (int i = 0; i < PNG_MAGIC.length; i++) {
            if (bytes[i] != PNG_MAGIC[i]) {
                throw new IllegalArgumentException("Invalid signature.");
            }
        }
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid signature.");
        }
        if (image == null) {
            throw new IllegalArgumentException("Invalid signature.");
        }
        if (countInk(image) < MIN_INK_PIXELS) {
            throw new IllegalArgumentException("Signature is empty. Please sign again.");
        }
        return bytes;
    }

    static int countInk(BufferedImage image) {
        int ink = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                int alpha = (argb >>> 24) & 0xFF;
                int red = (argb >> 16) & 0xFF;
                int green = (argb >> 8) & 0xFF;
                int blue = argb & 0xFF;
                if (alpha > 128 && (red + green + blue) / 3 < 128) {
                    ink++;
                }
            }
        }
        return ink;
    }
}
