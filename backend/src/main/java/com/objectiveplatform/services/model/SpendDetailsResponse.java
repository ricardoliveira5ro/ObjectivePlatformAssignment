package com.objectiveplatform.services.model;

import java.util.List;

public record SpendDetailsResponse(
  List<SpendDetail> rows,
  int page,
  int size,
  long totalPages,
  long totalSize
) {}
