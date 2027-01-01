-- Seed the Compliance Sources reference vocabulary: Standards, Internal Policies and Processes.
-- Regulations are derived from the acts table at runtime; these curated rows are Flyway-seeded.
INSERT INTO compliance_sources (kind, code, name, description, issuer, jurisdiction, version_label, source_url, theme, is_internal, status) VALUES
('STANDARD', 'ISO27001', 'ISO/IEC 27001:2022 Information Security Management',
'Purpose
Specifies requirements for establishing, implementing, maintaining and continually improving an information security management system (ISMS).

Scope
Applies to any organisation that manages the security of information assets.

Key requirements
- Maintain a documented ISMS with defined scope, policy and risk-assessment approach.
- Identify and treat information-security risks, and record the applicable controls.
- Operate the applicable controls, measure ISMS performance and drive continual improvement.

Review
Reviewed at least annually with the ISMS management review; owned by the Head of Information Security.',
'ISO/IEC', 'International', '2022', 'https://www.iso.org/standard/27001', 'Cybersecurity', FALSE, 'Active'),
('STANDARD', 'ISO27701', 'ISO/IEC 27701 Privacy Information Management',
'Purpose
Extends information security management with requirements for privacy information management (PIMS) for controllers and processors.

Scope
Applies to organisations that process personally identifiable information under a privacy management system.

Key requirements
- Define privacy roles, lawful bases and data-subject handling within the management system.
- Map privacy controls to the processing lifecycle and keep records of processing.
- Operate and review the PIMS alongside the ISMS.

Review
Reviewed at least annually; owned jointly by the Data Protection Officer and the Head of Information Security.',
'ISO/IEC', 'International', '2019', 'https://www.iso.org/standard/71670.html', 'Data Protection', FALSE, 'Active'),
('STANDARD', 'ISO22301', 'ISO 22301 Business Continuity Management',
'Purpose
Specifies requirements for a business continuity management system (BCMS) to prepare for, respond to and recover from disruptions.

Scope
Applies to any organisation that must keep critical services running through disruption.

Key requirements
- Establish continuity objectives, impact analysis and recovery priorities.
- Maintain documented continuity and recovery plans with roles and resources.
- Exercise, review and improve the BCMS on a defined cycle.

Review
Reviewed at least annually with continuity exercises; owned by the Business Continuity Manager.',
'ISO', 'International', '2019', 'https://www.iso.org/standard/75106.html', 'Operations & Resilience', FALSE, 'Active'),
('STANDARD', 'ISO31000', 'ISO 31000:2018 Risk Management',
'Purpose
Provides principles and guidelines for risk management applicable to any organisation.

Scope
Applies to the management of risk across all levels of the organisation.

Key requirements
- Integrate risk management into governance, planning and decision-making.
- Maintain a defined risk process with clear roles and criteria.
- Monitor, review and continually improve the risk framework.

Review
Reviewed at least annually; owned by the Chief Risk Officer.',
'ISO', 'International', '2018', 'https://www.iso.org/standard/65694.html', 'Risk Management', FALSE, 'Active'),
('STANDARD', 'ISO9001', 'ISO 9001:2015 Quality Management',
'Purpose
Specifies requirements for a quality management system (QMS).

Scope
Applies to organisations that must consistently provide products and services that meet customer and regulatory requirements.

Key requirements
- Maintain documented processes with clear responsibility and authority.
- Monitor and measure quality performance and address non-conformity.
- Drive continual improvement through audits and management review.

Review
Reviewed at least annually; owned by the Head of Quality.',
'ISO', 'International', '2015', 'https://www.iso.org/standard/62085.html', 'Conduct Risk', FALSE, 'Active'),
('STANDARD', 'ISO45001', 'ISO 45001:2018 Occupational Health and Safety',
'Purpose
Specifies requirements for an occupational health and safety (OH&S) management system.

Scope
Applies to organisations responsible for the health and safety of workers and others.

Key requirements
- Identify hazards, assess OH&S risks and operate the associated controls.
- Maintain OH&S objectives, competence and incident reporting.
- Review and improve OH&S performance on a defined cycle.

Review
Reviewed at least annually; owned by the Head of Health and Safety.',
'ISO', 'International', '2018', 'https://www.iso.org/standard/63787.html', 'Risk Management', FALSE, 'Active'),
('STANDARD', 'PCI-DSS', 'PCI DSS v4.0.1',
'Purpose
Sets security requirements for organisations that store, process or transmit cardholder data.

Scope
Applies to all systems and processes that handle cardholder data or sensitive authentication data.

Key requirements
- Protect stored and transmitted cardholder data with encryption and access controls.
- Maintain a secure network, monitor access and test security regularly.
- Meet the standard''s requirements and reporting obligations.

Review
Reviewed at least annually and on significant change; owned by the Head of Information Security.',
'PCI Security Standards Council', 'International', '4.0.1', 'https://www.pcisecuritystandards.org/', 'Cybersecurity', FALSE, 'Active'),
('STANDARD', 'NIST-CSF', 'NIST Cybersecurity Framework 2.0',
'Purpose
Provides a voluntary framework of cybersecurity outcomes across Govern, Identify, Protect, Detect, Respond and Recover.

Scope
Applies to organisations seeking a structured approach to managing cybersecurity risk.

Key requirements
- Establish cybersecurity governance and risk-management priorities.
- Implement protective, detective and responsive capabilities.
- Continuously improve the cyber risk posture based on lessons learned.

Review
Reviewed at least annually; owned by the Head of Information Security.',
'NIST', 'International', '2.0', 'https://www.nist.gov/cyberframework', 'Cybersecurity', FALSE, 'Active'),
('STANDARD', 'COBIT', 'COBIT 2019 Governance and Management Objectives',
'Purpose
Provides a governance and management framework for enterprise IT, aligning IT objectives with business goals.

Scope
Applies to the governance and management of enterprise IT and information systems.

Key requirements
- Define IT governance and management objectives with clear accountability.
- Operate controls for planning, building, running and monitoring IT.
- Measure and improve IT performance against objectives.

Review
Reviewed at least annually; owned by the Chief Information Officer.',
'ISACA', 'International', '2019', 'https://www.isaca.org/resources/cobit', 'Corporate Governance', FALSE, 'Active'),
('STANDARD', 'SOC2', 'SOC 2 Trust Services Criteria',
'Purpose
Defines reporting criteria for security, availability, processing integrity, confidentiality and privacy of service organisations.

Scope
Applies to service organisations that handle customer data and require independent assurance.

Key requirements
- Design and operate controls aligned to the applicable trust services criteria.
- Monitor control effectiveness and remediate exceptions.
- Undergo periodic independent examination and reporting.

Review
Reviewed at least annually; owned by the Head of Information Security.',
'AICPA', 'International', '2022', 'https://www.aicpa-cima.com/topic/audit-assurance/audit-and-assurance-greater-than-soc-2', 'Risk Management', FALSE, 'Active'),
('INTERNAL_POLICY', 'POL-AUP', 'Acceptable Use Policy',
'Purpose
Defines the acceptable and prohibited use of the organisation''s IT systems, devices, email, internet and data so that technology is used lawfully and securely.

Scope
Applies to all employees, contract staff, interns and vendors who access the organisation''s network, applications, email, endpoints or data on any device connected to its resources.

Key requirements
- Use organisation systems only for authorised business purposes; limited personal use is permitted provided it is lawful and does not endanger assets.
- All access is authenticated with a unique account and multi-factor authentication where mandated.
- Do not circumvent security controls, install unapproved software, share credentials, or use unauthorised services for organisation data.
- Classify, store and share information only through approved channels.
- Activity on organisation systems is monitored and logged; users have no expectation of privacy on organisation-owned assets.
- Report suspected misuse, lost devices or security incidents without delay.
- Breach of this policy may result in withdrawal of access and disciplinary or contractual action.

Review
Reviewed at least annually by the Head of Information Security, or on significant change.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-ISP', 'Information Security Policy',
'Purpose
States the organisation''s security objectives, governance, roles and the mandatory control expectations that all staff and third parties must follow.

Scope
Applies to all information assets, systems, staff, contractors and third parties, and to all processing environments.

Key requirements
- Maintain a security governance structure with defined roles and responsibilities.
- Apply the mandatory controls for access, encryption, patching and incident handling.
- Classify information and protect it in line with its sensitivity.
- Manage security risk through a documented assessment and treatment cycle.
- Report and manage security incidents under the Incident Response Policy.
- Monitor compliance with this policy and address exceptions through approved risk acceptance.

Review
Reviewed at least annually by the Head of Information Security; approved by the Chief Compliance Officer.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-DRP', 'Data Retention Policy',
'Purpose
Sets out how long each class of record and personal data is retained and when it must be securely deleted or anonymised.

Scope
Applies to all records and personal data held in any format across the organisation and its processors.

Key requirements
- Maintain a retention schedule with statutory and regulatory minimum periods per record class.
- Apply legal holds that suspend deletion where required.
- Dispose of records using approved secure deletion or anonymisation methods.
- Record and evidence disposal to demonstrate accountability.
- Review the retention schedule at least annually.

Review
Reviewed at least annually; owned by the Records Manager.',
NULL, NULL, NULL, NULL, 'Data Protection', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-ACCS', 'Access Control Policy',
'Purpose
Governs how access to systems and data is requested, approved, granted, reviewed and revoked.

Scope
Applies to all users, administrative and service accounts across all systems and data.

Key requirements
- Grant access on a least-privilege, need-to-know basis with documented approval.
- Enforce separation of duties and controls over privileged accounts.
- Apply multi-factor authentication for privileged and remote access.
- Review access at least every six months and recertify.
- Revoke access promptly on exit or role change.
- Log and monitor privileged activity.

Review
Reviewed at least annually; owned by the Head of Information Security.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-PWD', 'Password & Authentication Policy',
'Purpose
Defines password strength, rotation, reuse and storage rules and where multi-factor authentication is mandatory.

Scope
Applies to all users, administrative accounts and service accounts across all systems.

Key requirements
- Enforce minimum length and complexity, and prohibit password reuse.
- Store passwords only in hashed, salted form; never share or write them down.
- Require multi-factor authentication for privileged, remote and high-risk access.
- Manage service and shared accounts with vaulting and rotation.
- Lock accounts after defined failed attempts and monitor authentication anomalies.

Review
Reviewed at least annually; owned by the Head of Information Security.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-DPP', 'Data Protection & Privacy Policy',
'Purpose
Explains how the organisation lawfully collects, processes, stores, shares and transfers personal data.

Scope
Applies to all personal data processed by the organisation and by processors acting on its behalf.

Key requirements
- Process personal data only on a valid lawful basis and for a defined purpose.
- Provide clear privacy notices and honour data-subject rights.
- Apply data minimisation, accuracy and storage-limitation principles.
- Protect personal data with appropriate technical and organisational measures.
- Notify breaches and conduct impact assessments for high-risk processing.
- Govern cross-border transfers with appropriate safeguards.

Review
Reviewed at least annually; owned by the Data Protection Officer.',
NULL, NULL, NULL, NULL, 'Data Protection', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-IRP', 'Incident Response Policy',
'Purpose
Establishes how security and personal-data incidents are detected, reported, triaged, escalated, contained and communicated.

Scope
Applies to all confirmed or suspected security and data incidents affecting the organisation or its third parties.

Key requirements
- Define severity levels and the incident response team and roles.
- Require prompt internal reporting of incidents and near-misses.
- Contain, eradicate and recover using documented playbooks.
- Meet regulatory and data-subject notification timelines.
- Preserve evidence and run a post-incident review with corrective actions.
- Test the response capability through periodic exercises.

Review
Reviewed at least annually, or on significant change; owned by the Head of Information Security.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-BCP', 'Business Continuity Policy',
'Purpose
Sets the organisation''s commitments, roles and governance for business continuity and disaster recovery.

Scope
Applies to all critical services, systems and supporting third parties.

Key requirements
- Conduct a business impact analysis and define recovery objectives.
- Maintain documented continuity and recovery plans for critical services.
- Assign roles, resources and decision authority for activation.
- Test plans periodically and update from lessons learned.
- Keep plans aligned with the risk-management framework.

Review
Reviewed at least annually, with continuity exercises; owned by the Business Continuity Manager.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-TPR', 'Third-Party Risk Management Policy',
'Purpose
Governs the selection, due diligence, contracting, monitoring and offboarding of vendors and service providers.

Scope
Applies to all external providers that access data, systems or deliver critical services.

Key requirements
- Perform risk-based due diligence before onboarding a provider.
- Include security, confidentiality, audit and incident-notification clauses in contracts.
- Register each provider with a risk rating and owner.
- Monitor provider performance and reassess periodically by risk tier.
- Manage offboarding, including access revocation and data return or deletion.

Review
Reviewed at least annually; owned by the Head of Third-Party Risk.',
NULL, NULL, NULL, NULL, 'Third-Party Risk', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-AML', 'AML/CFT Policy',
'Purpose
States the organisation''s anti-money-laundering and counter-terrorist-financing commitments and the framework that delivers them.

Scope
Applies to all business lines, staff, agents and third parties involved in customer or transaction handling.

Key requirements
- Appoint a compliance officer with responsibility for the AML/CFT programme.
- Perform an enterprise-wide risk assessment and apply a risk-based approach.
- Conduct customer due diligence and enhanced due diligence for higher-risk relationships.
- Monitor transactions and screen against sanctions and watchlists.
- Keep records and report suspicious activity to the authorities.
- Train staff and test the programme periodically.

Review
Reviewed at least annually; owned by the AML/CFT Compliance Officer.',
NULL, NULL, NULL, NULL, 'AML/CFT', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-ACD', 'Anti-Bribery & Corruption Policy',
'Purpose
Prohibits bribery and corruption in all forms across the organisation''s activities.

Scope
Applies to all staff, agents, intermediaries and third parties acting for the organisation.

Key requirements
- Prohibit the offer or acceptance of bribes, including facilitation payments.
- Control gifts, hospitality and political or charitable contributions.
- Identify and manage conflicts of interest.
- Perform due diligence on agents and intermediaries.
- Provide a confidential whistleblowing channel.
- Investigate and address breaches and report where required.

Review
Reviewed at least annually; owned by the Chief Compliance Officer.',
NULL, NULL, NULL, NULL, 'Anti-Bribery & Corruption', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-SAN', 'Sanctions Screening Policy',
'Purpose
Defines how customers, transactions, counterparties and payments are screened against applicable sanctions and watchlists.

Scope
Applies to all onboarding, transaction processing and payment activities.

Key requirements
- Screen against applicable sanctions and watchlists at onboarding and on every relevant transaction.
- Define match thresholds and investigate and clear potential matches promptly.
- Freeze funds and report hits to the authorities without delay where required.
- Keep screening lists current and version-controlled.
- Retain screening records and evidence of dispositions.

Review
Reviewed at least annually; owned by the AML/CFT Compliance Officer.',
NULL, NULL, NULL, NULL, 'AML/CFT', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-CHG', 'Change Management Policy',
'Purpose
Governs how changes to systems, infrastructure and configurations are requested, risk-assessed, approved, tested, released and rolled back.

Scope
Applies to all changes to production systems, infrastructure and configuration, including emergency changes.

Key requirements
- Raise and record every change request with a risk and impact assessment.
- Obtain approval from the change authority before release.
- Test changes in a non-production environment with a rollback plan.
- Separate the duties of developer, tester and releaser.
- Document emergency changes and review them after the fact.
- Review change outcomes and feed lessons back.

Review
Reviewed at least annually; owned by the Head of IT Change.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-REC', 'Records Management Policy',
'Purpose
Explains how records and electronic evidence are created, classified, stored, protected, retrieved and disposed of.

Scope
Applies to all records, in any format, created or held by the organisation.

Key requirements
- Classify records and apply controls based on their sensitivity and retention class.
- Store records in approved repositories with access controls and backups.
- Ensure records remain accurate, complete and retrievable when required.
- Dispose of records under the Data Retention Policy.
- Preserve records for legal holds and investigations.

Review
Reviewed at least annually; owned by the Records Manager.',
NULL, NULL, NULL, NULL, 'Data Protection', TRUE, 'Active'),
('INTERNAL_POLICY', 'POL-PHY', 'Physical Security Policy',
'Purpose
Sets controls for physical access to premises, data centres and sensitive areas.

Scope
Applies to all premises, data centres and areas where information assets are stored or processed.

Key requirements
- Authorise and badge physical access on a least-privilege basis.
- Log entry, manage visitors and control escorted access.
- Review physical access lists periodically.
- Protect against environmental risks such as power, fire and cooling failure.
- Monitor sensitive areas with surveillance and intrusion detection.

Review
Reviewed at least annually; owned by the Head of Physical Security.',
NULL, NULL, NULL, NULL, 'Physical Security', TRUE, 'Active'),
('PROCESS', 'PRC-INC', 'Incident Management Process',
'Purpose
Ensures security and personal-data incidents are detected, reported, contained, recovered and learnt from in a consistent, timely way.

Scope
Covers all confirmed or suspected confidentiality, integrity or availability incidents affecting systems, data or third parties.

Key steps
- Detect and log the incident from monitoring, user reports or vendor notice with a reference.
- Triage and assign severity, and assign an incident owner per the severity matrix.
- Contain and eradicate: isolate affected assets, preserve evidence and remove the root cause.
- Recover affected services from validated backups and confirm integrity before returning to production.
- Notify the regulator and affected data subjects within required timelines where applicable.
- Retain evidence, run a post-incident review and raise tracked corrective actions.

Owner & cadence
Owned by the Head of Information Security; the incident register is reviewed monthly and the process is tested through at least one annual exercise.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('PROCESS', 'PRC-ACC', 'Access Management Process',
'Purpose
Gives the right people the right access and removes it when it is no longer needed.

Scope
Covers access to all systems and data, including privileged, service and remote access.

Key steps
- Request access with documented approval and a defined owner.
- Provision least-privilege accounts and enforce multi-factor authentication where required.
- Manage privileged access through vaulting and session controls.
- Review and recertify access at least every six months.
- De-provision access promptly on exit or role change.

Owner & cadence
Owned by the Head of Identity and Access Management; access reviews run twice yearly.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('PROCESS', 'PRC-VUL', 'Vulnerability & Patch Management Process',
'Purpose
Finds and fixes weaknesses before they are exploited.

Scope
Covers all systems, applications and infrastructure within the organisation''s estate.

Key steps
- Run scheduled vulnerability scans and periodic penetration tests.
- Prioritise findings by severity and exploitability.
- Apply patches within defined remediation SLAs.
- Track remediation to closure and re-test.

Owner & cadence
Owned by the Head of Information Security; scanning runs monthly and critical patches are tracked against SLAs.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('PROCESS', 'PRC-CHG', 'Change Management Process',
'Purpose
Controls changes to systems and infrastructure so they are assessed, approved, tested and reversible.

Scope
Covers all production changes, including emergency changes.

Key steps
- Raise a change request with risk and impact assessment.
- Obtain approval from the change authority.
- Test in a non-production environment with a rollback plan.
- Release with monitoring and a defined rollback path.
- Review the change after implementation.

Owner & cadence
Owned by the Head of IT Change; the change advisory board meets weekly.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('PROCESS', 'PRC-BKUP', 'Backup & Recovery Process',
'Purpose
Ensures data can be restored after loss or corruption.

Scope
Covers all data and systems that the organisation must recover to operate.

Key steps
- Define backup schedules and retention aligned to recovery objectives.
- Encrypt and protect backups, and store an off-site copy.
- Perform regular restore tests and record outcomes.
- Investigate and fix backup failures promptly.

Owner & cadence
Owned by the Head of IT Operations; restores are tested at least quarterly.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('PROCESS', 'PRC-MON', 'Log Monitoring & SIEM Process',
'Purpose
Detects and investigates suspicious activity through centralised logging.

Scope
Covers security-relevant logs from systems, applications, network devices and security tools.

Key steps
- Collect and time-sync security logs and protect them from tampering.
- Centralise logs into a monitoring platform with alerting rules.
- Triage and investigate alerts within defined timelines.
- Escalate confirmed events into incident management.

Owner & cadence
Owned by the Security Operations Manager; alerts are triaged daily and rules are reviewed quarterly.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('PROCESS', 'PRC-ASM', 'IT Asset Management Process',
'Purpose
Maintains an accurate view of assets and who owns them.

Scope
Covers hardware, software and information assets across the organisation.

Key steps
- Maintain an inventory of hardware, software and information assets.
- Assign an owner to each asset and classify by sensitivity and criticality.
- Manage the lifecycle from acquisition to retirement.
- Reconcile the inventory against discovery data periodically.

Owner & cadence
Owned by the IT Asset Manager; the inventory is reconciled quarterly.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('PROCESS', 'PRC-DIS', 'Asset Disposal & Media Sanitisation Process',
'Purpose
Prevents data leakage at end of asset life.

Scope
Covers all storage media and devices due for reuse, transfer or disposal.

Key steps
- Identify assets due for disposal and confirm data sensitivity.
- Securely wipe or physically destroy media to recognised standards.
- Obtain and retain disposal certificates.
- Update the asset inventory.

Owner & cadence
Owned by the IT Asset Manager; disposals are recorded as they occur and reviewed quarterly.',
NULL, NULL, NULL, NULL, 'Data Protection', TRUE, 'Active'),
('PROCESS', 'PRC-NET', 'Network Security Review Process',
'Purpose
Keeps the network securely configured and segmented.

Scope
Covers firewalls, routers, segmentation and remote-access infrastructure.

Key steps
- Review firewall and segmentation rules at least every six months.
- Document and approve network changes.
- Monitor for unauthorised configuration changes.
- Test and re-validate controls after changes.

Owner & cadence
Owned by the Network Security Manager; rule reviews run twice yearly.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('PROCESS', 'PRC-VEND', 'Third-Party Onboarding Process',
'Purpose
Onboards vendors safely and manages their risk through the relationship.

Scope
Covers all external providers that access data, systems or deliver critical services.

Key steps
- Select the vendor and perform risk-based due diligence.
- Execute contracts with security, confidentiality and audit clauses.
- Register the vendor with a risk rating and owner.
- Schedule ongoing monitoring and reassessment.

Owner & cadence
Owned by the Head of Third-Party Risk; provider reviews follow each provider''s risk tier.',
NULL, NULL, NULL, NULL, 'Third-Party Risk', TRUE, 'Active'),
('PROCESS', 'PRC-BCP', 'Business Continuity & Disaster Recovery Process',
'Purpose
Keeps critical services running and recovers them quickly after disruption.

Scope
Covers all critical services, systems and supporting third parties.

Key steps
- Perform a business impact analysis and define recovery objectives.
- Document continuity and recovery plans per service.
- Run annual exercises and capture lessons learned.
- Update plans from exercise and incident outcomes.

Owner & cadence
Owned by the Business Continuity Manager; exercises run at least annually.',
NULL, NULL, NULL, NULL, 'Operations & Resilience', TRUE, 'Active'),
('PROCESS', 'PRC-DSR', 'Data Subject Rights Process',
'Purpose
Honours data-subject requests within statutory timeframes.

Scope
Covers access, correction, deletion, objection and portability requests.

Key steps
- Receive and log the request with a tracking reference.
- Verify the requester''s identity.
- Locate the relevant data and assess any lawful exemptions.
- Fulfil the request within the statutory timeframe.
- Record the outcome and any lawful refusals.

Owner & cadence
Owned by the Data Protection Officer; requests are tracked to closure within statutory timelines.',
NULL, NULL, NULL, NULL, 'Data Protection', TRUE, 'Active'),
('PROCESS', 'PRC-DPIA', 'Data Protection Impact Assessment Process',
'Purpose
Assesses high-risk processing before it begins.

Scope
Covers new or changed processing that is likely to result in high risk to individuals.

Key steps
- Screen processing activities for high risk.
- Consult stakeholders and the Data Protection Officer.
- Document the assessment and mitigating measures.
- File the assessment with the regulator where required.
- Review when the processing changes.

Owner & cadence
Owned by the Data Protection Officer; assessments are triggered by new or changed processing.',
NULL, NULL, NULL, NULL, 'Data Protection', TRUE, 'Active'),
('PROCESS', 'PRC-PENTEST', 'Security Testing Process',
'Purpose
Validates defences through independent, adversarial testing.

Scope
Covers externally and internally facing systems and applications.

Key steps
- Commission an annual penetration test and after significant change.
- Scope the test with a qualified provider.
- Remediate findings by severity.
- Retest to confirm closure.

Owner & cadence
Owned by the Head of Information Security; testing runs at least annually.',
NULL, NULL, NULL, NULL, 'Cybersecurity', TRUE, 'Active'),
('PROCESS', 'PRC-PHYD', 'Physical Access Management Process',
'Purpose
Protects sensitive physical areas with controlled, auditable access.

Scope
Covers premises, data centres and areas holding sensitive assets.

Key steps
- Authorise and badge physical access on a least-privilege basis.
- Log entry and manage visitors.
- Review access lists periodically.
- Test environmental controls such as power, fire and cooling.

Owner & cadence
Owned by the Head of Physical Security; access lists are reviewed quarterly.',
NULL, NULL, NULL, NULL, 'Physical Security', TRUE, 'Active'),
('PROCESS', 'PRC-CDD', 'Customer Due Diligence Process',
'Purpose
Establishes who the customer is and the risk they present.

Scope
Covers onboarding and periodic refresh for all customers and beneficial owners.

Key steps
- Identify the customer and any beneficial owners.
- Verify identity from reliable, independent sources.
- Determine the risk level and apply risk-based measures.
- Refresh due diligence periodically and on trigger events.

Owner & cadence
Owned by the AML/CFT Compliance Officer; refresh follows each customer''s risk tier.',
NULL, NULL, NULL, NULL, 'AML/CFT', TRUE, 'Active'),
('PROCESS', 'PRC-EDD', 'Enhanced Due Diligence Process',
'Purpose
Applies extra scrutiny to higher-risk relationships.

Scope
Covers high-risk customers, politically exposed persons and correspondent relationships.

Key steps
- Identify high-risk customers and relationships.
- Obtain additional documentation on source of funds and wealth.
- Obtain senior-management approval.
- Apply enhanced ongoing monitoring.

Owner & cadence
Owned by the AML/CFT Compliance Officer; high-risk relationships are reviewed at least annually.',
NULL, NULL, NULL, NULL, 'AML/CFT', TRUE, 'Active'),
('PROCESS', 'PRC-SAN', 'Sanctions & Watchlist Screening Process',
'Purpose
Prevents prohibited dealings through sanctions screening.

Scope
Covers customer, counterparty and transaction screening.

Key steps
- Screen customers, transactions and counterparties against applicable lists.
- Investigate and clear potential matches promptly.
- Freeze funds and report hits without delay where required.
- Keep screening lists current.

Owner & cadence
Owned by the AML/CFT Compliance Officer; lists are refreshed as published and screening is continuous.',
NULL, NULL, NULL, NULL, 'AML/CFT', TRUE, 'Active'),
('PROCESS', 'PRC-TXN', 'Transaction Monitoring Process',
'Purpose
Detects suspicious activity through monitoring rules and typologies.

Scope
Covers all transactions and customer activity subject to monitoring.

Key steps
- Define monitoring rules, typologies and thresholds.
- Generate and triage alerts.
- Investigate and document dispositions.
- Escalate genuine suspicion into the reporting process.

Owner & cadence
Owned by the AML/CFT Compliance Officer; alerts are triaged within defined timelines and rules are tuned periodically.',
NULL, NULL, NULL, NULL, 'AML/CFT', TRUE, 'Active'),
('PROCESS', 'PRC-STR', 'Suspicious Transaction Reporting Process',
'Purpose
Reports suspicious activity to the authorities.

Scope
Covers all activity that gives rise to a well-founded suspicion.

Key steps
- Investigate the alert or referral.
- Decide whether suspicion is well-founded.
- Prepare and file the report within the required timeframe.
- Retain supporting records confidentially.

Owner & cadence
Owned by the AML/CFT Compliance Officer; reports are filed within statutory timelines.',
NULL, NULL, NULL, NULL, 'AML/CFT', TRUE, 'Active'),
('PROCESS', 'PRC-FRD', 'Fraud Investigation Process',
'Purpose
Detects, investigates and recovers from fraud.

Scope
Covers internal and external fraud affecting the organisation and its customers.

Key steps
- Log the reported fraud with a reference.
- Investigate and gather evidence.
- Recover assets where possible.
- Report internally and to authorities as required.
- Apply lessons learned to controls.

Owner & cadence
Owned by the Head of Fraud; cases are tracked to closure and outcomes feed control improvements.',
NULL, NULL, NULL, NULL, 'Conduct Risk', TRUE, 'Active'),
('PROCESS', 'PRC-CMP', 'Complaint Handling Process',
'Purpose
Resolves customer complaints fairly and on time.

Scope
Covers all complaints received through any channel.

Key steps
- Log and acknowledge the complaint.
- Investigate the complaint and its root cause.
- Decide and communicate the outcome within regulatory timelines.
- Escalate unresolved cases.
- Analyse trends to drive improvement.

Owner & cadence
Owned by the Head of Customer Experience; complaints are reported monthly.',
NULL, NULL, NULL, NULL, 'Consumer Protection', TRUE, 'Active'),
('PROCESS', 'PRC-RET', 'Regulatory Returns Filing Process',
'Purpose
Files accurate returns on time.

Scope
Covers all regulatory returns, periodic and event-driven.

Key steps
- Prepare the return from reconciled source data.
- Review and obtain sign-off.
- Submit via the regulator''s channel by the deadline.
- Retain evidence of filing and the submitted data.

Owner & cadence
Owned by the Head of Regulatory Reporting; the filing calendar is monitored continuously.',
NULL, NULL, NULL, NULL, 'Corporate Governance', TRUE, 'Active'),
('PROCESS', 'PRC-REG', 'Regulatory Change Management Process',
'Purpose
Keeps pace with regulatory change.

Scope
Covers new and amended obligations from regulators and standards bodies.

Key steps
- Horizon-scan for new and amended regulations.
- Assess the impact on the business.
- Update obligations, policies and controls.
- Assign owners and deadlines.
- Track implementation to completion.

Owner & cadence
Owned by the Head of Regulatory Change; impact assessments are performed as changes arise.',
NULL, NULL, NULL, NULL, 'Corporate Governance', TRUE, 'Active'),
('PROCESS', 'PRC-RISK', 'Risk Assessment Process',
'Purpose
Identifies, rates and manages risk in a consistent way.

Scope
Covers all risk types across the organisation.

Key steps
- Identify risks from a consistent taxonomy.
- Rate likelihood and impact.
- Decide treatment (mitigate, transfer, accept, avoid).
- Record owner and due date in the risk register.
- Monitor and reassess periodically.

Owner & cadence
Owned by the Chief Risk Officer; the risk register is reviewed quarterly.',
NULL, NULL, NULL, NULL, 'Risk Management', TRUE, 'Active'),
('PROCESS', 'PRC-CTRL', 'Control Testing Process',
'Purpose
Proves that controls operate as intended.

Scope
Covers all controls in the control library.

Key steps
- Schedule tests by control cadence.
- Assign a tester independent of the control owner where required.
- Execute the test and gather evidence.
- Record the result and obtain reviewer sign-off.
- Raise and remediate a finding on failure.

Owner & cadence
Owned by the Head of Compliance Assurance; testing follows each control''s cadence.',
NULL, NULL, NULL, NULL, 'Risk Management', TRUE, 'Active'),
('PROCESS', 'PRC-ISSUE', 'Issue & Remediation Management Process',
'Purpose
Fixes problems and proves it with evidence.

Scope
Covers all issues, gaps and findings from any source.

Key steps
- Log the issue or gap with a reference.
- Assign an owner and deadline.
- Agree a remediation plan.
- Track progress against the deadline.
- Verify and close with evidence.

Owner & cadence
Owned by the Head of Compliance Assurance; open issues are reported monthly.',
NULL, NULL, NULL, NULL, 'Risk Management', TRUE, 'Active'),
('PROCESS', 'PRC-POL', 'Policy Lifecycle Process',
'Purpose
Keeps policies current, approved and communicated.

Scope
Covers all policies across the organisation.

Key steps
- Draft or update the policy.
- Obtain stakeholder and compliance review.
- Approve at the right level.
- Publish and communicate the policy.
- Re-review at least annually or on change.

Owner & cadence
Owned by the Chief Compliance Officer; each policy is reviewed at least annually.',
NULL, NULL, NULL, NULL, 'Corporate Governance', TRUE, 'Active'),
('PROCESS', 'PRC-TRN', 'Training & Awareness Process',
'Purpose
Builds a compliant, security-aware workforce.

Scope
Covers all staff, contractors and third parties as required by role.

Key steps
- Define role-based training curricula.
- Deliver onboarding and recurring training.
- Run awareness campaigns and simulations.
- Track completion and follow up with non-completers.

Owner & cadence
Owned by the Head of Compliance Training; completion is tracked continuously.',
NULL, NULL, NULL, NULL, 'People & Training', TRUE, 'Active'),
('PROCESS', 'PRC-WBL', 'Whistleblowing Process',
'Purpose
Surfaces wrongdoing safely and without retaliation.

Scope
Covers all staff, contractors and third parties.

Key steps
- Provide confidential speak-up channels.
- Acknowledge and triage the concern.
- Investigate independently and impartially.
- Report the outcome to governance.
- Protect the reporter from retaliation.

Owner & cadence
Owned by the Chief Compliance Officer; cases are reported to governance quarterly.',
NULL, NULL, NULL, NULL, 'Conduct Risk', TRUE, 'Active')
ON CONFLICT DO NOTHING;
