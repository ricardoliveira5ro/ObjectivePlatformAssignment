package com.objectiveplatform.services.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.objectiveplatform.services.TestcontainersConfiguration;
import com.objectiveplatform.services.model.SpendImport;
import com.objectiveplatform.services.model.SpendImportStatus;
import com.objectiveplatform.services.repository.ImportRepository;
import com.objectiveplatform.services.repository.SpendRepository;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ImportJobTest {

  private static final String HEADER = "client,date,channel,campaign,spend,impressions\n";

  @Autowired
  private ImportJob importJob;

  @Autowired
  private ImportRepository importRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private DataSource dataSource;

  @TempDir
  private Path tempDir;

  @BeforeEach
  void emptyTables() {
    jdbcTemplate.execute("TRUNCATE t_spend, t_spend_import");
  }

  @Test
  void finishedImportIsDoneWithItsCounters() throws IOException {
    Path file = writeCsv("""
        Aster Foods,2020-01-01,TV,Spring Launch,100.00,1000
        Aster Foods,2020-01-02,TV,Spring Launch,n/a,1000
        Aster Foods,2020-01-03,TV,Spring Launch,300.00,3000
        """);
    long id = importRepository.createImport("spend.csv");

    importJob.run(id, file);

    SpendImport spendImport = waitUntilFinished(id);
    assertThat(spendImport.status()).isEqualTo(SpendImportStatus.DONE);
    assertThat(spendImport.progress()).isEqualTo(100);
    assertThat(spendImport.rowsRead()).isEqualTo(3);
    assertThat(spendImport.rowsValid()).isEqualTo(2);
    assertThat(spendImport.rowsInvalid()).isEqualTo(1);
    assertThat(spendImport.error()).isNull();
    assertThat(spendImport.finishedAt()).isNotNull();
    assertThat(file).doesNotExist();
  }

  @Test
  void brokenFileEndsFailedWithItsError() throws IOException {
    Path file = writeCsv("Aster Foods,\"broken\"quote,TV,Spring Launch,1.00,1\n");
    long id = importRepository.createImport("broken.csv");

    importJob.run(id, file);

    SpendImport spendImport = waitUntilFinished(id);
    assertThat(spendImport.status()).isEqualTo(SpendImportStatus.FAILED);
    assertThat(spendImport.error()).isNotBlank();
    assertThat(spendImport.finishedAt()).isNotNull();
    assertThat(file).doesNotExist();
  }

  @Test
  void importFailsWhileAnotherOneIsRunning() throws IOException, SQLException {
    Path file = writeCsv("Aster Foods,2020-01-01,TV,Spring Launch,100.00,1000\n");
    long id = importRepository.createImport("spend.csv");

    try (Connection otherImport = dataSource.getConnection()) {
      otherImport.setAutoCommit(false);
      try (PreparedStatement lock = otherImport.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
        lock.setLong(1, SpendRepository.IMPORT_LOCK_ID);
        lock.execute();
      }

      importJob.run(id, file);

      SpendImport spendImport = waitUntilFinished(id);
      assertThat(spendImport.status()).isEqualTo(SpendImportStatus.FAILED);
      assertThat(spendImport.error()).isEqualTo("Another import is already running");
      assertThat(file).doesNotExist();

      otherImport.rollback();
    }
  }

  private SpendImport waitUntilFinished(long id) {
    await().atMost(Duration.ofSeconds(30))
        .until(() -> importRepository.findImportById(id).orElseThrow().status() != SpendImportStatus.RUNNING);

    return importRepository.findImportById(id).orElseThrow();
  }

  private Path writeCsv(String rows) throws IOException {
    Path file = Files.createTempFile(tempDir, "spend", ".csv");
    Files.writeString(file, HEADER + rows);
    return file;
  }
}
