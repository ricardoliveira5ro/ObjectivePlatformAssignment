package com.objectiveplatform.services.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class SpendUtils {
  private SpendUtils() {}

  public static BigDecimal calculateCPM(BigDecimal spend, long impressions) {
    if (impressions == 0)
      return null;

    return spend.multiply(BigDecimal.valueOf(1000))
      .divide(BigDecimal.valueOf(impressions), 2, RoundingMode.HALF_UP);
  }
}
