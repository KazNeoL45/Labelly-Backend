package com.labelly.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.labelly.ocr.OcrLine;
import java.util.List;
import org.junit.jupiter.api.Test;

class LabelParserTest {

    private final LabelParser parser = new LabelParser();

    private static OcrLine line(String text, int height, double confidence) {
        return new OcrLine(text, 0, 0, height, confidence);
    }

    @Test
    void findsNameAboveStreetLineOnAmazonStyleLabel() {
        List<OcrLine> lines = List.of(
                line("MEX1 0.3 Lbs 14/11 XXC4", 30, 90),
                line("Maxim Lamas", 28, 93),
                line("5A CDA de Huayamilpas, MZA 161, LOTE 1", 30, 94),
                line("PUEBLO LA CANDELARIA", 33, 93),
                line("COYOACAN CIUDAD DE MEXICO CIUDAD DE", 34, 96),
                line("MEXICO 04380 Mexico", 33, 96),
                line("TBM769734996009", 61, 78));
        LabelParser.Parsed parsed = parser.parse(lines);
        assertThat(parsed.name()).isEqualTo("Maxim Lamas");
        assertThat(parsed.carrier()).isEqualTo("amazon");
        assertThat(parsed.nameHeight()).isEqualTo(28);
    }

    @Test
    void usesRecipientKeywordWhenPresent() {
        List<OcrLine> lines = List.of(
                line("To: SOCORRO LAMAS FLORES", 30, 90),
                line("Av 20 de noviembre", 30, 95),
                line("METEPEC Mexico", 34, 93),
                line("52147", 44, 88));
        assertThat(parser.parse(lines).name()).isEqualTo("Socorro Lamas Flores");
    }

    @Test
    void matchesRepeatedNameEvenWhenSpacesAreMissing() {
        List<OcrLine> lines = List.of(
                line("MAXIM LAMAS", 40, 90),
                line("Maximlamas", 34, 88),
                line("Av.Ejemplo123,Col.Centro", 30, 85),
                line("TOLUCA,EstadodeMexico", 30, 85),
                line("CP50000", 34, 90));
        assertThat(parser.parse(lines).name()).isEqualTo("Maxim Lamas");
    }

    @Test
    void doesNotInventANameFromUnrelatedText() {
        List<OcrLine> lines = List.of(
                line("MEX1 0.3Lbs 114/11 XXC4", 30, 70),
                line("4*intento de entrega", 22, 90),
                line("TBM769734996009", 61, 78));
        assertThat(parser.parse(lines).name()).isNull();
    }

    @Test
    void doesNotSkipOverNumericLinesToFindAName() {
        List<OcrLine> lines = List.of(
                line("en estar sin usarse sin", 30, 85),
                line("MEX1 0.3Lbs 114/11 XXC4", 30, 70),
                line("5A CDA de Huayamilpas, MZA 161, LOTE 1", 30, 90));
        assertThat(parser.parse(lines).name()).isNull();
    }

    @Test
    void skipsJunkLineBetweenNameAndStreet() {
        List<OcrLine> lines = List.of(
                line("Maxim Lamas", 28, 96),
                line("q", 7, 34),
                line("5A CDA de Huayamilpas, MZA 161, LOTE 1", 28, 94));
        assertThat(parser.parse(lines).name()).isEqualTo("Maxim Lamas");
    }

    @Test
    void similarityTreatsNearIdenticalKeysAsEqual() {
        assertThat(LabelParser.similar("maximlamas", "maximlamas")).isTrue();
        assertThat(LabelParser.similar("socorrolamasflores", "socorrolamasfloras")).isTrue();
        assertThat(LabelParser.similar("maximlamas", "juanperez")).isFalse();
    }

    @Test
    void parsesImileLabelWithInlinePhoneAndStateLine() {
        List<OcrLine> lines = List.of(
                line("iMile", 135, 85),
                line("Shipper: Zhou Huifen 15711682289", 43, 70),
                line("Guangdong Province Shenzhen Pinuowei, 3rd Floor, Building B, Zhenqi", 40, 78),
                line("Garment Factory. No. 57 Xinpotang Road, Xinpotang Village, Yonghu", 40, 82),
                line("TO: Maxim Lamas *+52 * 5518420722 Mexico", 42, 84),
                line("State Metepec", 47, 88),
                line("Avenida 20 de Noviembre, San Gaspar", 43, 83),
                line("Tlahuelilpan, 52147 Metepec, Edomex, Mexico", 45, 80),
                line("Dropship", 54, 88),
                line("Order", 40, 96));
        LabelParser.Parsed parsed = parser.parse(lines);
        assertThat(parsed.carrier()).isEqualTo("imile");
        assertThat(parsed.name()).isEqualTo("Maxim Lamas");
        assertThat(parsed.phone()).isEqualTo("5518420722");
    }

