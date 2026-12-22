package com.atheris.compliance.tenant.backend.modules.sources.service;

import com.atheris.compliance.tenant.backend.modules.acts.entity.Act;
import com.atheris.compliance.tenant.backend.modules.acts.repository.ActRepository;
import com.atheris.compliance.tenant.backend.modules.controls.entity.Control;
import com.atheris.compliance.tenant.backend.modules.controls.entity.ControlTheme;
import com.atheris.compliance.tenant.backend.modules.controls.repository.ControlRepository;
import com.atheris.compliance.tenant.backend.modules.controls.repository.ControlThemeRepository;
import com.atheris.compliance.tenant.backend.modules.sources.entity.ComplianceSource;
import com.atheris.compliance.tenant.backend.modules.sources.entity.SourceControl;
import com.atheris.compliance.tenant.backend.modules.sources.repository.ComplianceSourceRepository;
import com.atheris.compliance.tenant.backend.modules.sources.repository.SourceControlRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ComplianceSourceSeeder {

    private static final int SAMPLE_CONTROL_LINKS = 5;

    private final ComplianceSourceRepository sources;
    private final SourceControlRepository sourceControls;
    private final ActRepository acts;
    private final ControlRepository controls;
    private final ControlThemeRepository themes;

    @Transactional
    public int seedAll() {
        int created = seedRegulations();
        int linked = linkSampleControls();

        long total = sources.count();
        log.info("[ComplianceSource] seeded {} source(s) ({} control links)", total, linked);
        return created;
    }

    private int seedRegulations() {
        Set<Long> existing = new HashSet<>();
        Set<String> codes = new HashSet<>();
        for (ComplianceSource s : sources.findAll()) {
            if (s.getRegulationId() != null) existing.add(s.getRegulationId());
            if (s.getCode() != null) codes.add(s.getCode());
        }
        int created = 0;
        for (Act act : acts.findAll()) {
            if (act.getRegulationId() == null || existing.contains(act.getRegulationId())) continue;
            String code = act.getAbbreviation() == null || act.getAbbreviation().isBlank()
                ? "ACT-" + act.getRegulationId() : act.getAbbreviation();
            if (!codes.add(code)) code = "ACT-" + act.getRegulationId();
            codes.add(code);
            sources.save(ComplianceSource.builder()
                .kind(ComplianceSourceService.KIND_REGULATION)
                .code(code).name(act.getName()).issuer(act.getRegulatorName())
                .regulationId(act.getRegulationId()).isInternal(false).status("Active").build());
            created++;
        }
        return created;
    }

    private int linkSampleControls() {
        int linked = 0;
        for (var entry : SAMPLE_LINKS.entrySet()) {
            Optional<ComplianceSource> src = sources.findByCode(entry.getKey());
            Optional<ControlTheme> theme = themes.findByNameIgnoreCase(entry.getValue());
            if (src.isEmpty() || theme.isEmpty()) continue;
            if (!sourceControls.findBySourceId(src.get().getSourceId()).isEmpty()) continue;
            List<Control> pool = controls.findByControlThemeId(theme.get().getThemeId());
            List<SourceControl> rows = new ArrayList<>();
            for (Control c : pool) {
                if (rows.size() >= SAMPLE_CONTROL_LINKS) break;
                rows.add(SourceControl.builder().sourceId(src.get().getSourceId()).controlId(c.getControlId()).build());
            }
            if (!rows.isEmpty()) { sourceControls.saveAll(rows); linked += rows.size(); }
        }
        return linked;
    }

    private static final java.util.Map<String, String> SAMPLE_LINKS = java.util.Map.ofEntries(
        java.util.Map.entry("ISO27001", "Cybersecurity"),
        java.util.Map.entry("POL-ISP", "Cybersecurity"),
        java.util.Map.entry("POL-DPP", "Data Protection"),
        java.util.Map.entry("POL-AML", "AML/CFT"),
        java.util.Map.entry("POL-ACD", "Anti-Bribery & Corruption"),
        java.util.Map.entry("PRC-CDD", "Account Management"),
        java.util.Map.entry("PRC-SAN", "AML/CFT"),
        java.util.Map.entry("PRC-TXN", "AML/CFT")
    );
}
