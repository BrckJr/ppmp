package io.github.brckjr.ppmp.app.performance.mapper;

import io.github.brckjr.ppmp.api.performance.dto.PerformancePointDto;
import io.github.brckjr.ppmp.domain.model.performance.PerformancePoint;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "cdi", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PerformancePointDtoMapper {
    PerformancePointDto toDto(PerformancePoint source);
}
