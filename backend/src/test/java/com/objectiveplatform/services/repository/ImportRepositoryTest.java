package com.objectiveplatform.services.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.objectiveplatform.services.TestcontainersConfiguration;
import com.objectiveplatform.services.model.SpendImport;
import com.objectiveplatform.services.model.SpendImportStatus;
import com.objectiveplatform.services.model.SpendRowsCounters;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ImportRepositoryTest {

  @Autowired
  private ImportRepository importRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private PlatformTransactionManager transactionManager;

  @BeforeEach
  void emptyTable() {
    jdbcTemplate.execute("TRUNCATE t_spend_import");
  }

  @Test
  void newImportIsRunningWithNothingCountedYet() {
    long id = importRepository.createImport("spend-sample.csv");

    SpendImport spendImport = importRepository.findImportById(id).orElseThrow();

    assertThat(spendImport.spendImportId()).isEqualTo(id);
    assertThat(spendImport.fileName()).isEqualTo("spend-sample.csv");
    assertThat(spendImport.status()).isEqualTo(SpendImportStatus.RUNNING);
    assertThat(spendImport.progress()).isZero();
    assertThat(spendImport.rowsRead()).isNull();
    assertThat(spendImport.rowsValid()).isNull();
    assertThat(spendImport.rowsInvalid()).isNull();
    assertThat(spendImport.error()).isNull();
    assertThat(spendImport.startedAt()).isNotNull();
    assertThat(spendImport.finishedAt()).isNull();
  }

  @Test
  void keepsTheProgress() {
    long id = importRepository.createImport("spend-sample.csv");

    importRepository.updateProgress(id, 42);

    assertThat(importRepository.findImportById(id).orElseThrow().progress()).isEqualTo(42);
  }

  @Test
  void progressIsSavedEvenWhenTheSurroundingTransactionRollsBack() {
    long id = importRepository.createImport("spend-sample.csv");

    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      importRepository.updateProgress(id, 42);
      status.setRollbackOnly();
    });

    assertThat(importRepository.findImportById(id).orElseThrow().progress()).isEqualTo(42);
  }

  @Test
  void finishedImportHasItsCounters() {
    long id = importRepository.createImport("spend-sample.csv");

    importRepository.finishImport(id, new SpendRowsCounters(100_000, 99_876, 124));

    SpendImport spendImport = importRepository.findImportById(id).orElseThrow();
    assertThat(spendImport.status()).isEqualTo(SpendImportStatus.DONE);
    assertThat(spendImport.progress()).isEqualTo(100);
    assertThat(spendImport.rowsRead()).isEqualTo(100_000);
    assertThat(spendImport.rowsValid()).isEqualTo(99_876);
    assertThat(spendImport.rowsInvalid()).isEqualTo(124);
    assertThat(spendImport.finishedAt()).isAfterOrEqualTo(spendImport.startedAt());
  }

  @Test
  void failedImportHasItsError() {
    long id = importRepository.createImport("broken.csv");

    importRepository.failedImport(id, "Another import is already running");

    SpendImport spendImport = importRepository.findImportById(id).orElseThrow();
    assertThat(spendImport.status()).isEqualTo(SpendImportStatus.FAILED);
    assertThat(spendImport.error()).isEqualTo("Another import is already running");
    assertThat(spendImport.finishedAt()).isNotNull();
  }

  @Test
  void failingRunningImportsLeavesFinishedOnesAlone() {
    long running = importRepository.createImport("running.csv");
    long done = importRepository.createImport("done.csv");
    importRepository.finishImport(done, new SpendRowsCounters(3, 2, 1));

    int failed = importRepository.failRunningImports("Interrupted by a restart");

    assertThat(failed).isEqualTo(1);
    SpendImport interrupted = importRepository.findImportById(running).orElseThrow();
    assertThat(interrupted.status()).isEqualTo(SpendImportStatus.FAILED);
    assertThat(interrupted.error()).isEqualTo("Interrupted by a restart");
    assertThat(interrupted.finishedAt()).isNotNull();
    assertThat(importRepository.findImportById(done).orElseThrow().status()).isEqualTo(SpendImportStatus.DONE);
  }

  @Test
  void unknownIdIsEmpty() {
    assertThat(importRepository.findImportById(999_999)).isEmpty();
  }

  @Test
  void lastImportsComeNewestFirst() {
    importRepository.createImport("first.csv");
    importRepository.createImport("second.csv");
    importRepository.createImport("third.csv");

    List<SpendImport> lastTwo = importRepository.findLastNImports(2);

    assertThat(lastTwo).extracting(SpendImport::fileName).containsExactly("third.csv", "second.csv");
  }
}
