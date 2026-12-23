package com.objectiveplatform.services.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.apache.commons.io.input.BoundedInputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.objectiveplatform.services.model.SpendDetail;
import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.model.SpendRowsCounters;
import com.objectiveplatform.services.model.SpendSummary;
import com.objectiveplatform.services.model.SpendSummary.SpendMonth;
import com.objectiveplatform.services.model.SpendSummary.SpendMonthChannel;
import com.objectiveplatform.services.model.SpendSummary.SpendTotals;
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

  public SpendSummary spendSummary(String client, LocalDate fromDate, LocalDate toDate, List<String> channels) {
    List<SpendMonthChannel> spendByMonthAndChannels = spendRepository.getSpendByMonthAndChannels(client, fromDate, toDate, channels);

    BigDecimal totalSpend = BigDecimal.ZERO;
    long totalImpressions = 0;

    Map<String, SpendMonth> spendMonthMap = new LinkedHashMap<>();
    for (SpendMonthChannel monthChannel : spendByMonthAndChannels) {
      spendMonthMap.merge(
        monthChannel.month(),
        new SpendMonth(monthChannel.month(), monthChannel.spend(), monthChannel.impressions(), null),
        (SpendMonth existing, SpendMonth added) -> new SpendMonth(
          existing.month(),
          existing.spend().add(added.spend()),
          existing.impressions() + added.impressions(),
          null
        )
      );

      totalSpend = totalSpend.add(monthChannel.spend());
      totalImpressions += monthChannel.impressions();
    }

    // Calculate cpms
    List<SpendMonth> spendMonths = spendMonthMap.values().stream()
      .map(sm -> new SpendMonth(sm.month(), sm.spend(), sm.impressions(), calculateCPM(sm.spend(), sm.impressions())))
      .toList();

    SpendTotals spendTotals = new SpendTotals(
      totalSpend,
      totalImpressions,
      calculateCPM(totalSpend, totalImpressions)
    );

    return new SpendSummary(spendTotals, spendMonths, spendByMonthAndChannels);
  }

  // TODO: refactor
  private static BigDecimal calculateCPM(BigDecimal spend, long impressions) {
    if (impressions == 0)
      return null;

    return spend.multiply(BigDecimal.valueOf(1000))
      .divide(BigDecimal.valueOf(impressions), 2, RoundingMode.HALF_UP);
  }
}
