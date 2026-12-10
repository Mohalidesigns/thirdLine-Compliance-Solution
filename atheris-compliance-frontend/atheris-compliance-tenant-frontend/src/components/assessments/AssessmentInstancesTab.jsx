import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Box, Button, Snackbar, Chip, CircularProgress } from '@mui/material';
import {
  SectionTable, KpiCards, FilterBar, DataCard, StateBadge,
  ClipboardDocumentCheckIcon, ClockIcon, CheckCircleIcon, UserCircleIcon,
} from 'shared';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import { canWrite } from '../../utils/rbac';
import AssessmentWorkspace from './AssessmentWorkspace';

const STATUSES = [
  { value: 'PENDING', label: 'Pending' },
  { value: 'IN_PROGRESS', label: 'In progress' },
  { value: 'SUBMITTED', label: 'Submitted' },
  { value: 'NEEDS_ATTESTATION', label: 'Needs attestation' },
  { value: 'RETURNED_FOR_REWORK', label: 'Returned for rework' },
  { value: 'CLARIFICATION_REQUESTED', label: 'Clarification requested' },
  { value: 'RESUBMITTED', label: 'Resubmitted' },
  { value: 'UNDER_REVIEW', label: 'Under review' },
  { value: 'PENDING_FINAL_APPROVAL', label: 'Pending final approval' },
  { value: 'FINALISED', label: 'Finalised' },
  { value: 'REJECTED', label: 'Rejected' },
];

export function instanceStatusLabel(s) { return STATUSES.find((x) => x.value === s)?.label || String(s || '').replaceAll('_', ' '); }
export function complianceTone(s) {
  return { COMPLIANT: 'green', PARTIALLY_COMPLIANT: 'amber', NON_COMPLIANT: 'red', NOT_ASSESSED: 'gray' }[s] || 'gray';
}

export default function AssessmentInstancesTab() {
  const { user } = useAuth();
  const writable = canWrite(user, 'ASSESSMENTS');
  const [params, setParams] = useSearchParams();
  const page = parseInt(params.get('ipage') || '0', 10);
  const size = parseInt(params.get('isize') || '25', 10);
  const search = params.get('iq') || '';
  const status = params.get('istatus') || 'All';
  const mine = params.get('imine') === '1';
  const [open, setOpen] = useState(null);
  const [toast, setToast] = useState('');

  const setParam = (key, value) => {
    const next = new URLSearchParams(params);
    if (value === '' || value == null || value === 'All') next.delete(key);
    else next.set(key, value);
    if (key !== 'ipage') next.delete('ipage');
    setParams(next, { replace: true });
  };

  const listQuery = useQuery({
    queryKey: ['assessments', 'instances', { q: search, status, mine, page, size }],
    queryFn: ({ signal }) => api.assessments.instances({
      q: search, status: status === 'All' ? undefined : status, mine: mine || undefined, page, size,
    }, { signal }),
    placeholderData: (prev) => prev,
  });
  const rows = listQuery.data?.content || [];
  const total = listQuery.data?.totalElements || 0;

  const stats = useMemo(() => [
    { key: 'total', label: 'Instances', value: total, tone: 'blue', icon: <ClipboardDocumentCheckIcon size={16} /> },
    { key: 'progress', label: 'In progress', value: rows.filter((r) => ['PENDING', 'IN_PROGRESS', 'NEEDS_ATTESTATION'].includes(r.status)).length, tone: 'amber', icon: <ClockIcon size={16} /> },
    { key: 'submitted', label: 'Awaiting review', value: rows.filter((r) => ['SUBMITTED', 'RESUBMITTED', 'UNDER_REVIEW'].includes(r.status)).length, tone: 'green', icon: <CheckCircleIcon size={16} /> },
    { key: 'mine', label: 'Assigned to me', value: rows.filter((r) => r.respondentUserId === user?.userId).length, tone: 'purple', icon: <UserCircleIcon size={16} /> },
  ], [rows, total, user]);

  const columns = [
    { id: 'reference', label: 'Assessment', minWidth: 200, render: (r) => <Box>{r.reference || r.instanceId}{r.campaignName && <Box component="span" sx={{ color: 'text.secondary' }}> · {r.campaignName}</Box>}</Box> },
    { id: 'respondentName', label: 'Respondent', render: (r) => r.respondentName || '—' },
    { id: 'completionPct', label: 'Progress', render: (r) => `${r.completionPct != null ? Math.round(r.completionPct) : 0}%${r.totalQuestions != null ? ` (${r.answeredQuestions}/${r.totalQuestions})` : ''}` },
    { id: 'complianceStatus', label: 'Result', render: (r) => r.complianceStatus ? <StateBadge value={r.complianceStatus} tone={complianceTone(r.complianceStatus)} label={r.complianceStatus.replace('_', ' ')} /> : (r.score != null ? `Score ${r.score}` : '—') },
    { id: 'status', label: 'Status', render: (r) => <StateBadge value={r.status} label={instanceStatusLabel(r.status)} /> },
  ];

  return (
    <Box>
      <KpiCards items={stats} columns={4} />
      <FilterBar
        search={{ value: search, onChange: (v) => setParam('iq', v), placeholder: 'Search assessments…', minWidth: 280 }}
        filters={[{ key: 'status', label: 'Status', value: status, onChange: (v) => setParam('istatus', v), options: STATUSES, allLabel: 'All statuses' }]}
        showClear={!!(search || status !== 'All' || mine)}
        onClear={() => setParams(new URLSearchParams(), { replace: true })}
      >
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
          <Chip label="Assigned to me" color={mine ? 'primary' : 'default'} variant={mine ? 'filled' : 'outlined'}
            onClick={() => setParam('imine', mine ? '' : '1')} />
        </Box>
      </FilterBar>

      <DataCard title="Assessment Instances" subtitle="Each row is an individual assessment generated from a launched campaign. Open an in-progress instance to continue responding.">
        <SectionTable
          columns={columns}
          rows={rows}
          total={total}
          page={page}
          size={size}
          loading={listQuery.isPending}
          error={listQuery.error}
          rowKey={(r) => r.instanceId}
          onPage={(p) => setParam('ipage', String(p))}
          onSize={(s) => setParam('isize', String(s))}
          onRowClick={(r) => setOpen(r.instanceId)}
          emptyMessage="No assessments assigned yet."
        />
      </DataCard>

      {open && (
        <AssessmentWorkspace
          instanceId={open}
          writable={writable}
          onClose={() => setOpen(null)}
          onDone={() => { setOpen(null); listQuery.refetch(); setToast('Assessment saved.'); }}
        />
      )}
      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}
