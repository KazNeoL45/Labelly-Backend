package com.labelly.util;

import java.util.Optional;

public final class PhoneUtil {

    private PhoneUtil() {
    }

    public static Optional<String> normalizeMx(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.startsWith("52") && (digits.length() == 12 || digits.length() == 13)) {
            digits = digits.substring(2);
            if (digits.length() == 11 && digits.startsWith("1")) {
                digits = digits.substring(1);
            }
        } else if (digits.length() == 13 && (digits.startsWith("044") || digits.startsWith("045"))) {
            digits = digits.substring(3);
        } else if (digits.length() == 12 && digits.startsWith("01")) {
            digits = digits.substring(2);
        }
        if (digits.length() != 10) {
            return Optional.empty();
        }
        char first = digits.charAt(0);
        if (first < '2' || first > '9') {
            return Optional.empty();
        }
        return Optional.of(digits);
    }

    public static String mask(String phone) {
        if (phone == null || phone.length() < 4) {
            return "";
        }
        return "******" + phone.substring(phone.length() - 4);
    }
}
