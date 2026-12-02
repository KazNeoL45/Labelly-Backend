package com.labelly.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class PhoneUtilTest {

    @Test
    void normalizesCommonMexicanFormats() {
        assertThat(PhoneUtil.normalizeMx("55 1234 5678")).isEqualTo(Optional.of("5512345678"));
        assertThat(PhoneUtil.normalizeMx("+52 1 55 1234 5678")).isEqualTo(Optional.of("5512345678"));
        assertThat(PhoneUtil.normalizeMx("+52 55 1234 5678")).isEqualTo(Optional.of("5512345678"));
        assertThat(PhoneUtil.normalizeMx("044 55 1234 5678")).isEqualTo(Optional.of("5512345678"));
    }

    @Test
    void rejectsInvalidNumbers() {
        assertThat(PhoneUtil.normalizeMx("12345")).isEqualTo(Optional.empty());
        assertThat(PhoneUtil.normalizeMx("0123456789")).isEqualTo(Optional.empty());
        assertThat(PhoneUtil.normalizeMx(null)).isEqualTo(Optional.empty());
    }

    @Test
    void masksAllButTheLastFourDigits() {
        assertThat(PhoneUtil.mask("5512345678")).isEqualTo("******5678");
    }
}
