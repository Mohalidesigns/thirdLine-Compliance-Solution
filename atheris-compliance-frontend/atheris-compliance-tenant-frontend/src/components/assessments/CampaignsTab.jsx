import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Box, Button, IconButton, Tooltip, Snackbar, Chip } from '@mui/material';
import {
  SectionTable, KpiCards, FilterBar, FilterField, DataCard, StateBadge,
  PlusIcon, PencilSquareIcon, ArrowUpTrayIcon, ClipboardDocumentListIcon,
  CheckCircleIcon, ClockIcon, QueueListIcon,
} from 'shared';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import { canWrite } from '../../utils/rbac';
import CampaignDialog from './CampaignDialog';

const STATUSES = [
  { value: 'DRAFT', label: 'Draft' },
  { value: 'PENDING_CCO_APPROVAL', label: 'Pending approval' },
  { value: 'APPROVED', label: 'Approved' },
  { value: 'LAUNCHED', label: 'Launched' },
  { value: 'CHANGES_REQUESTED', label: 'Changes requested' },
  { value: 'REJECTED', label: 'Rejected' },
];

export function campaignStatusLabel(s) {
  return STATUSES.find((x) => x.value === s)?.label || s;
}

export default function CampaignsTab() {
  const qc = useQueryClient();
  const { user } = useAuth();
  const writable = canWrite(user, 'ASSESSMENTS');
  const [params, setParams] = useSearchParams();
  const page = parseInt(params.get('cpage') || '0', 10);
  const size = parseInt(params.get('csize') || '25', 10);
  const search = params.get('cq') || '';
  const status = params.get('cstatus') || 'All';
  const [edit, setEdit] = useState(null);
  const [toast, setToast] = useState('');

  const setParam = (key, value) => {
    const next = new URLSearchParams(params);
    if (value === '' || value == null || value === 'All') next.delete(key);
    else next.set(key, value);
    if (key !== 'cpage') next.delete('cpage');
    setParams(next, { replace: true });
  };

  const listQuery = useQuery({
    queryKey: ['assessments', 'campaigns', { q: search, status, page, size }],
    queryFn: ({ signal }) => api.assessments.campaigns({
      q: search, status: status === 'All' ? undefined : status, page, size,
    }, { signal }),
    placeholderData: (prev) => prev,
  });
  const rows = listQuery.data?.content || [];
  const total = listQuery.data?.totalElements || 0;

  const submit = useMutation({
    mutationFn: (id) => api.assessments.submitCampaign(id),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Campaign submitted to the CCO.'); },
    onError: (e) => setToast(e.message || 'Could not submit.'),
  });
  const launch = useMutation({
    mutationFn: (id) => api.assessments.launchCampaign(id),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Campaign launched — instances generated.'); },
    onError: (e) => setToast(e.message || 'Could not launch.'),
  });

  const stats = useMemo(() => [
    { key: 'total', label: 'Campaigns', value: total, tone: 'purple', icon: <ClipboardDocumentListIcon size={16} /> },
    { key: 'pending', label: 'Pending approval', value: rows.filter((r) => r.status === 'PENDING_CCO_APPROVAL').length, tone: 'orange', icon: <ClockIcon size={16} /> },
    { key: 'approved', label: 'Approved', value: rows.filter((r) => r.status === 'APPROVED').length, tone: 'green', icon: <CheckCircleIcon size={16} /> },
    { key: 'launched', label: 'Launched', value: rows.filter((r) => r.status === 'LAUNCHED').length, tone: 'blue', icon: <QueueListIcon size={16} /> },
  ], [rows, total]);

  const columns = [
    { id: 'name', label: 'Campaign', minWidth: 240, truncate: true, render: (r) => <Box>{r.name}{r.reference && <Chip size="small" label={r.reference} sx={{ ml: 1 }} />}</Box> },
    { id: 'templateName', label: 'Template', truncate: true, render: (r) => r.templateName || '—' },
    { id: 'assessmentPeriod', label: 'Period', render: (r) => r.assessmentPeriod || '—' },
    { id: 'instanceCount', label: 'Instances', render: (r) => r.instanceCount ?? 0 },
    { id: 'status', label: 'Status', render: (r) => <StateBadge value={r.status} label={campaignStatusLabel(r.status)} /> },
  ];

  return (
    <Box>
      <KpiCards items={stats} columns={4} />
      <FilterBar
        search={{ value: search, onChange: (v) => setParam('cq', v), placeholder: 'Search campaigns…', minWidth: 300 }}
        filters={[{ key: 'status', label: 'Status', value: status, onChange: (v) => setParam('cstatus', v), options: STATUSES, allLabel: 'All statuses' }]}
        showClear={!!(search || status !== 'All')}
        onClear={() => setParams(new URLSearchParams(), { replace: true })}
      >
        {writable && (
          <FilterField label=" ">
            <Button variant="contained" startIcon={<PlusIcon size={16} />} sx={{ height: 40 }} onClick={() => setEdit({})}>
              Create campaign
            </Button>
          </FilterField>
        )}
      </FilterBar>

      <DataCard title="Assessment Campaigns" subtitle={`${total} campaign${total === 1 ? '' : 's'}`}>
        <SectionTable
          columns={columns}
          rows={rows}
          total={total}
          page={page}
          size={size}
          loading={listQuery.isPending}
          error={listQuery.error}
          rowKey={(r) => r.campaignId}
          onPage={(p) => setParam('cpage', String(p))}
          onSize={(s) => setParam('csize', String(s))}
          onRowClick={writable ? (r) => setEdit(r) : undefined}
          emptyMessage="No campaigns yet."
          actions={writable ? (r) => (
            <>
              <Tooltip title="Edit"><IconButton size="small" onClick={() => setEdit(r)}><PencilSquareIcon size={16} /></IconButton></Tooltip>
              {['DRAFT', 'CHANGES_REQUESTED'].includes(r.status) && (
                <Tooltip title="Submit for approval"><IconButton size="small" onClick={() => submit.mutate(r.campaignId)}><ArrowUpTrayIcon size={16} /></IconButton></Tooltip>
              )}
              {r.status === 'APPROVED' && (
                <Tooltip title="Launch"><IconButton size="small" onClick={() => launch.mutate(r.campaignId)}><CheckCircleIcon size={16} /></IconButton></Tooltip>
              )}
            </>
          ) : undefined}
        />
      </DataCard>

      {edit && (
        <CampaignDialog
          key={edit.campaignId || 'new'}
          campaign={edit}
          onClose={() => setEdit(null)}
          onSaved={() => { setEdit(null); qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Campaign saved.'); }}
        />
      )}
      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}
