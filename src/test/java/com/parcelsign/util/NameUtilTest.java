package com.labelly.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NameUtilTest {

    @Test
    void keyIgnoresCaseAccentsAndWordOrder() {
        assertThat(NameUtil.key("María José Núñez")).isEqualTo(NameUtil.key("nunez jose MARIA"));
    }

    @Test
    void cleanRemovesNoiseAndTitleCases() {
        assertThat(NameUtil.clean("SOCORRO   LAMAS FLORES.")).isEqualTo("Socorro Lamas Flores.");
        assertThat(NameUtil.clean("o'neil|  de la cruz")).isEqualTo("O'Neil De La Cruz");
    }

    @Test
    void lettersOnlyDropsEverythingElse() {
        assertThat(NameUtil.lettersOnly("Av.Ejemplo 123")).isEqualTo("avejemplo");
    }
}
