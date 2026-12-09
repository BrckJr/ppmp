package io.github.brckjr.ppmp.domain.testsupport;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Deterministic business-day price series for analytics tests. */
public final class PricePath {

  private PricePath() {
  }

  public static List<LocalDate> businessDays(LocalDate from, int count) {
    List<LocalDate> days = new ArrayList<>();
    for (LocalDate day = from; days.size() < count; day = day.plusDays(1)) {
      if (day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY) {
        days.add(day);
      }
    }
    return days;
  }

  /** Starts at 100 and moves by -2 %, -1 %, 0 %, +1 % or +2 % per day in a fixed pattern. */
  public static Map<LocalDate, String> closes(List<LocalDate> days) {
    Map<LocalDate, String> closes = new LinkedHashMap<>();
    BigDecimal price = BigDecimal.valueOf(100);
    for (int i = 0; i < days.size(); i++) {
      if (i > 0) {
        BigDecimal dailyReturn = BigDecimal.valueOf(((i * 7) % 5) - 2, 2);
        price = price.multiply(BigDecimal.ONE.add(dailyReturn)).setScale(6, RoundingMode.HALF_EVEN);
      }
      closes.put(days.get(i), price.toPlainString());
    }
    return closes;
  }
}
