package com.objectiveplatform.services.model;

import java.math.BigDecimal;
import java.util.List;

public record SpendSummary(
  SpendTotals spendTotals,
  List<SpendMonth> spendMonths,
  List<SpendMonthChannel> spendMonthChannels
) {
  public record SpendTotals(BigDecimal spend, long impressions, BigDecimal cpm){}
  public record SpendMonth(String month, BigDecimal spend, long impressions, BigDecimal cpm){}
  public record SpendMonthChannel(String month, String channel, BigDecimal spend, long impressions, BigDecimal cpm){}
}