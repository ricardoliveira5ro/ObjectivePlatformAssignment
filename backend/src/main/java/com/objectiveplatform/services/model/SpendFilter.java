package com.objectiveplatform.services.model;

import java.time.LocalDate;
import java.util.List;

public record SpendFilter(
  List<String> clients,
  LocalDate from,
  LocalDate to,
  List<String> channels
) {}
