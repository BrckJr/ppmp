package io.github.brckjr.ppmp.domain.model.marketdata;

/** Outcome of an upsert-style import: rows newly created and existing rows (same key) replaced. */
public record ImportResult(int created, int updated) {

  public static final ImportResult EMPTY = new ImportResult(0, 0);

  public ImportResult plus(ImportResult other) {
    return new ImportResult(created + other.created, updated + other.updated);
  }

  public int total() {
    return created + updated;
  }
}
