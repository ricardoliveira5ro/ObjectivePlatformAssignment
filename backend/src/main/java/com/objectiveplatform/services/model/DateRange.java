package com.objectiveplatform.services.model;

import java.time.LocalDate;

public record DateRange(
  LocalDate fromDate,
  LocalDate toDate
) {}
