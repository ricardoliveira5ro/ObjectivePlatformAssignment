package com.objectiveplatform.services.service;

import java.nio.file.Path;

import org.springframework.stereotype.Service;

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
}
