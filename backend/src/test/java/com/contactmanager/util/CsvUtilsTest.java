package com.contactmanager.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvUtilsTest {

    @Test
    void parsesQuotedFieldsAndEmbeddedLineBreaks() {
        List<List<String>> rows = CsvUtils.parse(
                "a,\"b,c\",\"line1\nline2\"\r\nx,\"d\"\"e\",z\r\n");

        assertThat(rows).containsExactly(
                List.of("a", "b,c", "line1\nline2"),
                List.of("x", "d\"e", "z"));
    }

    @Test
    void writesEscapedCsvThatRoundTrips() {
        List<List<String>> rows = List.of(
                List.of("firstName", "title"),
                List.of("Jane", "Manager, Senior"),
                List.of("=\"x\"", "line\nbreak"));

        String csv = CsvUtils.write(rows);

        assertThat(csv).contains("\"Manager, Senior\"");
        assertThat(CsvUtils.parse(csv)).isEqualTo(rows);
    }

    @Test
    void encodesAndDecodesEntriesWithSpecialCharacters() {
        List<String[]> entries = List.of(
                new String[]{"la;bel:x", "va\\lue;x"},
                new String[]{"work", "jane@example.com"});

        String encoded = CsvUtils.encodeEntries(entries);

        assertThat(CsvUtils.decodeEntries(encoded)).containsExactlyElementsOf(entries);
        assertThat(CsvUtils.decodeEntries("")).isEmpty();
    }

    @Test
    void decodeEntriesStopsAtMaximumEntryCount() {
        assertThat(CsvUtils.decodeEntries("work:a@b.com;".repeat(20), 20, "too many entries"))
                .hasSize(20);
        assertThatThrownBy(() -> CsvUtils.decodeEntries(
                "work:a@b.com;".repeat(21), 20, "too many entries"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("too many entries");
    }

    @Test
    void rejectsEntryWithoutLabelValueSeparator() {
        assertThatThrownBy(() -> CsvUtils.decodeEntries("not-an-entry"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("label:value");
    }

    @Test
    void sanitizesAndUnguardsFormulaCells() {
        assertThat(CsvUtils.sanitizeFormula("=1+1")).isEqualTo("'=1+1");
        assertThat(CsvUtils.sanitizeFormula("+123")).isEqualTo("'+123");
        assertThat(CsvUtils.sanitizeFormula("\n=1+1")).isEqualTo("'\n=1+1");
        assertThat(CsvUtils.sanitizeFormula("Jane")).isEqualTo("Jane");

        assertThat(CsvUtils.unguardFormula("'=1+1")).isEqualTo("=1+1");
        assertThat(CsvUtils.unguardFormula("'+123")).isEqualTo("+123");
        assertThat(CsvUtils.unguardFormula("'\n=1+1")).isEqualTo("\n=1+1");
        assertThat(CsvUtils.unguardFormula("'Jane")).isEqualTo("'Jane");
    }

    @Test
    void roundTripsLiteralLeadingApostrophesWithoutStrippingThem() {
        assertThat(CsvUtils.unguardFormula(CsvUtils.sanitizeFormula("'=Alice")))
                .isEqualTo("'=Alice");
        assertThat(CsvUtils.unguardFormula(CsvUtils.sanitizeFormula("'Jane")))
                .isEqualTo("'Jane");
        assertThat(CsvUtils.sanitizeFormula("'=Alice")).isEqualTo("''=Alice");
        assertThat(CsvUtils.unguardFormula("''=Alice")).isEqualTo("'=Alice");
        assertThat(CsvUtils.unguardFormula(CsvUtils.sanitizeFormula("=Alice")))
                .isEqualTo("=Alice");
    }

    @Test
    void rejectsUnterminatedQuotedField() {
        assertThatThrownBy(() -> CsvUtils.parse("a,\"broken"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unterminated");
    }

    @Test
    void preservesEmptyQuotedRecordAtEndOfInput() {
        assertThat(CsvUtils.parse("\"\"")).containsExactly(List.of(""));
        assertThat(CsvUtils.parse("\"\"\r\n")).containsExactly(List.of(""));
        assertThat(CsvUtils.parse("a,\"\"")).containsExactly(List.of("a", ""));
    }

    @Test
    void enforcesRecordLimitWhileParsing() {
        String csv = "h1\r\n" + "a\r\nb\r\nc\r\n";

        assertThatThrownBy(() -> CsvUtils.parse(csv, 2))
                .isInstanceOf(CsvUtils.RecordLimitExceededException.class);
        assertThat(CsvUtils.parse(csv, 4)).hasSize(4);
    }

    @Test
    void recordLimitCountsQuotedMultilineFieldsAsSingleRecords() {
        String csv = "a,\"line1\r\nline2\"\r\nb,c\r\n";

        assertThat(CsvUtils.parse(csv, 2)).containsExactly(
                List.of("a", "line1\r\nline2"),
                List.of("b", "c"));
        assertThatThrownBy(() -> CsvUtils.parse(csv, 1))
                .isInstanceOf(CsvUtils.RecordLimitExceededException.class);
    }

    @Test
    void rejectsQuoteInsideUnquotedField() {
        assertThatThrownBy(() -> CsvUtils.parse("Ja\"ne,Doe,,,\r\n"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unquoted field");
    }

    @Test
    void rejectsUnexpectedCharactersAfterClosingQuote() {
        assertThatThrownBy(() -> CsvUtils.parse("\"Jane\"x,Doe,,,\r\n"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("closing quote");

        assertThat(CsvUtils.parse("\"Jane\",Doe,,,\r\n"))
                .containsExactly(List.of("Jane", "Doe", "", "", ""));
        assertThat(CsvUtils.parse("\"Jane\""))
                .containsExactly(List.of("Jane"));
    }
}
