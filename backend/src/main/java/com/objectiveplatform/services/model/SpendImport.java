package com.objectiveplatform.services.model;

import java.time.Instant;

public record SpendImport(
  long spendImportId,
  String fileName,
  SpendImportStatus status,
  int progress,
  Long rowsRead,
  Long rowsValid,
  Long rowsInvalid,
  String error,
  Instant startedAt,
  Instant finishedAt
) {}
