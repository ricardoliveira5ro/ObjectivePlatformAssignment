package com.objectiveplatform.services.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.model.SpendRowsCounters;
import com.objectiveplatform.services.repository.SpendRepository;

@Service
public class SpendService {
  
  private final SpendRepository spendRepository;
  private final SpendRowReader spendRowReader;

  private static final int BATCH_SIZE = 1000;

  public SpendService(SpendRepository spendRepository, SpendRowReader spendRowReader) {
    this.spendRepository = spendRepository;
    this.spendRowReader = spendRowReader;
  }
  
  @Transactional(rollbackFor = Exception.class)
  public SpendRowsCounters importSpendRecords(Path filePath) throws IOException {
    if (!spendRepository.tryLockImport())
      throw new ImportAlreadyRunningException();

    List<SpendRow> spendRecords = new ArrayList<>(); 
    
    Consumer<SpendRow> spendRowConsumer = (row -> {
      spendRecords.add(row);
      
      if (spendRecords.size() == BATCH_SIZE) {
        spendRepository.insertSpendRecords(spendRecords);
        spendRecords.clear();
      }
    });
    
    
    try (BufferedReader reader = Files.newBufferedReader(filePath)) {
      SpendRowsCounters counters = spendRowReader.read(reader, spendRowConsumer);

      if (!spendRecords.isEmpty()) 
        spendRepository.insertSpendRecords(spendRecords);

      return counters;
    }
  }
}
