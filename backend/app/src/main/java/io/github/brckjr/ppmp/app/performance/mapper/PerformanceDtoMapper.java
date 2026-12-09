package io.github.brckjr.ppmp.app.performance.mapper;

import io.github.brckjr.ppmp.api.performance.dto.PerformanceDto;
import io.github.brckjr.ppmp.domain.model.performance.PerformanceMetrics;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "cdi",
    unmappedTargetPolicy = ReportingPolicy.ERROR,
    uses = {PerformancePointDtoMapper.class, DrawdownPointDtoMapper.class, RollingVolPointDtoMapper.class}
)
public interface PerformanceDtoMapper {

  @Mapping(target = "benchmarkName", expression = "java(source.benchmark().getDisplayName())")
  PerformanceDto toDto(PerformanceMetrics source);
}
