package com.objectiveplatform.services.model;

public record SpendRowsCounters(
  long rowsRead,
  long validRows,
  long invalidRows
) {}
