package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.domain.model.BaseModel;
import io.github.brckjr.ppmp.domain.repository.BaseRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Map-backed {@link BaseRepository} for domain service tests. */
public abstract class InMemoryRepository<D extends BaseModel> implements BaseRepository<D> {

  protected final Map<UUID, D> store = new LinkedHashMap<>();

  @Override
  public Optional<D> findById(UUID id) {
    return Optional.ofNullable(store.get(id));
  }

  @Override
  public List<D> findAll() {
    return new ArrayList<>(store.values());
  }

  @Override
  public D persist(D model) {
    store.put(model.getId(), model);
    return model;
  }

  /** Mirrors the real repository: the stored row keeps its id, the content is replaced. */
  @Override
  public D update(UUID id, D model) {
    if (!store.containsKey(id)) {
      throw new IllegalArgumentException("Entity not found with id: " + id);
    }
    store.remove(id);
    store.put(model.getId(), model);
    return model;
  }

  @Override
  public void deleteById(UUID id) {
    store.remove(id);
  }

  @Override
  public long count() {
    return store.size();
  }
}
