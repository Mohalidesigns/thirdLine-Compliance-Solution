import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Box, Button, IconButton, Tooltip, Snackbar, Chip } from '@mui/material';
import {
  SectionTable, KpiCards, FilterBar, FilterField, DataCard, StateBadge,
  PlusIcon, PencilSquareIcon, DocumentCheckIcon, TrashIcon,
  ClipboardDocumentListIcon, ShieldCheckIcon, InboxArrowDownIcon,
} from 'shared';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import TemplateDialog from './TemplateDialog';
import TemplateViewDialog from './TemplateViewDialog';
import { useAuth } from '../../contexts/AuthContext';
import { canWrite } from '../../utils/rbac';

const statusTone = (s) => s || 'gray';

export default function TemplatesTab({ writable }) {
  const qc = useQueryClient();
  const { user } = useAuth();
  const canManageTemplates = canWrite(user, 'ASSESSMENTS');
  const [params, setParams] = useSearchParams();
  const page = parseInt(params.get('tpage') || '0', 10);
  const size = parseInt(params.get('tsize') || '25', 10);
  const search = params.get('tq') || '';
  const category = params.get('tcat') || 'All';
  const status = params.get('tstatus') || 'All';
  const sourceStatus = status;

  const [edit, setEdit] = useState(null);
  const [view, setView] = useState(null);
  const [toast, setToast] = useState('');

  const setParam = (key, value) => {
    const next = new URLSearchParams(params);
    if (value === '' || value == null || value === 'All') next.delete(key);
    else next.set(key, value);
    if (key !== 'tpage') next.delete('tpage');
    setParams(next, { replace: true });
  };

  const categoriesQuery = useQuery({
    queryKey: ['assessments', 'templateCategories'],
    queryFn: ({ signal }) => api.assessments.templateCategories({ signal }),
  });

  const listQuery = useQuery({
    queryKey: ['assessments', 'templates', { q: search, category, status: sourceStatus, page, size }],
    queryFn: ({ signal }) => api.assessments.templates({ q: search, category: category === 'All' ? undefined : category,
      status: sourceStatus === 'All' ? undefined : sourceStatus, page, size }, { signal }),
    placeholderData: (prev) => prev,
  });

  const rows = listQuery.data?.content || [];
  const total = listQuery.data?.totalElements || 0;

  const copy = useMutation({
    mutationFn: (id) => api.assessments.copyTemplate(id),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Template copied to a new draft.'); },
  });
  const remove = useMutation({
    mutationFn: (id) => api.assessments.deleteTemplate(id),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Template deleted.'); },
    onError: (e) => setToast(e.message || 'Could not delete the template.'),
  });
  const requestAdoption = useMutation({
    mutationFn: (data) => api.assessments.submitAdoption(data),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('CCO adoption approval requested.'); },
    onError: (e) => setToast(e.message || 'Could not request adoption approval.'),
  });
  const completeAdoption = useMutation({
    mutationFn: (requestId) => api.assessments.completeAdoption(requestId),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Approved template is now active.'); },
    onError: (e) => setToast(e.message || 'Could not activate the approved template.'),
  });
  const adoptionQueue = useQuery({
    queryKey: ['assessments', 'adoptions', 'mine'],
    queryFn: ({ signal }) => api.assessments.adoptions({ size: 200 }, { signal }),
    enabled: !!user?.userId,
  });
  const adoptionRows = adoptionQueue.data?.content || adoptionQueue.data || [];
  const myAdoptions = adoptionRows.filter((a) => a.requestedByUserId === user?.userId);
  const templatesWithActiveAdoption = new Set(adoptionRows.filter((a) => ['PENDING_CCO_APPROVAL', 'APPROVED', 'ADOPTED'].includes(a.status)
    || a.adoptedTemplateId != null).map((a) => a.templateId));

  const categories = categoriesQuery.data || [];
  const categoryOptions = useMemo(() => categories.map((c) => ({ value: c, label: c })), [categories]);

  const stats = useMemo(() => {
    const draft = rows.filter((r) => r.status === 'DRAFT').length;
    const approved = rows.filter((r) => r.status === 'APPROVED').length;
    const pending = myAdoptions.filter((a) => a.status === 'PENDING_CCO_APPROVAL').length;
    return [
      { key: 'total', label: 'Templates', value: total, tone: 'purple', icon: <ClipboardDocumentListIcon size={16} /> },
      { key: 'draft', label: 'Draft', value: draft, tone: 'amber', icon: <PencilSquareIcon size={16} /> },
      { key: 'pending', label: 'Pending approval', value: pending, tone: 'orange', icon: <InboxArrowDownIcon size={16} /> },
      { key: 'approved', label: 'Approved templates', value: approved, tone: 'green', icon: <ShieldCheckIcon size={16} /> },
    ];
  }, [rows, total, myAdoptions]);

  const columns = [
    {
      id: 'name', label: 'Template', minWidth: 260, truncate: true,
      render: (r) => (
        <Box>
          <Box component="span">{r.name}</Box>
          {r.adopted && <Chip size="small" color="success" label="Active" sx={{ ml: 1 }} />}
        </Box>
      ),
    },
    { id: 'category', label: 'Category', render: (r) => r.category || '—' },
    { id: 'framework', label: 'Framework', render: (r) => r.framework || '—' },
    { id: 'questionCount', label: 'Questions', render: (r) => r.questionCount ?? 0 },
    { id: 'status', label: 'Status', render: (r) => <StateBadge value={r.status} label={statusLabel(r.status)} tone={statusTone(r.status)} /> },
  ];

  return (
    <Box>
      <KpiCards items={stats} columns={4} />

      <FilterBar
        search={{ value: search, onChange: (v) => setParam('tq', v), placeholder: 'Search templates…', minWidth: 300 }}
        filters={[
          { key: 'category', label: 'Category', value: category, onChange: (v) => setParam('tcat', v), options: categoryOptions, allLabel: 'All categories' },
          { key: 'status', label: 'Status', value: status, onChange: (v) => setParam('tstatus', v), options: statusOptions, allLabel: 'All statuses' },
        ]}
        showClear={!!(search || category !== 'All' || status !== 'All')}
        onClear={() => setParams(new URLSearchParams(), { replace: true })}
      >
        {writable && (
          <FilterField label=" ">
            <Button variant="contained" startIcon={<PlusIcon size={16} />} sx={{ height: 40 }}
              onClick={() => setEdit({})}>
              New template
            </Button>
          </FilterField>
        )}
      </FilterBar>

      <DataCard title="Template Library" subtitle={`${total} template${total === 1 ? '' : 's'} · approved templates need CCO adoption approval before use`}>
        <SectionTable
          columns={columns}
          rows={rows}
          total={total}
          page={page}
          size={size}
          loading={listQuery.isPending}
          error={listQuery.error}
          rowKey={(r) => r.templateId}
          onPage={(p) => setParam('tpage', String(p))}
          onSize={(s) => setParam('tsize', String(s))}
          onRowClick={(r) => setView(r)}
          emptyMessage="No templates match the filters."
          actions={(r) => {
            const pending = myAdoptions.some((a) => a.templateId === r.templateId && a.status === 'PENDING_CCO_APPROVAL');
            const latestForTemplate = myAdoptions.filter((a) => a.templateId === r.templateId
              && ['PENDING_CCO_APPROVAL', 'APPROVED', 'CHANGES_REQUESTED', 'REJECTED'].includes(a.status)).slice(0, 1);
            return (
            <>
              {canManageTemplates && r.status !== 'APPROVED' && <Tooltip title="Edit"><IconButton size="small" onClick={() => setEdit(r)}><PencilSquareIcon size={16} /></IconButton></Tooltip>}
              {canManageTemplates && <Tooltip title="Copy"><IconButton size="small" onClick={() => copy.mutate(r.templateId)}><DocumentCheckIcon size={16} /></IconButton></Tooltip>}
              {canManageTemplates && !r.adopted && r.status !== 'APPROVED' && (
                <Tooltip title="Delete"><IconButton size="small" onClick={() => remove.mutate(r.templateId)}><TrashIcon size={16} /></IconButton></Tooltip>
              )}
              {!r.adopted && !templatesWithActiveAdoption.has(r.templateId) &&
                <Button size="small" disabled={requestAdoption.isPending || pending} onClick={() => requestAdoption.mutate({ templateId: r.templateId,
                  purpose: 'Adopt assessment template', configuration: {} })}>{pending ? 'Awaiting CCO' : 'Request CCO approval'}</Button>}
              {latestForTemplate.map((a) => <Box key={a.requestId} sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
                  {a.status !== 'PENDING_CCO_APPROVAL' && <Chip size="small" label={a.status === 'APPROVED' ? 'CCO approved' : a.status === 'CHANGES_REQUESTED' ? 'Changes requested' : 'Rejected'} />}
                  {a.status === 'APPROVED' && <Button size="small" disabled={completeAdoption.isPending} onClick={() => completeAdoption.mutate(a.requestId)}>Activate</Button>}
                  {['CHANGES_REQUESTED', 'REJECTED'].includes(a.status) && <Button size="small" onClick={() => requestAdoption.mutate({ templateId: r.templateId,
                    purpose: 'Resubmitted template adoption', configuration: {} })}>Resubmit</Button>}
                </Box>)}
            </>
            );
          }}
        />
      </DataCard>

      {edit && writable && (
        <TemplateDialog
          key={edit.templateId || 'new'}
          template={edit}
          writable={writable}
          onClose={() => setEdit(null)}
          onSaved={() => { setEdit(null); qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Template saved.'); }}
        />
      )}

      {view && <TemplateViewDialog template={view} onClose={() => setView(null)} />}

      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}

const statusOptions = [
  { value: 'DRAFT', label: 'Draft' },
  { value: 'PENDING_APPROVAL', label: 'Pending approval' },
  { value: 'APPROVED', label: 'Approved' },
];

export function statusLabel(status) {
  return { DRAFT: 'Draft', PENDING_APPROVAL: 'Pending approval', APPROVED: 'Approved', ARCHIVED: 'Archived' }[status] || status;
}
