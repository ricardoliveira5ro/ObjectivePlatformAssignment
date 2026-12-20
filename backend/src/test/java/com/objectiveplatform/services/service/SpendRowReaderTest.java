package com.objectiveplatform.services.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.model.SpendRowsCounters;

class SpendRowReaderTest {

  private static final String HEADER = "client,date,channel,campaign,spend,impressions\n";

  private final SpendRowReader reader = new SpendRowReader(new SpendRowParser());
  private final List<SpendRow> rows = new ArrayList<>();

  private SpendRowsCounters read(String csv) throws IOException {
    return reader.read(new StringReader(csv), rows::add);
  }

  @Test
  void headerOnlyGivesNoRows() throws IOException {
    SpendRowsCounters counters = read(HEADER);

    assertThat(counters).isEqualTo(new SpendRowsCounters(0, 0, 0));
    assertThat(rows).isEmpty();
  }

  @Test
  void keepsQuotedCommaInOneField() throws IOException {
    read(HEADER + """
      Aster Foods,2024-03-15,Paid Search,"Summer sale, 50% off #1",955.68,191136
      """);

    assertThat(rows).singleElement()
      .extracting(SpendRow::campaign).isEqualTo("Summer sale, 50% off #1");
  }

  @Test
  void unescapesDoubledQuotes() throws IOException {
    read(HEADER + """
      Cobalt Bank,2023-01-20,Paid Search,"Brand ""Always on"" #1",1880.68,188068
      """);

    assertThat(rows).singleElement()
      .extracting(SpendRow::campaign).isEqualTo("Brand \"Always on\" #1");
  }

  @Test
  void trimsSpacesInsideQuotes() throws IOException {
    read(HEADER + """
      Aster Foods,2024-03-01,Out of Home," Brand ""Always on"" #3  ",4823.44,385875
      """);

    assertThat(rows).singleElement()
      .extracting(SpendRow::campaign).isEqualTo("Brand \"Always on\" #3");
  }

  @Test
  void keepsAccentedCharacters() throws IOException {
    read(HEADER + """
      Müller Optik,2023-01-16,Paid Search,Été en ville #1,2816.69,563338
      """);

    assertThat(rows).singleElement().satisfies(row -> {
      assertThat(row.client()).isEqualTo("Müller Optik");
      assertThat(row.campaign()).isEqualTo("Été en ville #1");
    });
  }

  @Test
  void countsInvalidRowsAndPassesOnlyValidOnesInFileOrder() throws IOException {
    SpendRowsCounters counters = read(HEADER + """
      Aster Foods,2023-01-01,TV,Spring launch #1,3928.63,392863
      Aster Foods,2023-01-15,Display,Loyalty #1,n/a,100
      Bluebird Telecom,2023-01-02,Radio,Christmas #1,100.00,1000
      Cobalt Bank,2024-01-15,Print
      Aster Foods,2023-10-31,Cinema,Back to school #1,10.00,100,EUR
      Cobalt Bank,2023-01-03,Print,Back to school #1,2970.18,0
      """);

    assertThat(counters).isEqualTo(new SpendRowsCounters(6, 3, 3));
    assertThat(rows).extracting(SpendRow::client)
      .containsExactly("Aster Foods", "Bluebird Telecom", "Cobalt Bank");
  }

  @Test
  void matchesAssignmentNumbersForSampleFile() throws IOException {
    Path sample = Path.of("../data/spend-sample.csv");
    assumeTrue(Files.exists(sample), "data/spend-sample.csv not found, skipping");

    try (Reader file = Files.newBufferedReader(sample)) {
      SpendRowsCounters counters = reader.read(file, row -> {});

      assertThat(counters).isEqualTo(new SpendRowsCounters(100_000, 99_876, 124));
    }
  }
}
