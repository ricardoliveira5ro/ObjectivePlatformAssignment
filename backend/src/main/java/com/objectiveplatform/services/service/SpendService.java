package com.objectiveplatform.services.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.apache.commons.io.input.BoundedInputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.objectiveplatform.services.model.SpendDetail;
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
  public SpendRowsCounters importSpendRecords(Path filePath, Consumer<Integer> progressConsumer) throws IOException {
    if (!spendRepository.tryLockImport())
      throw new ImportAlreadyRunningException();

    List<SpendRow> spendRecords = new ArrayList<>();
    long fileSize = Files.size(filePath);
    
    try (BoundedInputStream countingStream = BoundedInputStream.builder().setPath(filePath).get();
          BufferedReader reader = new BufferedReader(new InputStreamReader(countingStream, StandardCharsets.UTF_8))) {
      
      AtomicInteger lastPercent = new AtomicInteger(-1);

      Consumer<SpendRow> spendRowConsumer = (row -> {
        spendRecords.add(row);
        
        if (spendRecords.size() == BATCH_SIZE) {
          spendRepository.insertSpendRecords(spendRecords);
          spendRecords.clear();
          updateProgress(countingStream, fileSize, lastPercent, progressConsumer);
        }
      });

      SpendRowsCounters counters = spendRowReader.read(reader, spendRowConsumer);

      if (!spendRecords.isEmpty()) {
        spendRepository.insertSpendRecords(spendRecords);
        updateProgress(countingStream, fileSize, lastPercent, progressConsumer);
      }

      return counters;
    }
  }

  private void updateProgress(BoundedInputStream countingStream, long fileSize, AtomicInteger lastPercent, Consumer<Integer> progressConsumer) {
    int percent = (int) (countingStream.getCount() * 100 / fileSize);
    
    if (percent != lastPercent.get()) {
      lastPercent.set(percent);
      progressConsumer.accept(percent);
    }
  }

  public List<SpendDetail> spendDetails(String client, LocalDate fromDate, LocalDate toDate, List<String> channels, int page, int size) {
    return spendRepository.getSpendDetails(client, fromDate, toDate, channels, page, size);
  }
}
