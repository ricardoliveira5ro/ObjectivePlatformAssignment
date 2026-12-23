package com.objectiveplatform.services.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.objectiveplatform.services.model.SpendDetail;
import com.objectiveplatform.services.model.SpendFilter;
import com.objectiveplatform.services.model.SpendSummary;
import com.objectiveplatform.services.model.SpendSummary.SpendMonth;
import com.objectiveplatform.services.model.SpendSummary.SpendMonthChannel;
import com.objectiveplatform.services.model.SpendSummary.SpendTotals;
import com.objectiveplatform.services.repository.SpendRepository;
import com.objectiveplatform.services.util.SpendUtils;

@Service
public class SpendService {
  
  private final SpendRepository spendRepository;

  public SpendService(SpendRepository spendRepository) {
    this.spendRepository = spendRepository;
  }

  public List<SpendDetail> spendDetails(SpendFilter spendFilter, int page, int size) {
    return spendRepository.findSpendDetails(spendFilter, page, size);
  }

  public SpendSummary spendSummary(SpendFilter spendFilter) {
    List<SpendMonthChannel> spendByMonthAndChannels = spendRepository.findSpendByMonthAndChannels(spendFilter);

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
      .map(sm -> new SpendMonth(sm.month(), sm.spend(), sm.impressions(), SpendUtils.calculateCPM(sm.spend(), sm.impressions())))
      .toList();

    SpendTotals spendTotals = new SpendTotals(
      totalSpend,
      totalImpressions,
      SpendUtils.calculateCPM(totalSpend, totalImpressions)
    );

    return new SpendSummary(spendTotals, spendMonths, spendByMonthAndChannels);
  }
}
