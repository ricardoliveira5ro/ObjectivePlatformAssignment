package com.objectiveplatform.services.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SpendDetail(
  LocalDate spendDate,
  String channel,
  String campaign,
  BigDecimal spend,
  long impressions,
  BigDecimal cpm
) {}
