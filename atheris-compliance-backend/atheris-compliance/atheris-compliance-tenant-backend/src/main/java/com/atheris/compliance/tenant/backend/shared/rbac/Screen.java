package com.atheris.compliance.tenant.backend.shared.rbac;

public enum Screen {
    DASHBOARD("Dashboard", "/dashboard", "Overview"),
    REPORTS("Reports", "/reports", "Overview"),
    TASKS("Tasks", "/tasks", "Actionables"),
    REVIEW_INBOX("Compliance Intelligence", "/review", "Actionables"),
    ASSESSMENTS("Assessments", "/assessments", "Actionables"),
    FINDINGS("Findings", "/findings", "Actionables"),
    OBLIGATIONS("Obligations", "/obligations", "Compendium"),
    CONTROLS("Controls", "/controls", "Compendium"),
    RETURNS("Returns", "/returns", "Compendium"),
    ACTS("Acts", "/acts", "Compendium"),
    SOURCES("Regulations", "/sources", "Compendium"),
    INSTRUMENTS("Instruments", "/instruments", "Compendium"),
    REGULATORS("Regulators", "/regulators", "Compendium"),
    SANCTIONS("Regulatory Sanctions", "/sanctions", "Compendium"),
    SCREENING("Sanctions Screening", "/screening", "Compendium"),
    EVIDENCE("Evidence", "/evidence", "Compendium"),
    UNIVERSE("Compliance Universe", "/universe", "Compendium"),
    AUDIT_TRAIL("Audit Trail", "/audit", "Administration"),
    USERS("Users", "/settings", "Administration"),
    ORGANIZATION("Organization", "/settings", "Administration"),
    SETTINGS("Settings", "/settings", "Administration");

    private final String label;
    private final String route;
    private final String group;

    Screen(String label, String route, String group) {
        this.label = label;
        this.route = route;
        this.group = group;
    }

    public String label() {
        return label;
    }

    public String route() {
        return route;
    }

    public String group() {
        return group;
    }
}
