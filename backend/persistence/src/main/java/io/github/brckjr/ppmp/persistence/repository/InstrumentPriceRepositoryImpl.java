package io.github.brckjr.ppmp.persistence.repository;

import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.repository.InstrumentPriceRepository;
import io.github.brckjr.ppmp.persistence.entity.InstrumentEntity;
import io.github.brckjr.ppmp.persistence.entity.InstrumentPriceEntity;
import io.github.brckjr.ppmp.persistence.mapper.InstrumentPriceMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class InstrumentPriceRepositoryImpl extends BaseRepositoryImpl<InstrumentPrice, InstrumentPriceEntity> implements InstrumentPriceRepository {

    @Inject
    public InstrumentPriceRepositoryImpl(InstrumentPriceMapper mapper) {
        super(mapper, InstrumentPriceEntity.class);
    }

    @Override
    public List<InstrumentPrice> findByInstrumentId(UUID instrumentId, LocalDate from, LocalDate to) {
        // Open bounds are replaced by extreme dates so the query stays a single, index-friendly range scan
        return where(
            "e.instrument.id = :instrumentId AND e.priceDate BETWEEN :from AND :to",
            Map.of("instrumentId", instrumentId, "from", from == null ? LocalDate.of(1900, 1, 1) : from,
                "to", to == null ? LocalDate.of(9999, 12, 31) : to),
            "e.priceDate");
    }

    @Override
    public Optional<InstrumentPrice> findLatestByInstrumentId(UUID instrumentId) {
        return firstWhere("e.instrument.id = :instrumentId", Map.of("instrumentId", instrumentId), "e.priceDate DESC");
    }

    @Override
    public Optional<InstrumentPrice> findByInstrumentIdAndDate(UUID instrumentId, LocalDate priceDate) {
        return firstWhere("e.instrument.id = :instrumentId AND e.priceDate = :priceDate",
            Map.of("instrumentId", instrumentId, "priceDate", priceDate), null);
    }

    @Override
    protected void resolveReferences(InstrumentPriceEntity entity) {
        InstrumentEntity instrument = entity.getInstrument();
        entity.setInstrument(entityManager.getReference(InstrumentEntity.class, instrument.getId()));
    }
}
