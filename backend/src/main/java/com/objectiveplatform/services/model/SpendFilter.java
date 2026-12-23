package com.objectiveplatform.services.model;

import java.time.LocalDate;
import java.util.List;

public record SpendFilter(
  String client,
  LocalDate from,
  LocalDate to,
  List<String> channels
) {

  public boolean isValid() {
    return client != null && !client.isBlank() 
      && (from == null || to == null || !from.isAfter(to));
  }
}
