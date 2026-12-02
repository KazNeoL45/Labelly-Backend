package com.labelly.util;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NameUtil {

    private static final Pattern TOKEN = Pattern.compile("[a-z0-9]+");
    private static final Pattern DISALLOWED = Pattern.compile("[^\\p{L}\\p{N}_\\s.'\\-]");

    private NameUtil() {
    }

    public static String stripAccents(String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFKD);
        StringBuilder builder = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    public static String key(String name) {
        if (name == null) {
            return "";
        }
        String text = stripAccents(name).toLowerCase(Locale.ROOT);
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(text);
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        Collections.sort(tokens);
        return String.join(" ", tokens);
    }

    public static String lettersOnly(String text) {
        if (text == null) {
            return "";
        }
        return stripAccents(text).toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    public static String collapseSpaces(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ");
    }

    public static String clean(String text) {
        String replaced = DISALLOWED.matcher(text).replaceAll(" ");
        String collapsed = collapseSpaces(replaced);
        return titleCase(collapsed);
    }

    public static String titleCase(String text) {
        StringBuilder builder = new StringBuilder(text.length());
        boolean startOfWord = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetter(c)) {
                builder.append(startOfWord ? Character.toUpperCase(c) : Character.toLowerCase(c));
                startOfWord = false;
            } else {
                builder.append(c);
                startOfWord = !Character.isDigit(c);
            }
        }
        return builder.toString();
    }
}
