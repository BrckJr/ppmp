package io.github.brckjr.ppmp.persistence.repository;

import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.repository.InstrumentRepository;
import io.github.brckjr.ppmp.persistence.entity.InstrumentEntity;
import io.github.brckjr.ppmp.persistence.mapper.InstrumentMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class InstrumentRepositoryImpl extends BaseRepositoryImpl<Instrument, InstrumentEntity> implements InstrumentRepository {

    @Inject
    public InstrumentRepositoryImpl(InstrumentMapper mapper) {
        super(mapper, InstrumentEntity.class);
    }

    @Override
    public Optional<Instrument> findByTicker(String ticker, UUID ownerUserId) {
        if (ticker == null) {
            return Optional.empty();
        }
        return jpaStreamer.stream(InstrumentEntity.class)
            .filter(entity -> Objects.equals(entity.getOwnerUserId(), ownerUserId))
            .filter(entity -> entity.getTicker() != null && entity.getTicker().equalsIgnoreCase(ticker))
            .findFirst()
            .map(mapper::toModel);
    }

    @Override
    public Optional<Instrument> findByIsin(String isin, UUID ownerUserId) {
        if (isin == null) {
            return Optional.empty();
        }
        return jpaStreamer.stream(InstrumentEntity.class)
            .filter(entity -> Objects.equals(entity.getOwnerUserId(), ownerUserId))
            .filter(entity -> entity.getIsin() != null && entity.getIsin().equalsIgnoreCase(isin))
            .findFirst()
            .map(mapper::toModel);
    }

    @Override
    public List<Instrument> findVisibleTo(UUID userId) {
        return jpaStreamer.stream(InstrumentEntity.class)
            .filter(entity -> entity.getOwnerUserId() == null || entity.getOwnerUserId().equals(userId))
            .map(mapper::toModel)
            .toList();
    }

    @Override
    public List<Instrument> findGlobal() {
        return jpaStreamer.stream(InstrumentEntity.class)
            .filter(entity -> entity.getOwnerUserId() == null)
            .map(mapper::toModel)
            .toList();
    }
}
