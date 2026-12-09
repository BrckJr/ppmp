package io.github.brckjr.ppmp.domain.model.instrument;

import io.github.brckjr.ppmp.common.enums.AssetClass;
import io.github.brckjr.ppmp.common.enums.Region;
import io.github.brckjr.ppmp.common.enums.Sector;

import java.util.Locale;
import java.util.Optional;

/** Maps the free-text classification fields of an {@link Instrument} onto the reporting enums. */
public final class InstrumentClassification {

  private InstrumentClassification() {
  }

  public static Optional<AssetClass> assetClass(Instrument instrument) {
    return instrument.getType().map(InstrumentClassification::normalizeAssetClass).flatMap(value -> parseEnum(AssetClass.class, value));
  }

  public static Optional<Sector> sector(Instrument instrument) {
    return instrument.getSector().flatMap(value -> parseEnum(Sector.class, value));
  }

  public static Optional<Region> region(Instrument instrument) {
    return instrument.getRegion().flatMap(value -> parseEnum(Region.class, value));
  }

  private static String normalizeAssetClass(String value) {
    String normalized = value.trim().toUpperCase(Locale.ROOT);
    return switch (normalized) {
      case "STOCK", "EQUITY" -> "STOCKS";
      case "ETF" -> "ETFS";
      case "BOND" -> "BONDS";
      default -> normalized;
    };
  }

  private static <E extends Enum<E>> Optional<E> parseEnum(Class<E> enumType, String value) {
    if (value == null || value.isBlank()) {
      return Optional.empty();
    }
    try {
      return Optional.of(Enum.valueOf(enumType, value.trim().replace(' ', '_').replace('-', '_').toUpperCase(Locale.ROOT)));
    } catch (IllegalArgumentException exception) {
      return Optional.empty();
    }
  }
}
