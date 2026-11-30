package com.atheris.compliance.tenant.backend.modules.runbooks.controller;

import com.atheris.compliance.tenant.backend.shared.util.AppRole;

/** @PreAuthorize expressions for the runbook permission matrix (spec §10). */
final class RunbookRoles {

    private RunbookRoles() {}

    static final String ALL = "isAuthenticated()";
    static final String AUTHORS = AppRole.WRITE_RUNBOOKS;
    static final String APPROVERS = "hasAnyRole('" + AppRole.CCO + "','" + AppRole.TENANT_ADMIN + "')";
    static final String EXECUTORS = AppRole.WRITE_RUNBOOKS;
    static final String PACK = "isAuthenticated()";
    static final String SIGNERS = AppRole.WRITE_RUNBOOKS;
}
