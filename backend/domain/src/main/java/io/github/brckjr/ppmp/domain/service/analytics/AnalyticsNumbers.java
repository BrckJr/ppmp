package io.github.brckjr.ppmp.domain.service.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Conversion of statistical {@code double}s into rounded API values. */
public final class AnalyticsNumbers {

  private AnalyticsNumbers() {
  }

  /** Fraction → percent with 4 decimals; null for NaN / infinite. */
  public static BigDecimal percent(double fraction) {
    return decimal(fraction * 100);
  }

  /** Plain value with 4 decimals; null for NaN / infinite. */
  public static BigDecimal decimal(double value) {
    if (Double.isNaN(value) || Double.isInfinite(value)) {
      return null;
    }
    return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_EVEN);
  }
}
