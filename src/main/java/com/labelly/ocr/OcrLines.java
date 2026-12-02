package com.labelly.ocr;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class OcrLines {

    private static final double GAP_FACTOR = 2.5;

    private OcrLines() {
    }

    public static List<OcrLine> fromWords(List<OcrWord> words, double minWordConf) {
        Map<String, List<OcrWord>> grouped = new LinkedHashMap<>();
        for (OcrWord word : words) {
            if (word.conf() < minWordConf) {
                continue;
            }
            String key = word.block() + ":" + word.paragraph() + ":" + word.line();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(word);
        }
        List<OcrLine> lines = new ArrayList<>();
        for (List<OcrWord> group : grouped.values()) {
            List<OcrWord> sorted = group.stream().sorted(Comparator.comparingInt(OcrWord::left)).toList();
            int typicalHeight = median(sorted.stream().mapToInt(OcrWord::height).toArray());
            List<OcrWord> segment = new ArrayList<>();
            int previousRight = Integer.MIN_VALUE;
            for (OcrWord word : sorted) {
                boolean bigGap = !segment.isEmpty() && word.left() - previousRight > GAP_FACTOR * typicalHeight;
                if (bigGap) {
                    addLine(lines, segment);
                    segment = new ArrayList<>();
                }
                segment.add(word);
                previousRight = Math.max(previousRight, word.left() + word.width());
            }
            addLine(lines, segment);
        }
        lines.sort(Comparator.comparingInt(OcrLine::top).thenComparingInt(OcrLine::left));
        return lines;
    }

    private static void addLine(List<OcrLine> lines, List<OcrWord> segment) {
        if (segment.isEmpty()) {
            return;
        }
        String text = segment.stream().map(OcrWord::text).collect(Collectors.joining(" "));
        if (text.chars().noneMatch(Character::isLetterOrDigit)) {
            return;
        }
        int left = segment.stream().mapToInt(OcrWord::left).min().orElse(0);
        int top = segment.stream().mapToInt(OcrWord::top).min().orElse(0);
        int height = median(segment.stream().mapToInt(OcrWord::height).toArray());
        double mean = segment.stream().mapToDouble(OcrWord::conf).average().orElse(0);
        lines.add(new OcrLine(text, left, top, height, mean));
    }

    private static int median(int[] values) {
        int[] sorted = Arrays.copyOf(values, values.length);
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }
}
