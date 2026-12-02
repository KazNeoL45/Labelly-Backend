package com.labelly.parser;

import com.labelly.ocr.OcrLine;
import com.labelly.util.NameUtil;
import com.labelly.util.PhoneUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class LabelParser {

    public record Parsed(
            String carrier,
            String name,
            String phone,
            Integer nameHeight,
            Double nameConfidence,
            List<String> lines) {

        public Parsed(String carrier, String name, Integer nameHeight, Double nameConfidence, List<String> lines) {
            this(carrier, name, null, nameHeight, nameConfidence, lines);
        }
    }

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;
    private static final double REPEAT_SIMILARITY = 0.85;
    private static final int MAX_NAME_WORDS = 5;
    private static final int MAX_NOISE_LINES = 4;
    private static final int MAX_POSTAL_LOOKBACK = 6;

    private static final Pattern SENDER = Pattern.compile(
            "^\\W*(?:(?:remitente|remite|rem|from|sender|shipper|shiper|vendedor|origen|envia|envía|expide|despacha|return\\s+to|devolver\\s+a)\\b|de\\s*:)",
            FLAGS);
    private static final Pattern AMAZON_TRACKING = Pattern.compile("\\bTB[A-Z]\\d{8,15}\\b", FLAGS);
    private static final Pattern STREET = Pattern.compile(
            "(?<!\\p{L})(?:calle|cll|av|avda|avenida|ayenida|ayerida|ayernida|blvd|boulevard|cda|cerrada|privada|priv|prol|prolongacion|"
                    + "paseo|retorno|callejon|andador|carretera|camino|calz|calzada|circuito|eje|mza|mz|manzana|"
                    + "lote|lt|edif|edificio|depto|dpto|supermanzana|smz|col|colonia|fracc|fraccionamiento|esq|km|"
                    + "street|road|rd|ave|apt|suite)(?!\\p{L})",
            FLAGS);
    private static final Pattern POSTAL_ONLY = Pattern.compile("^\\W*\\d{5}\\W*$", FLAGS);
    private static final Pattern POSTAL_PREFIX = Pattern.compile("\\bc\\.?\\s*p\\.?\\s*[:.]?\\s*\\d{5}\\b", FLAGS);
    private static final Pattern POSTAL_FIVE = Pattern.compile("\\b\\d{5}\\b");
    private static final Pattern POSTAL_CONTEXT = Pattern.compile(
            "(?:mexic|m[eé]xic|edomex|cdmx|coyoac|metepec|ciudad|estado|toluca|guadalajara|monterrey|"
                    + "puebla|queretaro|tijuana|merida|cancun|jalisco|nuevo\\s+leon)",
            FLAGS);

    private static final Pattern LOCATION_LINE = Pattern.compile(
            "(?<!\\p{L})(?:state|slate|estado|ciudad|municipio|alcaldia|delegacion|colonia|barrio|pueblo|"
                    + "localidad|pais|country|edomex|cdmx|province|building|floor|factory|village)(?!\\p{L})",
            FLAGS);

    private static final Pattern NON_NAME_WORDS = Pattern.compile(
            "(?<!\\p{L})(?:state|slate|estado|ciudad|municipio|alcaldia|delegacion|colonia|barrio|pueblo|"
                    + "localidad|pais|country|edomex|cdmx|dropship|dr\\s*ship|ship|order|orden|entrega|intento|tracking|guia|"
                    + "envio|paquete|peso|weight|shipper|sender|remitente|vendedor|province|building|floor|"
                    + "factory|village|bolsas|plastico|usarse|referencia|referencias|horario|indicaciones|"
                    + "observaciones|instrucciones|domicilio|direccion|sucursal|express|standard|priority|"
                    + "prioritario|delivery|shipping|label|etiqueta|mexico|metepec|coyoacan|toluca|"
                    + "guadalajara|monterrey|puebla|tijuana|cancun|merida|queretaro|street|avenue|avenida|"
                    + "calle|road|boulevard|carretera|camino)(?!\\p{L})",
            FLAGS);

    private static final Pattern LEADING_PREPOSITION = Pattern.compile(
            "^(?:de|del|la|las|los|el|en|sin|con|por|para|al)\\b", FLAGS);

    private static final Pattern OCR_TO_COLON = Pattern.compile(
            "^(?:[\\W_]+|[A-Za-z]\\s+)*(?:t[o0dgqc]|[17]0|3\\d)\\s*:\\s*(.+)$", FLAGS);

    private static final Pattern HEADER_BOUNDARY = Pattern.compile(
            "(?:\\b(?:lbs?|kg|oz|refno|shipdate|intento|entrega)\\b|\\bmex\\d|\\d{1,2}/\\d{1,2}|\\d{1,2}:\\d{2})",
            FLAGS);

    private static final Pattern TRAILING_ARTIFACTS = Pattern.compile("\\s*(?:\\||\\[|\\{).*$");
    private static final Pattern PHONE_LABEL_TAIL = Pattern.compile(
            "\\s+(?:tel(?:efono|éfono|\\.)?|cel(?:\\.)?|phone|movil|móvil|ph)\\b.*$", FLAGS);
    private static final Pattern PHONE_TAIL = Pattern.compile("\\s*[°*•·]*\\+?\\d[\\d\\s*().\\-]{6,}\\d.*$");
    private static final Pattern COUNTRY_TAIL = Pattern.compile("(?:,|\\s)+(?:mexico|m[eé]xico|mx)\\s*$", FLAGS);
    private static final Pattern PHONE_CANDIDATE = Pattern.compile("(?:^|[\\s:(*+°•·])([°*•·]*\\+?\\d[\\d\\s*().\\-]{7,}\\d)");
    private static final Pattern LEADING_DIGITS = Pattern.compile("^\\W*(?:\\d+[\\s.:/\\-]*)+");
    private static final Pattern LEADING_COLON_LABEL = Pattern.compile("^(?:[A-Za-z]\\s+)?[A-Za-z0-9]{1,3}\\s*:\\s*");
    private static final Pattern LEADING_TO_OCR = Pattern.compile("(?i:to|t0|tq|vo|io)\\s+(?=\\p{Lu}\\p{Ll}+\\s+\\p{Lu}\\p{Ll}+)");
    private static final Pattern LEADING_SINGLE_CHAR = Pattern.compile("^\\p{L}\\.?\\s+(?=\\p{L}{2,}\\s+\\p{L}{2,})");

    private static final Map<String, List<String>> PROFILES = Map.ofEntries(
            Map.entry("mercadolibre", List.of("destinatario", "entregar a", "para", "recibe", "receptor")),
            Map.entry("amazon", List.of("ship to", "enviar a", "entregar a", "deliver to", "destinatario")),
            Map.entry("imile", List.of("to", "destinatario", "entregar a", "consignee", "receiver")),
            Map.entry("generic", List.of(
                    "destinatario", "consignatario", "entregar a", "enviar a", "para",
                    "recibe", "receptor", "cliente", "nombre",
                    "ship to", "deliver to", "recipient", "consignee", "receiver", "attn", "to")));
    private static final List<String> FALLBACK_KEYWORDS = List.of("contacto", "contact");

    private record Extraction(String name, String phone, OcrLine source) {
    }

    public Parsed parse(List<OcrLine> lines) {
        List<String> texts = lines.stream().map(OcrLine::text).toList();
        String carrier = detectCarrier(String.join("\n", texts));
        boolean[] senderLines = markSenderBlock(lines);

        Extraction extraction = null;
        for (List<String> keywords : List.of(
                PROFILES.getOrDefault(carrier, PROFILES.get("generic")),
                PROFILES.get("generic"),
                FALLBACK_KEYWORDS)) {
            extraction = findRecipient(lines, senderLines, recipientPattern(keywords));
            if (extraction != null) {
                break;
            }
        }
        if (extraction == null) {
            extraction = findOcrColonRecipient(lines, senderLines);
        }
        if (extraction == null) {
            extraction = findRepeatedName(lines, senderLines);
        }
        if (extraction == null) {
            extraction = findContactPhoneName(lines, senderLines);
        }
        if (extraction == null && orderScore(texts) >= 0) {
            extraction = findAddressBlockName(lines, senderLines);
        }
        if (extraction == null && orderScore(texts) >= 0) {
            extraction = findPostalBlockName(lines, senderLines);
        }

        if (extraction == null) {
            return new Parsed(carrier, null, null, null, null, texts);
        }
        OcrLine source = extraction.source() != null ? extraction.source() : locate(extraction.name(), lines);
        String phone = extraction.phone() != null ? extraction.phone() : findNearbyPhone(lines, senderLines, source);
        return new Parsed(
                carrier,
                extraction.name(),
                phone,
                source == null ? null : source.height(),
                source == null ? null : source.meanConf(),
                texts);
    }

    static String detectCarrier(String text) {
        String lowered = text.toLowerCase(Locale.ROOT);
        String compact = lowered.replaceAll("\\s+", "");
        if (lowered.contains("mercado")) {
            return "mercadolibre";
        }
        if (lowered.contains("amazon")
                || AMAZON_TRACKING.matcher(text).find()
                || lowered.contains("intento de entrega")) {
            return "amazon";
        }
        if (compact.contains("imile") || lowered.contains("dropship")) {
            return "imile";
        }
        if (compact.contains("j&t") || compact.contains("jtexpress")) {
            return "jtexpress";
        }
        if (lowered.contains("estafeta")) {
            return "estafeta";
        }
        if (lowered.contains("paquetexpress")) {
            return "paquetexpress";
        }
        if (lowered.contains("fedex")) {
            return "fedex";
        }
        if (lowered.contains("99minutos") || compact.contains("99minutos")) {
            return "99minutos";
        }
        return "generic";
    }

    static Pattern recipientPattern(List<String> keywords) {
        String options = keywords.stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote)
                .collect(Collectors.joining("|"));
        return Pattern.compile("^\\W*(" + options + ")\\b[\\s:.\\-]*(.*)$", FLAGS);
    }

    static boolean looksLikeName(String text) {
        if (text.length() < 3) {
            return false;
        }
        long letters = text.chars().filter(Character::isLetter).count();
        return (double) letters / text.length() > 0.7;
    }

    static boolean hasDigit(String text) {
        return text.chars().anyMatch(Character::isDigit);
    }

    static boolean isAddressLine(String text) {
        long letters = text.chars().filter(Character::isLetter).count();
        return letters >= 2 && hasDigit(text) && STREET.matcher(text).find();
    }

    static boolean isPostalLine(String text) {
        if (POSTAL_ONLY.matcher(text).matches()) {
            return true;
        }
        if (POSTAL_PREFIX.matcher(text).find()) {
            return true;
        }
        return POSTAL_FIVE.matcher(text).find() && POSTAL_CONTEXT.matcher(text).find();
    }

    static int orderScore(List<String> texts) {
        int street = -1;
        int postal = -1;
        for (int i = 0; i < texts.size(); i++) {
            if (street < 0 && isAddressLine(texts.get(i))) {
                street = i;
            }
            if (postal < 0 && isPostalLine(texts.get(i))) {
                postal = i;
            }
        }
        if (street < 0 || postal < 0 || street == postal) {
            return 0;
        }
        return street < postal ? 1 : -1;
    }

    private static boolean[] markSenderBlock(List<OcrLine> lines) {
        boolean[] sender = new boolean[lines.size()];
        for (int i = 0; i < lines.size(); i++) {
            if (!SENDER.matcher(lines.get(i).text()).find()) {
                continue;
            }
            sender[i] = true;
            boolean seenAddress = isAddressLine(lines.get(i).text());
            for (int next = i + 1; next < Math.min(lines.size(), i + 4); next++) {
                String text = lines.get(next).text().strip();
                if (OCR_TO_COLON.matcher(text).matches()
                        || recipientPattern(PROFILES.get("generic")).matcher(text).matches()
                        || SENDER.matcher(text).find()) {
                    break;
                }
                if (seenAddress && !isAddressLine(text) && !isPostalLine(text) && !isLocationLine(text)) {
                    break;
                }
                if (next > i + 1 && extractPhone(text).isPresent()) {
                    break;
                }
                sender[next] = true;
                if (isAddressLine(text)) {
                    seenAddress = true;
                }
                if (isPostalLine(text)) {
                    break;
                }
            }
        }
        return sender;
    }

    private static Extraction findRecipient(List<OcrLine> lines, boolean[] senderLines, Pattern pattern) {
        for (int i = 0; i < lines.size(); i++) {
            if (senderLines[i]) {
                continue;
            }
            OcrLine line = lines.get(i);
            Matcher matcher = pattern.matcher(line.text());
            if (!matcher.matches()) {
                continue;
            }
            String inline = matcher.group(2).strip();
            String phone = extractPhone(inline).orElse(null);
            String cleanedInline = cleanRecipientCandidate(inline, false);
            if (isValidNameCandidate(cleanedInline, false)) {
                return new Extraction(cleanedInline, phone, line);
            }
            int end = Math.min(i + 4, lines.size());
            for (int next = i + 1; next < end; next++) {
                OcrLine nextLine = lines.get(next);
                String raw = nextLine.text().strip();
                if (senderLines[next] || SENDER.matcher(raw).find()) {
                    break;
                }
                String nextPhone = extractPhone(raw).orElse(null);
                String cleaned = cleanRecipientCandidate(raw, true);
                if (isValidNameCandidate(cleaned, false)) {
                    return new Extraction(cleaned, nextPhone != null ? nextPhone : phone, nextLine);
                }
            }
        }
        return null;
    }

    private static Extraction findOcrColonRecipient(List<OcrLine> lines, boolean[] senderLines) {
        for (int i = 0; i < lines.size(); i++) {
            if (senderLines[i]) {
                continue;
            }
            OcrLine line = lines.get(i);
            Matcher matcher = OCR_TO_COLON.matcher(line.text());
            if (!matcher.matches()) {
                continue;
            }
            String tail = matcher.group(1).strip();
            String phone = extractPhone(tail).orElse(null);
            String cleaned = cleanRecipientCandidate(tail, false);
            if (isValidNameCandidate(cleaned, true)) {
                return new Extraction(cleaned, phone, line);
            }
        }
        return null;
    }

    private record NameCandidate(String cleaned, String key, int words, double confidence, OcrLine line) {
    }

    static String findRepeatedName(List<OcrLine> lines) {
        Extraction found = findRepeatedName(lines, new boolean[lines.size()]);
        return found == null ? null : found.name();
    }

    private static Extraction findRepeatedName(List<OcrLine> lines, boolean[] senderLines) {
        List<NameCandidate> candidates = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (senderLines[i]) {
                continue;
            }
            OcrLine line = lines.get(i);
            String text = line.text();
            if (hasDigit(text) || !looksLikeName(text)) {
                continue;
            }
            String cleaned = NameUtil.clean(text);
            if (isNonName(cleaned)) {
                continue;
            }
            String key = NameUtil.lettersOnly(cleaned);
            if (key.length() >= 6) {
                candidates.add(new NameCandidate(cleaned, key, wordCount(cleaned), line.meanConf(), line));
            }
        }
        NameCandidate match = repeatedPair(candidates.stream().filter(c -> c.words() <= MAX_NAME_WORDS).toList());
        if (match == null) {
            match = repeatedPair(candidates);
        }
        return match == null ? null : new Extraction(match.cleaned(), null, match.line());
    }

    private static NameCandidate repeatedPair(List<NameCandidate> candidates) {
        for (int i = 0; i < candidates.size(); i++) {
            for (int j = i + 1; j < candidates.size(); j++) {
                NameCandidate first = candidates.get(i);
                NameCandidate second = candidates.get(j);
                if (!similar(first.key(), second.key())) {
                    continue;
                }
                int firstSpaces = spaces(first.cleaned());
                int secondSpaces = spaces(second.cleaned());
                if (firstSpaces != secondSpaces) {
                    return secondSpaces > firstSpaces ? second : first;
                }
                return second.confidence() > first.confidence() ? second : first;
            }
        }
        return null;
    }

    static String findAddressBlockName(List<OcrLine> lines) {
        Extraction found = findAddressBlockName(lines, new boolean[lines.size()]);
        return found == null ? null : found.name();
    }

    private static Extraction findContactPhoneName(List<OcrLine> lines, boolean[] senderLines) {
        for (int i = 0; i < lines.size(); i++) {
            if (senderLines[i]) {
                continue;
            }
            OcrLine line = lines.get(i);
            String raw = line.text().strip();
            if (SENDER.matcher(raw).find() || isAddressLine(raw) || isPostalLine(raw) || isLocationLine(raw)) {
                continue;
            }
            Optional<String> phone = extractPhone(raw);
            if (phone.isEmpty()) {
                continue;
            }
            String cleaned = cleanRecipientCandidate(raw, true);
            if (isValidNameCandidate(cleaned, true)) {
                return new Extraction(cleaned, phone.get(), line);
            }
        }
        return null;
    }

    private static Extraction findAddressBlockName(List<OcrLine> lines, boolean[] senderLines) {
        for (int i = 1; i < lines.size(); i++) {
            if (senderLines[i]) {
                continue;
            }
            OcrLine street = lines.get(i);
            if (!isAddressLine(street.text())) {
                continue;
            }
            for (int back = i - 1; back >= Math.max(0, i - MAX_NOISE_LINES - 1); back--) {
                if (senderLines[back]) {
                    break;
                }
                OcrLine candidateLine = lines.get(back);
                if (isNoise(candidateLine) || isSameRowRight(candidateLine, street)) {
                    continue;
                }
                String raw = candidateLine.text().strip();
                if (isAddressLine(raw) || isPostalLine(raw) || SENDER.matcher(raw).find()) {
                    break;
                }
                Optional<String> phone = extractPhone(raw);
                if (hasDigit(raw) && phone.isEmpty() && !isLocationLine(raw)) {
                    break;
                }
                if (isLocationLine(raw)) {
                    if (hasDigit(raw)) {
                        break;
                    }
                    continue;
                }
                String cleaned = cleanRecipientCandidate(raw, true);
                if (isValidNameCandidate(cleaned, true)) {
                    double ratio = (double) candidateLine.height() / Math.max(street.height(), 1);
                    if (ratio >= 0.55 && ratio <= 1.8) {
                        return new Extraction(cleaned, phone.orElse(null), candidateLine);
                    }
                }
                break;
            }
        }
        return null;
    }

    private static Extraction findPostalBlockName(List<OcrLine> lines, boolean[] senderLines) {
        for (int i = 1; i < lines.size(); i++) {
            if (senderLines[i] || !isPostalLine(lines.get(i).text())) {
                continue;
            }
            int blockStart = Math.max(0, i - MAX_POSTAL_LOOKBACK);
            for (int back = i - 1; back >= blockStart; back--) {
                if (senderLines[back]) {
                    blockStart = back + 1;
                    break;
                }
                OcrLine cur = lines.get(back);
                String raw = cur.text().strip();
                long digits = raw.chars().filter(Character::isDigit).count();
                if (SENDER.matcher(raw).find()
                        || AMAZON_TRACKING.matcher(raw).find()
                        || HEADER_BOUNDARY.matcher(raw).find()
                        || (digits >= 3 && !isAddressLine(raw) && !isLocationLine(raw) && extractPhone(raw).isEmpty())) {
                    blockStart = back + 1;
                    break;
                }
            }
            // Need at least one address/location line between the name and the postal line
            if (i - blockStart < 2) {
                continue;
            }
            for (int pos = blockStart; pos < i - 1; pos++) {
                OcrLine candidateLine = lines.get(pos);
                if (isNoise(candidateLine) || isSameRowWithAddress(candidateLine, lines, pos, blockStart, i)) {
                    continue;
                }
                String raw = candidateLine.text().strip();
                if (isAddressLine(raw) || isPostalLine(raw) || isLocationLine(raw)) {
                    continue;
                }
                Optional<String> phone = extractPhone(raw);
                String cleaned = cleanRecipientCandidate(raw, true);
                if (isValidNameCandidate(cleaned, true)) {
                    double ratio = (double) candidateLine.height() / Math.max(lines.get(i).height(), 1);
                    if (ratio >= 0.5 && ratio <= 2.0) {
                        return new Extraction(cleaned, phone.orElse(null), candidateLine);
                    }
                }
            }
        }
        return null;
    }

    static String cleanRecipientCandidate(String raw, boolean stripOcrPrefix) {
        String text = raw.strip();
        if (text.startsWith("'")) {
            return "";
        }
        text = TRAILING_ARTIFACTS.matcher(text).replaceFirst("");
        text = PHONE_LABEL_TAIL.matcher(text).replaceFirst("");
        text = PHONE_TAIL.matcher(text).replaceFirst("");
        text = COUNTRY_TAIL.matcher(text).replaceFirst("");
        text = text.replaceAll("[,;:\\-]+$", "").strip();
        if (stripOcrPrefix) {
            text = LEADING_DIGITS.matcher(text).replaceFirst("");
            text = LEADING_COLON_LABEL.matcher(text).replaceFirst("");
            text = LEADING_SINGLE_CHAR.matcher(text).replaceFirst("");
            text = LEADING_TO_OCR.matcher(text).replaceFirst("");
        }
        text = text.strip();
        if (text.isEmpty()) {
            return "";
        }
        return NameUtil.clean(text);
    }

    private static boolean isValidNameCandidate(String cleaned, boolean requireMultipleWords) {
        if (cleaned.isEmpty() || hasDigit(cleaned) || !looksLikeName(cleaned) || isNonName(cleaned)) {
            return false;
        }
        int words = wordCount(cleaned);
        if (words > MAX_NAME_WORDS) {
            return false;
        }
        return !requireMultipleWords || words >= 2;
    }

    private static boolean isNonName(String cleaned) {
        String plain = NameUtil.stripAccents(cleaned).toLowerCase(Locale.ROOT);
        if (NameUtil.lettersOnly(cleaned).length() < 5) {
            return true;
        }
        if (LEADING_PREPOSITION.matcher(plain).find()) {
            return true;
        }
        return NON_NAME_WORDS.matcher(plain).find();
    }

    private static boolean isLocationLine(String text) {
        String plain = NameUtil.stripAccents(text).toLowerCase(Locale.ROOT);
        return LOCATION_LINE.matcher(plain).find();
    }

    private static Optional<String> extractPhone(String text) {
        Matcher matcher = PHONE_CANDIDATE.matcher(text);
        while (matcher.find()) {
            Optional<String> normalized = PhoneUtil.normalizeMx(matcher.group(1));
            if (normalized.isPresent()) {
                return normalized;
            }
        }
        return Optional.empty();
    }

    private static String findNearbyPhone(List<OcrLine> lines, boolean[] senderLines, OcrLine source) {
        if (source == null) {
            return null;
        }
        int idx = lines.indexOf(source);
        if (idx >= 0) {
            for (int i = idx; i < Math.min(lines.size(), idx + 4); i++) {
                if (senderLines[i]) {
                    break;
                }
                Optional<String> phone = extractPhone(lines.get(i).text());
                if (phone.isPresent()) {
                    return phone.get();
                }
            }
        }
        int tolerance = Math.max(40, source.height() * 2);
        for (int i = 0; i < lines.size(); i++) {
            if (senderLines[i]) {
                continue;
            }
            OcrLine line = lines.get(i);
            if (Math.abs(line.top() - source.top()) <= tolerance) {
                Optional<String> phone = extractPhone(line.text());
                if (phone.isPresent()) {
                    return phone.get();
                }
            }
        }
        return null;
    }

    private static boolean isSameRowRight(OcrLine candidate, OcrLine anchor) {
        if (candidate.left() <= anchor.left()) {
            return false;
        }
        int band = (int) Math.round(Math.max(anchor.height(), candidate.height()) * 0.6);
        return Math.abs(candidate.top() - anchor.top()) <= band;
    }

    private static boolean isSameRowWithAddress(OcrLine candidate, List<OcrLine> lines, int self, int from, int to) {
        for (int j = from; j < to; j++) {
            if (j == self) {
                continue;
            }
            OcrLine other = lines.get(j);
            if ((isAddressLine(other.text()) || isLocationLine(other.text())) && isSameRowRight(candidate, other)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNoise(OcrLine line) {
        long letters = line.text().chars().filter(Character::isLetter).count();
        return letters < 3 || line.meanConf() < 50;
    }

    private static OcrLine locate(String name, List<OcrLine> lines) {
        String target = NameUtil.lettersOnly(name);
        if (target.isEmpty()) {
            return null;
        }
        for (OcrLine line : lines) {
            if (NameUtil.lettersOnly(line.text()).contains(target)) {
                return line;
            }
        }
        return null;
    }

    private static int wordCount(String text) {
        return text.isEmpty() ? 0 : text.split(" ").length;
    }

    private static int spaces(String text) {
        return (int) text.chars().filter(c -> c == ' ').count();
    }

    static boolean similar(String a, String b) {
        String shorter = a.length() <= b.length() ? a : b;
        String longer = shorter == a ? b : a;
        if (shorter.length() >= 8 && longer.contains(shorter)) {
            return true;
        }
        int max = Math.max(a.length(), b.length());
        if (max == 0) {
            return false;
        }
        return 1.0 - (double) levenshtein(a, b) / max >= REPEAT_SIMILARITY;
    }

    static int levenshtein(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }
}
