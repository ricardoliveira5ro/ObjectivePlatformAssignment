package com.objectiveplatform.services.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.objectiveplatform.services.TestcontainersConfiguration;
import com.objectiveplatform.services.exception.ImportAlreadyRunningException;
import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.model.SpendRowsCounters;
import com.objectiveplatform.services.repository.SpendRepository;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SpendImportServiceTest {

  private static final String HEADER = "client,date,channel,campaign,spend,impressions\n";

  @Autowired
  private SpendImportService spendImportService;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private DataSource dataSource;

  @TempDir
  private Path tempDir;

  @BeforeEach
  void emptyTable() {
    jdbcTemplate.execute("TRUNCATE t_spend");
  }

  @Test
  void storesValidRowsWithTheirValues() throws IOException {
    SpendRowsCounters counters = importCsv("""
        Aster Foods,2024-03-15, TV ,Spring Launch,1234.50,98000
        Bolt Motors,2024-03-16,Print,"Big, Bold",0.00,0
        """);

    assertThat(counters).isEqualTo(new SpendRowsCounters(2, 2, 0));
    assertThat(storedRows()).containsExactly(
        new SpendRow("Aster Foods", LocalDate.of(2024, 3, 15), "TV", "Spring Launch", new BigDecimal("1234.50"), 98000),
        new SpendRow("Bolt Motors", LocalDate.of(2024, 3, 16), "Print", "Big, Bold", new BigDecimal("0.00"), 0));
  }

  @Test
  void doesNotStoreInvalidRows() throws IOException {
    SpendRowsCounters counters = importCsv("""
        Aster Foods,2024-03-15,TV,Spring Launch,1234.50,98000
        Aster Foods,2024-02-30,TV,Spring Launch,10.00,100
        Aster Foods,2024-03-15,TV,,10.00,100
        Aster Foods,2024-03-15,TV,Spring Launch,-10.00,100
        """);

    assertThat(counters).isEqualTo(new SpendRowsCounters(4, 1, 3));
    assertThat(rowCount()).isEqualTo(1);
  }

  @Test
  void lastRowWinsWithinFile() throws IOException {
    importCsv("""
        Aster Foods,2024-03-15,TV,Spring Launch,100.00,1000
        Aster Foods,2024-03-15,TV,Spring Launch,200.00,2000
        """);

    assertThat(storedRows()).containsExactly(
        new SpendRow("Aster Foods", LocalDate.of(2024, 3, 15), "TV", "Spring Launch", new BigDecimal("200.00"), 2000));
  }

  @Test
  void lastRowWinsAcrossImports() throws IOException {
    importCsv("""
        Aster Foods,2024-03-15,TV,Spring Launch,100.00,1000
        Aster Foods,2024-03-16,TV,Spring Launch,100.00,1000
        """);
    importCsv("""
        Aster Foods,2024-03-16,TV,Spring Launch,300.00,3000
        """);

    assertThat(storedRows()).containsExactly(
        new SpendRow("Aster Foods", LocalDate.of(2024, 3, 15), "TV", "Spring Launch", new BigDecimal("100.00"), 1000),
        new SpendRow("Aster Foods", LocalDate.of(2024, 3, 16), "TV", "Spring Launch", new BigDecimal("300.00"), 3000));
  }

  @Test
  void importingSameFileTwiceGivesSameTable() throws IOException {
    Path file = writeCsv("""
        Aster Foods,2024-03-15,TV,Spring Launch,100.00,1000
        Bolt Motors,2024-03-16,Print,Big Bold,50.00,0
        """);

    spendImportService.importSpendRecords(file, p -> {});
    List<SpendRow> afterFirstImport = storedRows();
    spendImportService.importSpendRecords(file, p -> {});

    assertThat(storedRows()).isEqualTo(afterFirstImport);
  }

  @ParameterizedTest
  @ValueSource(ints = {999, 1000, 1001, 2500})
  void storesEveryRowWhateverTheBatchBoundary(int rows) throws IOException {
    SpendRowsCounters counters = importCsv(distinctRows(rows));

    assertThat(counters.validRows()).isEqualTo(rows);
    assertThat(rowCount()).isEqualTo(rows);
  }

  @Test
  void reportsProgressOnlyWhenItChangesUpToOneHundred() throws IOException {
    Path file = writeCsv(distinctRows(4500));
    List<Integer> percents = new ArrayList<>();

    spendImportService.importSpendRecords(file, percents::add);

    assertThat(percents).isNotEmpty().isSorted().doesNotHaveDuplicates();
    assertThat(percents.getLast()).isEqualTo(100);
  }

  @Test
  void rollsBackTheWholeImportWhenTheFileBreaksHalfway() throws IOException {
    Path file = writeCsv(distinctRows(1500) + "Aster Foods,\"broken\"quote,TV,Spring Launch,1.00,1\n");

    assertThatThrownBy(() -> spendImportService.importSpendRecords(file, p -> {})).isInstanceOf(UncheckedIOException.class);
    assertThat(rowCount()).isZero();
  }

  @Test
  void keepsThePreviousDataWhenAnImportFails() throws IOException {
    importCsv("""
        Aster Foods,2020-01-01,TV,Spring Launch,100.00,1000
        Aster Foods,2020-01-02,TV,Spring Launch,200.00,2000
        """);
    List<SpendRow> beforeFailedImport = storedRows();

    Path file = writeCsv(distinctRows(1500) + "Aster Foods,\"broken\"quote,TV,Spring Launch,1.00,1\n");

    assertThatThrownBy(() -> spendImportService.importSpendRecords(file, p -> {})).isInstanceOf(UncheckedIOException.class);
    assertThat(storedRows()).isEqualTo(beforeFailedImport);
  }

  @Test
  void refusesAnImportWhileAnotherOneIsRunning() throws IOException, SQLException {
    Path file = writeCsv("Aster Foods,2020-01-01,TV,Spring Launch,100.00,1000\n");

    try (Connection otherImport = dataSource.getConnection()) {
      otherImport.setAutoCommit(false);
      try (PreparedStatement lock = otherImport.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
        lock.setLong(1, SpendRepository.IMPORT_LOCK_ID);
        lock.execute();
      }

      assertThatThrownBy(() -> spendImportService.importSpendRecords(file, p -> {})).isInstanceOf(ImportAlreadyRunningException.class);
      assertThat(rowCount()).isZero();

      otherImport.rollback();
    }

    spendImportService.importSpendRecords(file, p -> {});
    assertThat(rowCount()).isEqualTo(1);
  }

  @Test
  void matchesAssignmentNumbersForSampleAndCorrectionFiles() throws IOException {
    Path sample = Path.of("../data/spend-sample.csv");
    Path correction = Path.of("../data/spend-correction.csv");
    assumeTrue(Files.exists(sample) && Files.exists(correction), "data files not found, skipping");

    spendImportService.importSpendRecords(sample, p -> {});

    assertThat(rowCount()).isEqualTo(99_565);
    assertThat(totalSpend()).isEqualByComparingTo("248778118.90");

    spendImportService.importSpendRecords(correction, p -> {});

    assertThat(rowCount()).isEqualTo(148_559);
    assertThat(totalSpend()).isEqualByComparingTo("371010556.49");
  }

  @Test
  void matchesExpectedNumbersForFullFile() throws IOException {
    Path full = Path.of("../data/spend-full.csv");
    assumeTrue(Files.exists(full) && Boolean.getBoolean("fullImport"),
        "full file test: run with -DfullImport=true");

    SpendRowsCounters counters = spendImportService.importSpendRecords(full, p -> {});

    assertThat(counters).isEqualTo(new SpendRowsCounters(5_000_000, 4_995_087, 4_913));
    assertThat(rowCount()).isEqualTo(4_980_259);
    assertThat(totalSpend()).isEqualByComparingTo("12453832171.37");
  }

  private SpendRowsCounters importCsv(String rows) throws IOException {
    return spendImportService.importSpendRecords(writeCsv(rows), p -> {});
  }

  private Path writeCsv(String rows) throws IOException {
    Path file = Files.createTempFile(tempDir, "spend", ".csv");
    Files.writeString(file, HEADER + rows);
    return file;
  }

  private static String distinctRows(int count) {
    StringBuilder csv = new StringBuilder();
    LocalDate firstDay = LocalDate.of(2020, 1, 1);
    for (int i = 0; i < count; i++) {
      csv.append("Aster Foods,").append(firstDay.plusDays(i)).append(",TV,Spring Launch,1.00,1\n");
    }
    return csv.toString();
  }

  private long rowCount() {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM t_spend", Long.class);
  }

  private BigDecimal totalSpend() {
    return jdbcTemplate.queryForObject("SELECT sum(spend) FROM t_spend", BigDecimal.class);
  }

  private List<SpendRow> storedRows() {
    return jdbcTemplate.query(
        "SELECT client, spend_date, channel, campaign, spend, impressions FROM t_spend "
            + "ORDER BY client, spend_date, channel, campaign",
        (rs, rowNum) -> new SpendRow(
            rs.getString("client"),
            rs.getObject("spend_date", LocalDate.class),
            rs.getString("channel"),
            rs.getString("campaign"),
            rs.getBigDecimal("spend"),
            rs.getLong("impressions")));
  }
}
