package com.labelly.ocr;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

public final class ImageUtil {

    private ImageUtil() {
    }

    public static BufferedImage read(byte[] bytes) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null) {
            throw new IOException("Unsupported image format");
        }
        return toRgb(image);
    }

    public static BufferedImage toRgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
        g.drawImage(source, 0, 0, null);
        g.dispose();
        return rgb;
    }

    public static BufferedImage limitSide(BufferedImage image, int maxSide) {
        int width = image.getWidth();
        int height = image.getHeight();
        int longest = Math.max(width, height);
        if (longest <= maxSide) {
            return image;
        }
        double scale = (double) maxSide / longest;
        int newWidth = Math.max(1, (int) Math.round(width * scale));
        int newHeight = Math.max(1, (int) Math.round(height * scale));
        BufferedImage scaled = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(image, 0, 0, newWidth, newHeight, null);
        g.dispose();
        return scaled;
    }

    public static BufferedImage rotate(BufferedImage image, int degrees) {
        int normalized = ((degrees % 360) + 360) % 360;
        if (normalized == 0) {
            return image;
        }
        int width = image.getWidth();
        int height = image.getHeight();
        boolean quarterTurn = normalized == 90 || normalized == 270;
        BufferedImage rotated = new BufferedImage(
                quarterTurn ? height : width,
                quarterTurn ? width : height,
                BufferedImage.TYPE_INT_RGB);
        AffineTransform transform = new AffineTransform();
        switch (normalized) {
            case 90 -> {
                transform.translate(height, 0);
                transform.rotate(Math.PI / 2);
            }
            case 180 -> {
                transform.translate(width, height);
                transform.rotate(Math.PI);
            }
            case 270 -> {
                transform.translate(0, width);
                transform.rotate(-Math.PI / 2);
            }
            default -> throw new IllegalArgumentException("Only multiples of 90 degrees are supported");
        }
        Graphics2D g = rotated.createGraphics();
        g.drawImage(image, transform, null);
        g.dispose();
        return rotated;
    }

    public static byte[] toPng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", out)) {
            throw new IOException("PNG writer is unavailable");
        }
        return out.toByteArray();
    }


    public static BufferedImage normalizeContrast(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] rgb = source.getRGB(0, 0, width, height, null, 0, width);
        int[] gray = new int[width * height];
        for (int i = 0; i < rgb.length; i++) {
            int pixel = rgb[i];
            int r = (pixel >> 16) & 0xff;
            int g = (pixel >> 8) & 0xff;
            int b = pixel & 0xff;
            gray[i] = (r * 77 + g * 150 + b * 29) >> 8;
        }

        int stride = width + 1;
        long[] integral = new long[stride * (height + 1)];
        for (int y = 0; y < height; y++) {
            long rowSum = 0;
            int rowOffset = y * width;
            int intRow = (y + 1) * stride;
            int prevRow = y * stride;
            for (int x = 0; x < width; x++) {
                rowSum += gray[rowOffset + x];
                integral[intRow + x + 1] = integral[prevRow + x + 1] + rowSum;
            }
        }

        int radius = Math.max(25, Math.min(width, height) / 35);
        byte[] output = new byte[width * height];
        for (int y = 0; y < height; y++) {
            int y0 = Math.max(0, y - radius);
            int y1 = Math.min(height - 1, y + radius);
            int rowTop = y0 * stride;
            int rowBottom = (y1 + 1) * stride;
            int rowOut = y * width;
            int spanY = y1 - y0 + 1;
            for (int x = 0; x < width; x++) {
                int x0 = Math.max(0, x - radius);
                int x1 = Math.min(width - 1, x + radius);
                long sum = integral[rowBottom + x1 + 1]
                        - integral[rowTop + x1 + 1]
                        - integral[rowBottom + x0]
                        + integral[rowTop + x0];
                double mean = (double) sum / ((x1 - x0 + 1) * spanY);
                int value = gray[rowOut + x];
                double normalized = mean > 1.0 ? (value / mean) * 235.0 : value;
                double stretched = 255.0 - (255.0 - normalized) * 1.45;
                int clamped = Math.max(0, Math.min(255, (int) Math.round(stretched)));
                output[rowOut + x] = (byte) clamped;
            }
        }

        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        result.getRaster().setDataElements(0, 0, width, height, output);
        return result;
    }

    public static byte[] toJpeg(BufferedImage image, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(quality);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }
}
