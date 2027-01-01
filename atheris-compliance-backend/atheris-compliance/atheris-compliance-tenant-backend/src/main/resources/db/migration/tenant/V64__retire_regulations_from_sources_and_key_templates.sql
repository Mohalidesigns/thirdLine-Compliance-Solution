-- Compliance Sources becomes a standards / internal-policies / processes register: regulations
-- (acts) are retired from the register. Existing REGULATION rows are removed and the now-unused
-- regulation_id column is dropped. Assessment templates are re-keyed from acts to sources.
DELETE FROM source_controls WHERE source_id IN (SELECT source_id FROM compliance_sources WHERE kind = 'REGULATION');
DELETE FROM compliance_sources WHERE kind = 'REGULATION';

DROP INDEX IF EXISTS idx_compliance_sources_regulation;
ALTER TABLE compliance_sources DROP COLUMN IF EXISTS regulation_id;

UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'COBIT' LIMIT 1) WHERE code IN ('CBN-ACT', 'BOFIA', 'CBN-CG');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'NIST-CSF' LIMIT 1) WHERE code IN ('CBN-CSF', 'CBN-OFI');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'POL-DPP' LIMIT 1) WHERE code IN ('NDPA', 'GAID');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'POL-ISP' LIMIT 1) WHERE code = 'CYBER-ACT';
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'POL-REC' LIMIT 1) WHERE code IN ('EVID', 'FOI', 'CRA', 'CAMA');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'PRC-CMP' LIMIT 1) WHERE code IN ('CBN-CP', 'FCCPA');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'PRC-TXN' LIMIT 1) WHERE code IN ('CBN-EPC', 'CBN-AAML');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'POL-AML' LIMIT 1) WHERE code IN ('MLPPA', 'CBN-AML');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'PRC-SAN' LIMIT 1) WHERE code IN ('CBN-TFS', 'TPPA');
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'PRC-CDD' LIMIT 1) WHERE code = 'CBN-KYC';
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'PRC-STR' LIMIT 1) WHERE code = 'NFIU';
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'POL-ACD' LIMIT 1) WHERE code = 'CPA';
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'PRC-REG' LIMIT 1) WHERE code = 'PRA';
UPDATE assessment_templates SET source_id = (SELECT source_id FROM compliance_sources WHERE code = 'PCI-DSS' LIMIT 1) WHERE code = 'PCI';

UPDATE assessment_templates t SET source_id = s.source_id
FROM compliance_sources s
WHERE t.source_id IS NULL AND t.code = s.code;

UPDATE assessment_templates t SET category = CASE s.kind
    WHEN 'STANDARD' THEN 'Standards'
    WHEN 'INTERNAL_POLICY' THEN 'Internal Policies'
    WHEN 'PROCESS' THEN 'Processes'
    ELSE t.category END
FROM compliance_sources s
WHERE t.source_id = s.source_id;
