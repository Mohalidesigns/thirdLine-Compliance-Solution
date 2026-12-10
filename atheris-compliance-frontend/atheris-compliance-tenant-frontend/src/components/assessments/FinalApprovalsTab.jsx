import { useState } from 'react';
import { Box, Button, Snackbar } from '@mui/material';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { DataCard, SectionTable, StateBadge } from 'shared';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import AssessmentWorkspace from './AssessmentWorkspace';

export default function FinalApprovalsTab() {
  const qc = useQueryClient();
  const { user } = useAuth();
  const cco = user?.role === 'CCO' || user?.role === 'TENANT_ADMIN';
  const [selected, setSelected] = useState(null);
  const [toast, setToast] = useState('');
  const query = useQuery({
    queryKey: ['assessments', 'final-approval-queue'],
    queryFn: ({ signal }) => api.assessments.instances({ status: 'PENDING_FINAL_APPROVAL', size: 200 }, { signal }),
    enabled: cco,
  });
  const rows = query.data?.content || [];
  const columns = [
    { id: 'reference', label: 'Assessment', render: (r) => r.reference || `Assessment ${r.instanceId}` },
    { id: 'campaignName', label: 'Campaign', render: (r) => r.campaignName || '—' },
    { id: 'respondentName', label: 'Respondent', render: (r) => r.respondentName || '—' },
    { id: 'complianceStatus', label: 'Recommended result', render: (r) => r.complianceStatus || '—' },
    { id: 'score', label: 'Score', render: (r) => r.score == null ? '—' : `${r.score}%` },
  ];
  if (!cco) return <DataCard title="Final approvals"><Box sx={{ p: 2 }}>Final approval actions are available to the CCO.</Box></DataCard>;
  return (
    <Box>
      <DataCard title="Final Approval Queue" subtitle="Approve and finalise reviewed assessments, or return them for further review or rework.">
        <SectionTable columns={columns} rows={rows} total={query.data?.totalElements || 0} page={0} size={200}
          loading={query.isPending} error={query.error} rowKey={(r) => r.instanceId}
          onRowClick={(r) => setSelected(r.instanceId)} emptyMessage="No assessments await final approval."
          actions={(r) => <Button size="small" onClick={() => setSelected(r.instanceId)}>Review</Button>} />
      </DataCard>
      {selected && <AssessmentWorkspace key={`final-${selected}`} instanceId={selected} mode="final" writable={false}
        onClose={() => setSelected(null)} onDone={() => { setSelected(null); qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Final decision recorded.'); }} />}
      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}
