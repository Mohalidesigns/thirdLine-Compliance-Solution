import { useMemo, useState } from 'react';
import { Box, Button, Snackbar } from '@mui/material';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { DataCard, KpiCards, SectionTable, StateBadge } from 'shared';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import AssessmentWorkspace from './AssessmentWorkspace';

export default function ReviewsTab() {
  const qc = useQueryClient();
  const { user } = useAuth();
  const [selected, setSelected] = useState(null);
  const [toast, setToast] = useState('');
  const query = useQuery({
    queryKey: ['assessments', 'review-queue'],
    queryFn: ({ signal }) => api.assessments.reviewQueue({ page: 0, size: 200 }, { signal }),
  });
  const rows = query.data?.content || [];
  const attestationQuery = useQuery({
    queryKey: ['assessments', 'attestation-queue'],
    queryFn: ({ signal }) => api.assessments.instances({ status: 'NEEDS_ATTESTATION', size: 200 }, { signal }),
  });
  const attestationRows = attestationQuery.data?.content || [];
  const kpis = useMemo(() => [
    { key: 'queue', label: 'Awaiting review', value: query.data?.totalElements || 0, tone: 'orange' },
    { key: 'unattested', label: 'Awaiting attestation', value: attestationQuery.data?.totalElements || 0, tone: 'red' },
    { key: 'gaps', label: 'Non-compliant', value: rows.filter((r) => r.complianceStatus === 'NON_COMPLIANT').length, tone: 'amber' },
  ], [query.data, rows, attestationQuery.data]);
  const columns = [
    { id: 'reference', label: 'Assessment', minWidth: 190, render: (r) => r.reference || `Assessment ${r.instanceId}` },
    { id: 'campaignName', label: 'Campaign', render: (r) => r.campaignName || '—' },
    { id: 'departmentName', label: 'Department', render: (r) => r.departmentName || '—' },
    { id: 'respondentName', label: 'Respondent', render: (r) => r.respondentName || r.submittedByName || '—' },
    { id: 'submittedAt', label: 'Submitted', render: (r) => r.submittedAt ? new Date(r.submittedAt).toLocaleDateString() : '—' },
  ];
  return (
    <Box>
      <KpiCards items={kpis} columns={3} />
      <DataCard title="Compliance Review Queue" subtitle="Review submitted responses, evidence and linked controls before recommending an outcome.">
        <SectionTable columns={columns} rows={rows} total={query.data?.totalElements || 0} page={0} size={200}
          loading={query.isPending} error={query.error} rowKey={(r) => r.instanceId}
          onRowClick={(r) => setSelected({ id: r.instanceId, mode: 'review' })}
          emptyMessage="No submitted assessments are awaiting review."
          actions={(r) => <Button size="small" onClick={() => setSelected({ id: r.instanceId, mode: 'review' })}>Review</Button>} />
      </DataCard>
      <DataCard title="Management Attestation Queue" subtitle="Review formal attestations separately from response entry.">
        <SectionTable columns={columns} rows={attestationRows} total={attestationQuery.data?.totalElements || 0} page={0} size={200}
          loading={attestationQuery.isPending} error={attestationQuery.error} rowKey={(r) => r.instanceId}
          onRowClick={(r) => setSelected({ id: r.instanceId, mode: 'review' })}
          emptyMessage="No assessments are awaiting management attestation review."
          actions={(r) => <Button size="small" onClick={() => setSelected({ id: r.instanceId, mode: 'review' })}>Review attestation</Button>} />
      </DataCard>
      {selected && <AssessmentWorkspace key={`${selected.mode}-${selected.id}`} instanceId={selected.id} mode={selected.mode} writable={user?.screenAccess?.ASSESSMENTS === 'WRITE' || user?.role === 'TENANT_ADMIN'}
        onClose={() => setSelected(null)} onDone={() => { setSelected(null); qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Review decision recorded.'); }} />}
      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}
