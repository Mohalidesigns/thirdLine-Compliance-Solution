import { useMemo, useState } from 'react';
import { Box, Button, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { DataCard, KpiCards, SectionTable, StateBadge } from 'shared';
import { api } from '../../services/api';
import { EvidenceFileButton } from '../evidence/EvidenceFiles';

function csvCell(value) {
  const text = String(value ?? '');
  return `"${text.replaceAll('"', '""')}"`;
}

export default function ReportsTab() {
  const [campaignId, setCampaignId] = useState('');
  const campaignsQuery = useQuery({
    queryKey: ['assessments', 'campaigns', 'report-options'],
    queryFn: ({ signal }) => api.assessments.campaigns({ size: 200 }, { signal }),
  });
  const query = useQuery({
    queryKey: ['assessments', 'reports', campaignId],
    queryFn: ({ signal }) => api.assessments.reports(campaignId ? { campaignId } : {}, { signal }),
  });
  const report = query.data || {};
  const kpis = useMemo(() => [
    { key: 'total', label: 'Assessments', value: report.totalInstances || 0, tone: 'blue' },
    { key: 'complete', label: 'Finalised', value: report.completedInstances || 0, tone: 'green' },
    { key: 'overdue', label: 'Overdue', value: report.overdueInstances || 0, tone: 'red' },
    { key: 'gaps', label: 'Compliance gaps', value: report.complianceGaps || 0, tone: 'amber' },
    { key: 'remediation', label: 'Outstanding remediation', value: report.outstandingRemediation || 0, tone: 'orange' },
  ], [report]);
  const exportCsv = () => {
    const lines = [
      ['Assessment', 'Campaign', 'Department', 'Respondent', 'Status', 'Result', 'Score', 'Submitted'].map(csvCell).join(','),
      ...(report.instances || []).map((r) => [r.reference, r.campaignName, r.departmentName, r.respondentName, r.status, r.complianceStatus, r.score, r.submittedAt].map(csvCell).join(',')),
    ];
    const url = URL.createObjectURL(new Blob([lines.join('\n')], { type: 'text/csv;charset=utf-8' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = 'assessment-report.csv';
    link.click();
    URL.revokeObjectURL(url);
  };
  const instanceColumns = [
    { id: 'reference', label: 'Assessment', render: (r) => r.reference || `Assessment ${r.instanceId}` },
    { id: 'departmentName', label: 'Department', render: (r) => r.departmentName || '—' },
    { id: 'respondentName', label: 'Respondent', render: (r) => r.respondentName || '—' },
    { id: 'complianceStatus', label: 'Result', render: (r) => r.complianceStatus ? <StateBadge value={r.complianceStatus} label={r.complianceStatus.replaceAll('_', ' ')} /> : '—' },
    { id: 'status', label: 'Workflow', render: (r) => <StateBadge value={r.status} /> },
  ];
  const gapColumns = [
    { id: 'instanceReference', label: 'Assessment', render: (r) => r.instanceReference || '—' },
    { id: 'questionText', label: 'Question', truncate: true, minWidth: 260 },
    { id: 'responseValue', label: 'Response' },
    { id: 'obligationId', label: 'Obligation', render: (r) => r.obligationId ? `#${r.obligationId}` : '—' },
    { id: 'findingId', label: 'Remediation', render: (r) => r.findingId ? `Finding #${r.findingId}` : 'Not raised' },
  ];
  return (
    <Box>
      <Stack direction="row" spacing={2} sx={{ mb: 2, alignItems: 'center', flexWrap: 'wrap' }}>
        <TextField select size="small" label="Campaign" value={campaignId} onChange={(e) => setCampaignId(e.target.value)} sx={{ minWidth: 280 }}>
          <MenuItem value="">All campaigns</MenuItem>
          {(campaignsQuery.data?.content || []).map((c) => <MenuItem key={c.campaignId} value={String(c.campaignId)}>{c.name}</MenuItem>)}
        </TextField>
        <Button variant="outlined" onClick={exportCsv} disabled={!report.instances?.length}>Export CSV</Button>
      </Stack>
      <KpiCards items={kpis} columns={5} />
      <DataCard title="Assessment completion by department">
        <Stack spacing={1} sx={{ p: 2 }}>
          {Object.entries(report.byDepartment || {}).map(([name, count]) => <Typography key={name} variant="body2">{name || 'Unassigned'} <strong>{count}</strong></Typography>)}
          {!Object.keys(report.byDepartment || {}).length && <Typography color="text.secondary">No assessment data yet.</Typography>}
        </Stack>
      </DataCard>
      <DataCard title="Assessment results" subtitle="Campaign completion, departmental outcomes and workflow status.">
        <SectionTable columns={instanceColumns} rows={report.instances || []} total={report.totalInstances || 0} page={0} size={200}
          loading={query.isPending} error={query.error} rowKey={(r) => r.instanceId} emptyMessage="No assessment results to report." />
      </DataCard>
      <DataCard title="Compliance gaps" subtitle="Failed or partially compliant responses and linked remediation actions.">
        <SectionTable columns={gapColumns} rows={report.gaps || []} total={(report.gaps || []).length} page={0} size={200}
          loading={query.isPending} error={query.error} rowKey={(r) => r.responseId} emptyMessage="No assessment gaps found." />
      </DataCard>
      <DataCard title="Evidence package" subtitle={`${(report.evidence || []).length} supporting file(s)`}>
        <Stack spacing={1} sx={{ p: 2 }}>
          {(report.evidence || []).map((e) => <Box key={e.fileId} sx={{ display: 'flex', gap: 1, alignItems: 'center', flexWrap: 'wrap' }}>
            <EvidenceFileButton file={{ fileId: e.fileId, originalName: e.originalName, fileSize: e.fileSize }} />
            <Typography variant="caption" color="text.secondary">{e.instanceReference} · {e.questionText || e.description || ''}</Typography>
          </Box>)}
          {!report.evidence?.length && <Typography variant="body2" color="text.secondary">No assessment evidence has been uploaded.</Typography>}
        </Stack>
      </DataCard>
    </Box>
  );
}
