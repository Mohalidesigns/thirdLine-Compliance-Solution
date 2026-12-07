package com.atheris.compliance.tenant.backend.modules.screening.repository;

import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningDatasetState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ScreeningDatasetStateRepository extends JpaRepository<ScreeningDatasetState, Long> {
    Optional<ScreeningDatasetState> findByDatasetCode(String datasetCode);
    List<ScreeningDatasetState> findAllByOrderByDatasetCodeAsc();
}
