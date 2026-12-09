package io.github.brckjr.ppmp.persistence.repository;

import com.speedment.jpastreamer.application.JPAStreamer;
import io.github.brckjr.ppmp.domain.model.BaseModel;
import io.github.brckjr.ppmp.domain.repository.BaseRepository;
import io.github.brckjr.ppmp.persistence.entity.BaseEntity;
import io.github.brckjr.ppmp.persistence.mapper.BaseMapper;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class BaseRepositoryImpl<D extends BaseModel, E extends BaseEntity>
    implements BaseRepository<D> {

  protected BaseMapper<D, E> mapper;
  protected Class<E> entityClass;

  @Inject
  protected JPAStreamer jpaStreamer;

  @Inject
  protected EntityManager entityManager;

  public BaseRepositoryImpl(BaseMapper<D, E> mapper, Class<E> entityClass) {
    this.mapper = mapper;
    this.entityClass = entityClass;
  }

  public BaseRepositoryImpl() {
    // required for proxying
  }

  @Override
  public Optional<D> findById(UUID id) {
    return jpaStreamer.stream(entityClass)
        .filter(entity -> entity.getId().equals(id))
        .findFirst()
        .map(mapper::toModel);
  }

  @Override
  public List<D> findAll() {
    return jpaStreamer.stream(entityClass)
        .map(mapper::toModel)
        .collect(Collectors.toList());
  }

  @Override
  @Transactional
  public D persist(D model) {
    E entity = mapper.toEntity(model);
    resolveReferences(entity);
    entityManager.persist(entity);
    entityManager.flush();
    return mapper.toModel(entity);
  }

  @Override
  @Transactional
  public D update(UUID id, D model) {
    E entity = entityManager.find(entityClass, id);
    if (entity == null) {
      throw new IllegalArgumentException("Entity not found with id: " + id);
    }
    mapper.updateEntityFromModel(model, entity);
    resolveReferences(entity);
    entityManager.merge(entity);
    entityManager.flush();
    return mapper.toModel(entity);
  }

  @Override
  @Transactional
  public void deleteById(UUID id) {
    E entity = entityManager.find(entityClass, id);
    if (entity == null) {
      throw new IllegalArgumentException("Entity not found with id: " + id);
    }
    entityManager.remove(entity);
  }

  /**
   * Runs a JPQL query over this repository's entity and maps the result. Use it instead of a JPAStreamer lambda
   * filter when the filter must run in the database (lambda filters are evaluated in memory on the whole table).
   * The entity is available as {@code e}: {@code where("e.userId = :userId", Map.of("userId", id))}.
   */
  protected List<D> where(String condition, Map<String, Object> parameters, String orderBy) {
    String jpql = "SELECT e FROM " + entityClass.getSimpleName() + " e WHERE " + condition
      + (orderBy == null ? "" : " ORDER BY " + orderBy);
    TypedQuery<E> query = entityManager.createQuery(jpql, entityClass);
    parameters.forEach(query::setParameter);
    return query.getResultList().stream().map(mapper::toModel).toList();
  }

  protected List<D> where(String condition, Map<String, Object> parameters) {
    return where(condition, parameters, null);
  }

  /** Like {@link #where} for queries matching at most one row (e.g. a unique key). */
  protected Optional<D> firstWhere(String condition, Map<String, Object> parameters, String orderBy) {
    String jpql = "SELECT e FROM " + entityClass.getSimpleName() + " e WHERE " + condition
      + (orderBy == null ? "" : " ORDER BY " + orderBy);
    TypedQuery<E> query = entityManager.createQuery(jpql, entityClass).setMaxResults(1);
    parameters.forEach(query::setParameter);
    return query.getResultStream().findFirst().map(mapper::toModel);
  }

  /** Hook to swap detached associations for managed references before persisting. */
  protected void resolveReferences(E entity) {
  }

  @Override
  public long count() {
    return jpaStreamer.stream(entityClass).count();
  }
}