package com.labelly.ocr;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.labelly.parser.LabelParser;

public class LabelScanner {

    public record Outcome(
            String carrier,
            String name,
            String phone,
            Integer nameHeight,
            Double nameConfidence,
            List<String> lines,
            int attempts) {
    }

    private record Candidate(int rotation, LabelParser.Parsed parsed, double mass) {

        boolean hasName() {
            return parsed.name() != null;
        }

        boolean multiWord() {
            return hasName() && parsed.name().indexOf(' ') >= 0;
        }

        boolean trusted() {
            return hasName() && parsed.nameConfidence() != null && parsed.nameConfidence() >= TRUSTED_CONFIDENCE;
        }

        boolean stronglyTrusted() {
            return hasName()
                    && parsed.nameConfidence() != null
                    && (multiWord()
                            ? parsed.nameConfidence() >= STRONG_CONFIDENCE
                            : parsed.nameConfidence() >= 85.0);
        }

        double confidence() {
            return parsed.nameConfidence() == null ? 0.0 : parsed.nameConfidence();
        }

        Outcome toOutcome(int attempts) {
            return new Outcome(
                    parsed.carrier(),
                    parsed.name(),
                    parsed.phone(),
                    parsed.nameHeight(),
                    parsed.nameConfidence(),
                    parsed.lines(),
                    attempts);
        }
    }

    private static final double TRUSTED_CONFIDENCE = 70.0;
    private static final double STRONG_CONFIDENCE = 75.0;
    private static final double PLAUSIBLE_MASS_RATIO = 0.55;
    private static final int[] PRIMARY_MODES = {3, 6};
    private static final int[] ENHANCED_MODES = {6, 4};
    private static final int[] ALL_ROTATIONS = {0, 90, 270, 180};

    private static final Comparator<Candidate> CANDIDATE_RANK = Comparator
            .comparing(Candidate::trusted)
            .thenComparing(Candidate::multiWord)
            .thenComparing(c -> c.parsed().phone() != null)
            .thenComparingDouble(Candidate::confidence)
            .thenComparingDouble(Candidate::mass);

    private final TesseractCli tesseract;
    private final LabelParser parser;
    private final int maxImageSide;
    private final double minWordConfidence;

    public LabelScanner(TesseractCli tesseract, LabelParser parser, int maxImageSide, double minWordConfidence) {
        this.tesseract = tesseract;
        this.parser = parser;
        this.maxImageSide = maxImageSide;
        this.minWordConfidence = minWordConfidence;
    }

    public Outcome scan(byte[] imageBytes) throws IOException, InterruptedException {
        int[] attempts = {0};
        BufferedImage base = ImageUtil.limitSide(ImageUtil.read(imageBytes), maxImageSide);

        attempts[0]++;
        int detected = tesseract.detectRotation(ImageUtil.toJpeg(base, 0.85f));
        int primary = Math.max(detected, 0);

        List<Candidate> all = new ArrayList<>();
        for (int mode : PRIMARY_MODES) {
            Candidate candidate = run(base, primary, mode, attempts);
            all.add(candidate);
            if (candidate.stronglyTrusted()) {
                return candidate.toOutcome(attempts[0]);
            }
        }

        BufferedImage enhanced = ImageUtil.normalizeContrast(base);
        for (int mode : ENHANCED_MODES) {
            Candidate candidate = run(enhanced, primary, mode, attempts);
            all.add(candidate);
            if (candidate.stronglyTrusted()) {
                return candidate.toOutcome(attempts[0]);
            }
        }

        boolean hasTrustedMultiWord = all.stream().anyMatch(c -> c.trusted() && c.multiWord());
        if (!hasTrustedMultiWord) {
            for (int rotation : ALL_ROTATIONS) {
                if (rotation == primary) {
                    continue;
                }
                Candidate candidate = run(base, rotation, PRIMARY_MODES[0], attempts);
                all.add(candidate);
                if (candidate.stronglyTrusted()) {
                    return candidate.toOutcome(attempts[0]);
                }
            }
        }

        hasTrustedMultiWord = all.stream().anyMatch(c -> c.trusted() && c.multiWord());
        if (!hasTrustedMultiWord) {
            int bestRotation = all.stream()
                    .max(Comparator.comparingDouble(Candidate::mass))
                    .map(Candidate::rotation)
                    .orElse(primary);
            if (bestRotation != primary) {
                for (int mode : ENHANCED_MODES) {
                    Candidate candidate = run(enhanced, bestRotation, mode, attempts);
                    all.add(candidate);
                    if (candidate.stronglyTrusted()) {
                        return candidate.toOutcome(attempts[0]);
                    }
                }
            }
        }

        double maxMass = all.stream().mapToDouble(Candidate::mass).max().orElse(0);
        Candidate winner = all.stream()
                .filter(Candidate::hasName)
                .filter(c -> c.trusted() || c.mass() >= PLAUSIBLE_MASS_RATIO * maxMass)
                .max(CANDIDATE_RANK)
                .orElse(null);
        if (winner != null) {
            return winner.toOutcome(attempts[0]);
        }

        Candidate richest = all.stream().max(Comparator.comparingDouble(Candidate::mass)).orElseThrow();
        return new Candidate(richest.rotation(), withoutName(richest.parsed()), richest.mass()).toOutcome(attempts[0]);
    }

    private static LabelParser.Parsed withoutName(LabelParser.Parsed parsed) {
        return new LabelParser.Parsed(parsed.carrier(), null, null, null, null, parsed.lines());
    }

    private Candidate run(BufferedImage image, int rotation, int pageMode, int[] attempts)
            throws IOException, InterruptedException {
        attempts[0]++;
        byte[] png = ImageUtil.toPng(ImageUtil.rotate(image, rotation));
        List<OcrLine> lines = OcrLines.fromWords(tesseract.recognize(png, pageMode), minWordConfidence);
        LabelParser.Parsed parsed = parser.parse(lines);
        double mass = lines.stream().mapToDouble(line -> line.meanConf() * line.text().length()).sum();
        return new Candidate(rotation, parsed, mass);
    }
}
