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
        Set<String> codes = new HashSet<>();
        for (ComplianceSource s : sources.findAll()) if (s.getCode() != null) codes.add(s.getCode());

        for (String[] d : STANDARDS) {
            if (codes.add(d[0])) sources.save(standard(d[0], d[1], d[2], d[3], d[4]));
        }
        for (String[] d : POLICIES) {
            if (codes.add(d[0])) sources.save(internal(ComplianceSourceService.KIND_POLICY, d[0], d[1], d[2]));
        }
        for (String[] d : PROCESSES) {
            if (codes.add(d[0])) sources.save(internal(ComplianceSourceService.KIND_PROCESS, d[0], d[1], d[2]));
        }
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

    private ComplianceSource standard(String code, String name, String issuer, String version, String url) {
        return ComplianceSource.builder()
            .kind(ComplianceSourceService.KIND_STANDARD).code(code).name(name).issuer(issuer)
            .jurisdiction("International").versionLabel(version).sourceUrl(url)
            .description(STANDARD_DESC.getOrDefault(code, name))
            .isInternal(false).status("Active").build();
    }

    private ComplianceSource internal(String kind, String code, String name, String description) {
        return ComplianceSource.builder()
            .kind(kind).code(code).name(name).description(description)
            .isInternal(true).status("Active").build();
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

    private static final String[][] STANDARDS = {
        {"ISO27001", "ISO/IEC 27001:2022 Information Security Management", "ISO/IEC", "2022", "https://www.iso.org/standard/27001"},
        {"ISO27701", "ISO/IEC 27701 Privacy Information Management", "ISO/IEC", "2019", "https://www.iso.org/standard/71670.html"},
        {"ISO22301", "ISO 22301 Business Continuity Management", "ISO", "2019", "https://www.iso.org/standard/75106.html"},
        {"ISO31000", "ISO 31000:2018 Risk Management", "ISO", "2018", "https://www.iso.org/standard/65694.html"},
        {"ISO9001", "ISO 9001:2015 Quality Management", "ISO", "2015", "https://www.iso.org/standard/62085.html"},
        {"ISO45001", "ISO 45001:2018 Occupational Health and Safety", "ISO", "2018", "https://www.iso.org/standard/63787.html"},
        {"PCI-DSS", "PCI DSS v4.0.1", "PCI Security Standards Council", "4.0.1", "https://www.pcisecuritystandards.org/"},
        {"NIST-CSF", "NIST Cybersecurity Framework 2.0", "NIST", "2.0", "https://www.nist.gov/cyberframework"},
        {"COBIT", "COBIT 2019 Governance and Management Objectives", "ISACA", "2019", "https://www.isaca.org/resources/cobit"},
        {"SOC2", "SOC 2 Trust Services Criteria", "AICPA", "2022", "https://www.aicpa-cima.com/topic/audit-assurance/audit-and-assurance-greater-than-soc-2"},
    };

    private static final java.util.Map<String, String> STANDARD_DESC = java.util.Map.ofEntries(
        java.util.Map.entry("ISO27001", "Requirements for establishing, implementing, maintaining and continually improving an information security management system (ISMS)."),
        java.util.Map.entry("ISO27701", "Extension to ISO 27001/27002 for privacy information management (PIMS); guidance for controllers and processors."),
        java.util.Map.entry("ISO22301", "Requirements for a business continuity management system (BCMS) to prepare for, respond to and recover from disruptions."),
        java.util.Map.entry("ISO31000", "Principles and guidelines for risk management applicable to any organisation."),
        java.util.Map.entry("ISO9001", "Requirements for a quality management system (QMS)."),
        java.util.Map.entry("ISO45001", "Requirements for an occupational health and safety management system (OH&S)."),
        java.util.Map.entry("PCI-DSS", "Payment Card Industry Data Security Standard — controls for organisations that store, process or transmit cardholder data."),
        java.util.Map.entry("NIST-CSF", "Voluntary framework of cybersecurity outcomes across Govern, Identify, Protect, Detect, Respond and Recover functions."),
        java.util.Map.entry("COBIT", "Governance framework for enterprise IT, aligning IT objectives with business goals and controls."),
        java.util.Map.entry("SOC2", "Reporting criteria for security, availability, processing integrity, confidentiality and privacy of service organisations.")
    );

    private static final String[][] POLICIES = {
        {"POL-AUP", "Acceptable Use Policy", "Defines the acceptable and prohibited use of the organisation's IT systems, devices, email, internet and data by staff and contractors. Covers personal use, security responsibilities, monitoring and the disciplinary consequences of misuse."},
        {"POL-ISP", "Information Security Policy", "The organisation's overarching information security policy. States the security objectives, governance structure, roles and responsibilities, and the mandatory control expectations (access, encryption, patching, incident handling) that all staff and third parties must follow."},
        {"POL-DRP", "Data Retention Policy", "Sets out how long each class of record and personal data is retained and when it must be securely deleted or anonymised. Covers statutory and regulatory minimum periods, retention schedules, legal holds and secure disposal methods."},
        {"POL-ACCS", "Access Control Policy", "Governs how access to systems and data is requested, approved, granted, reviewed and revoked. Includes least-privilege, segregation of duties, privileged-access management, remote access, and periodic access recertification."},
        {"POL-PWD", "Password & Authentication Policy", "Defines password strength, rotation, reuse and storage rules, and where multi-factor authentication is mandatory. Applies to all users, administrative accounts and service accounts."},
        {"POL-DPP", "Data Protection & Privacy Policy", "Explains how the organisation lawfully collects, processes, stores, shares and transfers personal data in line with the Nigeria Data Protection Act. Covers lawful bases, consent, data subject rights, breach notification and cross-border transfers."},
        {"POL-IRP", "Incident Response Policy", "Establishes how security and personal-data incidents are detected, reported, triaged, escalated, contained and communicated. Defines severity levels, the incident response team, regulatory notification timelines and post-incident review."},
        {"POL-BCP", "Business Continuity Policy", "Sets the organisation's commitments, roles and governance for business continuity and disaster recovery. Covers business impact analysis, recovery objectives, plan maintenance and periodic testing."},
        {"POL-TPR", "Third-Party Risk Management Policy", "Governs the selection, due diligence, contracting, ongoing monitoring and offboarding of vendors and service providers. Requires security, confidentiality, audit and incident-notification clauses and periodic reassessment by risk tier."},
        {"POL-AML", "AML/CFT Policy", "The organisation's anti-money-laundering and counter-terrorist-financing policy. Covers the compliance officer, enterprise-wide risk assessment, customer due diligence, transaction monitoring, sanctions screening, record-keeping and suspicious-transaction reporting."},
        {"POL-ACD", "Anti-Bribery & Corruption Policy", "Prohibits bribery and corruption in all forms. Covers gifts, hospitality and facilitation payments, conflicts of interest, due diligence on agents, and the confidential whistleblowing channel."},
        {"POL-SAN", "Sanctions Screening Policy", "Defines how customers, transactions, counterparties and payments are screened against UN, Nigerian and other applicable sanctions and watchlists; how matches are investigated, frozen and reported without delay; and how lists are kept current."},
        {"POL-CHG", "Change Management Policy", "Governs how changes to systems, infrastructure and configurations are requested, risk-assessed, approved, tested, released and rolled back, including emergency changes and separation of duties between developer, tester and releaser."},
        {"POL-REC", "Records Management Policy", "Explains how records and electronic evidence are created, classified, stored, protected, retrieved and disposed of so they remain accurate, complete and producible to a regulator or court."},
        {"POL-PHY", "Physical Security Policy", "Sets controls for physical access to premises, data centres and sensitive areas, including access authorisation and review, visitor management, surveillance, and environmental protections such as power, fire and cooling."},
    };

    private static final String[][] PROCESSES = {
        {"PRC-INC", "Incident Management Process", "Purpose: handle security and data incidents end to end. Steps: 1) detect and log the incident; 2) triage and assign severity; 3) contain and eradicate the cause; 4) recover affected services; 5) notify the regulator and affected parties where required; 6) record evidence and run a post-incident review with corrective actions."},
        {"PRC-ACC", "Access Management Process", "Purpose: give the right people the right access and remove it when no longer needed. Steps: 1) request access with approval; 2) provision least-privilege accounts; 3) enforce MFA for privileged and remote access; 4) review access at least every six months; 5) de-provision promptly on exit or role change."},
        {"PRC-VUL", "Vulnerability & Patch Management Process", "Purpose: find and fix weaknesses before they are exploited. Steps: 1) run scheduled vulnerability scans and periodic penetration tests; 2) prioritise findings by severity and exploitability; 3) apply patches within defined SLAs; 4) track remediation to closure and re-test."},
        {"PRC-CHG", "Change Management Process", "Purpose: control changes to systems and infrastructure. Steps: 1) raise a change request; 2) assess risk and impact; 3) obtain approval from the change authority; 4) test in a non-production environment; 5) release with a rollback plan; 6) review after implementation."},
        {"PRC-BKUP", "Backup & Recovery Process", "Purpose: ensure data can be restored after loss or corruption. Steps: 1) define backup schedules and retention; 2) encrypt and protect backups; 3) store an off-site copy; 4) perform regular restore tests; 5) log outcomes and fix failures."},
        {"PRC-MON", "Log Monitoring & SIEM Process", "Purpose: detect and investigate suspicious activity. Steps: 1) collect and time-sync security logs; 2) protect logs from tampering; 3) centralise into a SIEM with alerting rules; 4) triage and investigate alerts; 5) escalate confirmed events into incident management."},
        {"PRC-ASM", "IT Asset Management Process", "Purpose: know what assets exist and who owns them. Steps: 1) maintain a hardware, software and information-asset inventory; 2) assign an owner to each asset; 3) classify by sensitivity and criticality; 4) manage the lifecycle from acquisition to retirement."},
        {"PRC-DIS", "Asset Disposal & Media Sanitisation Process", "Purpose: prevent data leakage at end of life. Steps: 1) identify assets due for disposal; 2) securely wipe or physically destroy media; 3) obtain and retain disposal certificates; 4) update the asset inventory."},
        {"PRC-NET", "Network Security Review Process", "Purpose: keep the network securely configured. Steps: 1) review firewall and segmentation rules at least every six months; 2) document and approve changes; 3) monitor for unauthorised configuration; 4) test and re-validate after changes."},
        {"PRC-VEND", "Third-Party Onboarding Process", "Purpose: onboard vendors safely. Steps: 1) select the vendor; 2) perform security and financial due diligence proportional to risk; 3) execute contracts with security and audit clauses; 4) register the vendor with a risk rating; 5) schedule ongoing monitoring and reassessment."},
        {"PRC-BCP", "Business Continuity & Disaster Recovery Process", "Purpose: keep critical services running and recover quickly. Steps: 1) perform a business impact analysis; 2) define RTO/RPO per service; 3) document continuity and recovery plans; 4) run annual exercises; 5) update plans from lessons learned."},
        {"PRC-DSR", "Data Subject Rights Process", "Purpose: honour data-subject requests. Steps: 1) receive and log the request; 2) verify the requester's identity; 3) locate the data; 4) fulfil access, correction, deletion or objection within the statutory timeframe; 5) record the outcome and any lawful refusals."},
        {"PRC-DPIA", "Data Protection Impact Assessment Process", "Purpose: assess high-risk processing before it starts. Steps: 1) screen processing activities for high risk; 2) consult stakeholders; 3) document the assessment and mitigating measures; 4) file the DPIA with the regulator where required; 5) review when the processing changes."},
        {"PRC-PENTEST", "Security Testing Process", "Purpose: validate defences with an adversary's eye. Steps: 1) commission an annual penetration test and after significant change; 2) scope the test with a qualified provider; 3) remediate findings by severity; 4) retest to confirm closure."},
        {"PRC-PHYD", "Physical Access Management Process", "Purpose: protect sensitive physical areas. Steps: 1) authorise and badge physical access; 2) log entry and visitors; 3) review access lists periodically; 4) test environmental controls (power, fire, cooling)."},
        {"PRC-CDD", "Customer Due Diligence Process", "Purpose: know your customer. Steps: 1) identify the customer and any beneficial owners; 2) verify identity from reliable, independent sources; 3) determine the risk level; 4) apply risk-based measures; 5) refresh due diligence periodically and on trigger events."},
        {"PRC-EDD", "Enhanced Due Diligence Process", "Purpose: apply extra scrutiny to higher-risk relationships. Steps: 1) identify high-risk customers, PEPs and correspondent relationships; 2) obtain additional documentation on source of funds and wealth; 3) obtain senior-management approval; 4) apply enhanced ongoing monitoring."},
        {"PRC-SAN", "Sanctions & Watchlist Screening Process", "Purpose: stop prohibited dealings. Steps: 1) screen customers, transactions and counterparties against UN, Nigerian and other applicable lists; 2) investigate and clear potential matches; 3) freeze funds and report hits without delay; 4) keep screening lists current."},
        {"PRC-TXN", "Transaction Monitoring Process", "Purpose: detect suspicious activity. Steps: 1) define monitoring rules and typologies with thresholds; 2) generate and triage alerts; 3) investigate and document dispositions; 4) escalate genuine suspicion into the STR process."},
        {"PRC-STR", "Suspicious Transaction Reporting Process", "Purpose: report suspicious activity to the authorities. Steps: 1) investigate the alert; 2) decide whether suspicion is well-founded; 3) prepare and file the report with the NFIU within the required timeframe; 4) retain supporting records confidentially."},
        {"PRC-FRD", "Fraud Investigation Process", "Purpose: detect, investigate and recover from fraud. Steps: 1) log the reported fraud; 2) investigate and gather evidence; 3) recover assets where possible; 4) report internally and to authorities as required; 5) apply lessons learned to controls."},
        {"PRC-CMP", "Complaint Handling Process", "Purpose: resolve customer complaints fairly and on time. Steps: 1) log and acknowledge the complaint; 2) investigate; 3) decide and communicate the outcome within regulatory timelines; 4) escalate unresolved cases; 5) analyse trends for root cause."},
        {"PRC-RET", "Regulatory Returns Filing Process", "Purpose: file accurate returns on time. Steps: 1) prepare the return from reconciled source data; 2) review and obtain sign-off; 3) submit via the regulator's channel by the deadline; 4) retain evidence of filing and the submitted data."},
        {"PRC-REG", "Regulatory Change Management Process", "Purpose: keep pace with regulatory change. Steps: 1) horizon-scan for new and amended regulations; 2) assess the impact on the business; 3) update obligations, policies and controls; 4) assign owners and deadlines; 5) track implementation to completion."},
        {"PRC-RISK", "Risk Assessment Process", "Purpose: understand and manage risk. Steps: 1) identify risks from a consistent taxonomy; 2) rate likelihood and impact; 3) decide treatment (mitigate, transfer, accept, avoid); 4) record owner and due date in the risk register; 5) monitor and reassess periodically."},
        {"PRC-CTRL", "Control Testing Process", "Purpose: prove controls work. Steps: 1) schedule tests by control cadence; 2) assign a tester; 3) execute the test and gather evidence; 4) record the result and reviewer sign-off; 5) raise and remediate a finding on failure."},
        {"PRC-ISSUE", "Issue & Remediation Management Process", "Purpose: fix problems and prove it. Steps: 1) log the issue or gap; 2) assign an owner and deadline; 3) agree a remediation plan; 4) track progress; 5) verify and close with evidence."},
        {"PRC-POL", "Policy Lifecycle Process", "Purpose: keep policies current. Steps: 1) draft the policy; 2) obtain stakeholder and compliance review; 3) approve at the right level; 4) publish and communicate; 5) re-review at least annually or on change."},
        {"PRC-TRN", "Training & Awareness Process", "Purpose: build a compliant workforce. Steps: 1) define role-based curricula; 2) deliver onboarding and annual training; 3) run awareness campaigns and phishing simulations; 4) track completion; 5) follow up with non-completers."},
        {"PRC-WBL", "Whistleblowing Process", "Purpose: surface wrongdoing safely. Steps: 1) provide confidential speak-up channels; 2) acknowledge and triage the concern; 3) investigate independently; 4) report the outcome to governance; 5) protect the reporter from retaliation."},
    };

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
