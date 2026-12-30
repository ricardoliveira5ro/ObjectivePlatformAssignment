package com.objectiveplatform.services.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.objectiveplatform.services.model.SpendRowsCounters;
import com.objectiveplatform.services.repository.ImportRepository;

@Service
public class ImportJob {
  
  private static final Logger log = LoggerFactory.getLogger(ImportJob.class);

  private final SpendImportService spendImportService;
  private final ImportRepository importRepository;

  public ImportJob(SpendImportService spendImportService, ImportRepository importRepository) {
    this.spendImportService = spendImportService;
    this.importRepository = importRepository;
  }

  @Async
  public void run(long importId, Path filePath) {
    try {
      Consumer<Integer> progressConsumer = p -> {
        importRepository.updateProgress(importId, p);
      };

      SpendRowsCounters counters = spendImportService.importSpendRecords(filePath, progressConsumer);
      importRepository.finishImport(importId, counters);
    
    } catch (Exception e) {
      log.error("Import {} failed", importId, e);
      importRepository.failedImport(importId, e.getMessage());
    
    } finally {
      try {
        Files.deleteIfExists(filePath);
      } catch (IOException e) {
        log.warn("Could not delete the temp file {}", filePath, e);
      }
    } 
  }
}