    @Test
    void parsesImileLabelEvenWhenToPrefixIsGarbledByOcr() {
        for (String prefix : List.of("VO ", "0. ", "Td: ", "3 179. ", "| M 10: ", "A TQ ", "G. ")) {
            List<OcrLine> lines = List.of(
                    line("iM ile", 135, 85),
                    line("Shipper: Zhou Huifen 15711682289", 43, 70),
                    line("Guangdong Province Shenzhen Pinuowei, 3rd Floor", 40, 78),
                    line("Garment Factory. No. 57 Xinpotang Road", 40, 82),
                    line(prefix + "Maxim Lamas *+52 * 5518420722 Mexico | ao a |", 42, 76),
                    line("State Moteper", 47, 65),
                    line("4% Avenida 20 de Noviembre, San Gaspar 2]", 43, 83),
                    line("Metepec, 52147 Edomex, Mexico", 45, 80));
            LabelParser.Parsed parsed = parser.parse(lines);
            assertThat(parsed.name()).as("prefix=%s", prefix).isEqualTo("Maxim Lamas");
            assertThat(parsed.phone()).as("prefix=%s", prefix).isEqualTo("5518420722");
        }
    }

    @Test
    void parsesFadedAmazonLabelUsingPostalAnchorFallback() {
        List<OcrLine> lines = List.of(
                line("MEX1 0.3 Lbs 14/11 XXC4", 36, 72),
                line("Maxim Lamas", 60, 96),
                line("cn\" id ritos pave .”ma", 53, 55),
                line("de LAMA", 55, 61),
                line("COYUALAN CIUDAD DE MEX}", 56, 78),
                line("4 MEXICO 04380 Mexico", 57, 92),
                line("1*intento de entrega", 44, 96),
                line("TBM76973499", 111, 80));
        LabelParser.Parsed parsed = parser.parse(lines);
        assertThat(parsed.carrier()).isEqualTo("amazon");
        assertThat(parsed.name()).isEqualTo("Maxim Lamas");
    }

    @Test
    void parsesMercadoLibreAndGenericLabelsWithPhoneAndCp() {
        List<OcrLine> lines = List.of(
                line("Mercado Envíos", 40, 90),
                line("Recibe: María José Núñez Tel: 55-1234-5678", 38, 89),
                line("Calle Reforma 120, Col. Juárez", 34, 88),
                line("C.P. 06600 Cuauhtémoc, CDMX", 34, 91));
        LabelParser.Parsed parsed = parser.parse(lines);
        assertThat(parsed.carrier()).isEqualTo("mercadolibre");
        assertThat(parsed.name()).isEqualTo("María José Núñez");
        assertThat(parsed.phone()).isEqualTo("5512345678");
    }

    @Test
    void doesNotPickLocationOrDropshipMetadataAsName() {
        List<OcrLine> lines = List.of(
                line("State Metepec", 47, 88),
                line("Avenida 20 de Noviembre, San Gaspar", 43, 83),
                line("Dropship Order", 40, 95),
                line("52147", 44, 88));
        assertThat(parser.parse(lines).name()).isNull();
    }

    @Test
    void ignoresSplitAddressFragmentToTheRightOfStreetLine() {
        List<OcrLine> lines = List.of(
                new OcrLine("Maxim Lamas", 668, 1044, 44, 87),
                new OcrLine("State Metepec", 676, 1127, 45, 88),
                new OcrLine("San Gaspar", 1400, 1193, 55, 96),
                new OcrLine("Avenida 20 de Noviembre,", 676, 1198, 42, 89),
                new OcrLine("52147 Metepec, Edomex, Mexico", 652, 1275, 45, 92));
        assertThat(parser.parse(lines).name()).isEqualTo("Maxim Lamas");
    }
}
