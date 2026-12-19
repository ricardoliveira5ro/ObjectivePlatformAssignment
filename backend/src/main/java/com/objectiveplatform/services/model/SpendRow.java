package com.objectiveplatform.services.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SpendRow(
  String client, 
  LocalDate date,
  String channel, 
  String campaign,
  BigDecimal spend,
  long impressions
){}