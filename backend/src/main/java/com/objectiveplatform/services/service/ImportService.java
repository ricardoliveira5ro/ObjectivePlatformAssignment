package com.objectiveplatform.services.service;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import com.objectiveplatform.services.model.SpendImport;
import com.objectiveplatform.services.repository.ImportRepository;

@Service
public class ImportService {
  
  private final ImportRepository importRepository;
  private final ImportJob importJob;

  public ImportService(ImportRepository importRepository, ImportJob importJob) {
    this.importRepository = importRepository;
    this.importJob = importJob;
  }

  public long startImporting(String filename, Path filePath) {
    long importId = importRepository.createImport(filename);
    importJob.run(importId, filePath);

    return importId;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void failInterruptedImports() {
    importRepository.failRunningImports("Interrupted by a restart");
  }

  public Optional<SpendImport> getImportById(long importId) {
    return importRepository.findImportById(importId);
  }

  public List<SpendImport> getLastImports() {
    return importRepository.findLastNImports(10);
  }
}
