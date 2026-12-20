package com.objectiveplatform.services.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.objectiveplatform.services.model.SpendRow;

class SpendRowParserTest {

  private static final List<String> VALID_ROW = List.of("Aster Foods", "2024-03-15", "Paid Search", "Summer sale, 50% off #1", "955.68", "191136");
  private static final int CLIENT = 0, DATE = 1, CHANNEL = 2, CAMPAIGN = 3, SPEND = 4, IMPRESSIONS = 5;

  private final SpendRowParser parser = new SpendRowParser();

  private static List<String> validRowWith(int index, String value) {
    List<String> fields = new ArrayList<>(VALID_ROW);
    fields.set(index, value);
    return fields;
  }

  @Test
  void parsesValidRow() {
    SpendRow row = parser.parseRow(VALID_ROW).orElseThrow();

    assertThat(row.client()).isEqualTo("Aster Foods");
    assertThat(row.date()).isEqualTo(LocalDate.of(2024, 3, 15));
    assertThat(row.channel()).isEqualTo("Paid Search");
    assertThat(row.campaign()).isEqualTo("Summer sale, 50% off #1");
    assertThat(row.spend()).isEqualByComparingTo("955.68");
    assertThat(row.impressions()).isEqualTo(191136);
  }

  @Test
  void trimsClientChannelAndCampaign() {
    List<String> fields = List.of(" Aster Foods  ", "2024-03-15", " TV  ", " Loyalty #1  ", "955.68", "191136");

    SpendRow row = parser.parseRow(fields).orElseThrow();

    assertThat(row.client()).isEqualTo("Aster Foods");
    assertThat(row.channel()).isEqualTo("TV");
    assertThat(row.campaign()).isEqualTo("Loyalty #1");
  }

  @Test
  void acceptsZeroImpressions() {
    assertThat(parser.parseRow(validRowWith(IMPRESSIONS, "0"))).isPresent();
  }

  @Test
  void acceptsZeroSpend() {
    assertThat(parser.parseRow(validRowWith(SPEND, "0.00"))).isPresent();
  }

  @ParameterizedTest(name = "{0} fields")
  @MethodSource("wrongFieldCounts")
  void rejectsWrongNumberOfFields(int size, List<String> fields) {
    assertThat(parser.parseRow(fields)).isEmpty();
  }

  static Stream<Arguments> wrongFieldCounts() {
    List<String> withExtraField = new ArrayList<>(VALID_ROW);
    withExtraField.add("EUR");
    return Stream.of(
      Arguments.of(3, VALID_ROW.subList(0, 3)),
      Arguments.of(7, withExtraField)
    );
  }

  @ParameterizedTest(name = "field {0} = \"{1}\"")
  @MethodSource("missingValues")
  void rejectsMissingValue(int index, String value) {
    assertThat(parser.parseRow(validRowWith(index, value))).isEmpty();
  }

  static Stream<Arguments> missingValues() {
    return Stream.of(CLIENT, DATE, CHANNEL, CAMPAIGN, SPEND, IMPRESSIONS)
            .flatMap(index -> Stream.of(Arguments.of(index, ""), Arguments.of(index, "  ")));
  }

  @ParameterizedTest(name = "{2}")
  @MethodSource("invalidValues")
  void rejectsInvalidValue(int index, String value, String description) {
    Optional<SpendRow> result = parser.parseRow(validRowWith(index, value));

    assertThat(result).isEmpty();
  }

  static Stream<Arguments> invalidValues() {
    return Stream.of(
      Arguments.of(DATE, "2025-02-30", "date that doesn't exist"),
      Arguments.of(DATE, "15/03/2024", "date in another format"),
      Arguments.of(SPEND, "n/a", "spend not a number"),
      Arguments.of(SPEND, "-25.00", "negative spend"),
      Arguments.of(IMPRESSIONS, "-100", "negative impressions"),
      Arguments.of(IMPRESSIONS, "12.5", "impressions not a whole number"),
      Arguments.of(IMPRESSIONS, "abc", "impressions not a number")
    );
  }
}
