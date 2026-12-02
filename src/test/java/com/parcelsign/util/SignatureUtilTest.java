package com.labelly.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class SignatureUtilTest {

    private static String png(boolean withInk) throws IOException {
        BufferedImage image = new BufferedImage(400, 150, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 400, 150);
        if (withInk) {
            g.setColor(Color.BLACK);
            g.fillRect(20, 60, 300, 8);
        }
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return SignatureUtil.PNG_PREFIX + Base64.getEncoder().encodeToString(out.toByteArray());
    }

    @Test
    void acceptsASignatureWithInk() throws IOException {
        assertThat(SignatureUtil.decode(png(true)).length > 0).isTrue();
    }

    @Test
    void rejectsABlankCanvas() {
        assertThatThrownBy(() -> SignatureUtil.decode(png(false))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsWrongPrefixAndGarbage() {
        assertThatThrownBy(() -> SignatureUtil.decode("hello")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureUtil.decode(SignatureUtil.PNG_PREFIX + "AAAA"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
