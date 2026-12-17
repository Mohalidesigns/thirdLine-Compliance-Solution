package com.atheris.compliance.tenant.backend.shared.dto;

import lombok.Data;
import java.util.List;

@Data
public class BulkActivationRequest {
    private boolean active;
    private List<Long> ids;
    private List<Integer> activateControlIds;
}
