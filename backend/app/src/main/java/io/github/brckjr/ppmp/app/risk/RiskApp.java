package io.github.brckjr.ppmp.app.risk;

import io.github.brckjr.ppmp.api.risk.RiskApi;
import io.github.brckjr.ppmp.api.risk.dto.RiskMetricsDto;
import io.github.brckjr.ppmp.app.auth.CurrentUser;
import io.github.brckjr.ppmp.app.risk.mapper.RiskMetricsDtoMapper;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.domain.service.risk.RiskService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class RiskApp implements RiskApi {

    private final RiskService service;
    private final RiskMetricsDtoMapper mapper;
    private final CurrentUser currentUser;

    @Inject
    public RiskApp(RiskService service, RiskMetricsDtoMapper mapper, CurrentUser currentUser) {
        this.service = service;
        this.mapper = mapper;
        this.currentUser = currentUser;
    }

    @Override
    public RiskMetricsDto getRiskMetrics(ReferenceIndex benchmark) {
        return mapper.toDto(service.getRiskMetrics(currentUser.id(), benchmark));
    }
}
