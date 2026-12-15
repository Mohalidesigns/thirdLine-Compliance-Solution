import { useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Box, Button, IconButton, Tooltip, Snackbar, Chip, Dialog, DialogTitle, DialogContent, DialogActions, TextField, Alert } from '@mui/material';
import {
  SectionTable, KpiCards, FilterBar, FilterField, DataCard, StateBadge,
  PlusIcon, PencilSquareIcon, TrashIcon,
  ClipboardDocumentListIcon, ShieldCheckIcon, InboxArrowDownIcon,
} from 'shared';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import TemplateDialog from './TemplateDialog';
import TemplateAdoptionDialog from './TemplateAdoptionDialog';
import { useAuth } from '../../contexts/AuthContext';
import { canWrite } from '../../utils/rbac';

const statusTone = (s) => s || 'gray';

export default function TemplatesTab({ writable }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const { user } = useAuth();
  const canManageTemplates = canWrite(user, 'ASSESSMENTS');
  const [params, setParams] = useSearchParams();
  const page = parseInt(params.get('tpage') || '0', 10);
  const size = parseInt(params.get('tsize') || '25', 10);
  const search = params.get('tq') || '';
  const category = params.get('tcat') || 'All';
  const stateFilter = params.get('tstate') || 'All';

  const [edit, setEdit] = useState(null);
  const [adopting, setAdopting] = useState(null);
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
    queryKey: ['assessments', 'templates', { q: search, category, page, size }],
    queryFn: ({ signal }) => api.assessments.templates({ q: search, category: category === 'All' ? undefined : category,
      page, size }, { signal }),
    placeholderData: (prev) => prev,
  });

  const allRows = listQuery.data?.content || [];
  const total = listQuery.data?.totalElements || 0;
  const rows = stateFilter === 'All' ? allRows
    : allRows.filter((r) => (stateFilter === 'Active' ? (r.adopted && !r.pendingApproval)
      : stateFilter === 'Pending' ? (r.adopted && r.pendingApproval) : !r.adopted));

  const remove = useMutation({
    mutationFn: (id) => api.assessments.deleteTemplate(id),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Template deleted.'); },
    onError: (e) => setToast(e.message || 'Could not delete the template.'),
  });
  const completeAdoption = useMutation({
    mutationFn: (requestId) => api.assessments.completeAdoption(requestId),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Approved template is now active.'); },
    onError: (e) => setToast(e.message || 'Could not activate the approved template.'),
  });
  const adoptionTemplateQuery = useQuery({
    queryKey: ['assessments', 'adoption-template', String(adopting?.templateId || '')],
    queryFn: ({ signal }) => api.assessments.template(adopting.templateId, { signal }),
    enabled: !!adopting?.templateId,
  });
  const [adoptionPurpose, setAdoptionPurpose] = useState('');
  const [adoptionError, setAdoptionError] = useState('');
  const requestAdoption = useMutation({
    mutationFn: (data) => api.assessments.submitAdoption(data),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setAdopting(null); setAdoptionPurpose(''); setAdoptionError(''); setToast('CCO adoption approval requested.'); },
    onError: (e) => setAdoptionError(e.message || 'Could not request adoption approval.'),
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
    const active = rows.filter((r) => r.adopted && !r.pendingApproval).length;
    const available = rows.filter((r) => !r.adopted).length;
    const pending = rows.filter((r) => r.adopted && r.pendingApproval).length;
    return [
      { key: 'total', label: 'Templates', value: total, tone: 'purple', icon: <ClipboardDocumentListIcon size={16} /> },
      { key: 'available', label: 'Available', value: available, tone: 'blue', icon: <PencilSquareIcon size={16} /> },
      { key: 'pending', label: 'Pending approval', value: pending, tone: 'orange', icon: <InboxArrowDownIcon size={16} /> },
      { key: 'active', label: 'Active templates', value: active, tone: 'green', icon: <ShieldCheckIcon size={16} /> },
    ];
  }, [rows, total]);

  const columns = [
    {
      id: 'name', label: 'Template', minWidth: 260, truncate: true,
      render: (r) => (
        <Box>
          <Box component="span">{r.name}</Box>
          {r.adopted && !r.pendingApproval && <Chip size="small" color="success" label="Active" sx={{ ml: 1 }} />}
          {r.adopted && r.pendingApproval && <Chip size="small" color="warning" label="Pending approval" sx={{ ml: 1 }} />}
        </Box>
      ),
    },
    { id: 'category', label: 'Category', render: (r) => r.category || '—' },
    { id: 'framework', label: 'Framework', render: (r) => r.framework || '—' },
    { id: 'questionCount', label: 'Questions', render: (r) => r.questionCount ?? 0 },
    { id: 'status', label: 'Status', render: (r) => (r.adopted && !r.pendingApproval
      ? <StateBadge value="ACTIVE" label="Active" tone="green" />
      : r.adopted && r.pendingApproval
        ? <StateBadge value="PENDING" label="Pending approval" tone="orange" />
        : <StateBadge value="AVAILABLE" label="Available" tone="blue" />) },
  ];

  return (
    <Box>
      <KpiCards items={stats} columns={4} />

      <FilterBar
        search={{ value: search, onChange: (v) => setParam('tq', v), placeholder: 'Search templates…', minWidth: 300 }}
        filters={[
          { key: 'category', label: 'Category', value: category, onChange: (v) => setParam('tcat', v), options: categoryOptions, allLabel: 'All categories' },
          { key: 'state', label: 'Status', value: stateFilter, onChange: (v) => setParam('tstate', v), options: stateOptions, allLabel: 'All statuses' },
        ]}
        showClear={!!(search || category !== 'All' || stateFilter !== 'All')}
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
          onRowClick={(r) => navigate(`/assessments/templates/${r.templateId}`)}
          emptyMessage="No templates match the filters."
          actions={(r) => {
            const pendingAdoption = myAdoptions.some((a) => a.templateId === r.templateId && a.status === 'PENDING_CCO_APPROVAL');
            const latestForTemplate = myAdoptions.filter((a) => a.templateId === r.templateId
              && ['PENDING_CCO_APPROVAL', 'APPROVED', 'CHANGES_REQUESTED', 'REJECTED'].includes(a.status)).slice(0, 1);
            return (
            <>
              {canManageTemplates && <Tooltip title="Edit"><IconButton size="small" onClick={() => setEdit(r)}><PencilSquareIcon size={16} /></IconButton></Tooltip>}
              {canManageTemplates && !r.adopted && (
                <Tooltip title="Delete"><IconButton size="small" onClick={() => remove.mutate(r.templateId)}><TrashIcon size={16} /></IconButton></Tooltip>
              )}
              {!r.adopted && !templatesWithActiveAdoption.has(r.templateId) &&
                <Button size="small" disabled={pendingAdoption} onClick={() => { setAdopting(r); setAdoptionPurpose(''); setAdoptionError(''); }}>{pendingAdoption ? 'Awaiting CCO' : 'Adopt'}</Button>}
              {!r.adopted && latestForTemplate.map((a) => <Box key={a.requestId} sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
                  {a.status !== 'PENDING_CCO_APPROVAL' && <Chip size="small" label={a.status === 'APPROVED' ? 'CCO approved' : a.status === 'CHANGES_REQUESTED' ? 'Changes requested' : 'Rejected'} />}
                  {a.status === 'APPROVED' && <Button size="small" disabled={completeAdoption.isPending} onClick={() => completeAdoption.mutate(a.requestId)}>Activate</Button>}
                  {['CHANGES_REQUESTED', 'REJECTED'].includes(a.status) && <Button size="small" onClick={() => { setAdopting(r); setAdoptionPurpose(a.purpose || ''); setAdoptionError(''); }}>Resubmit</Button>}
                </Box>)}
              {r.adopted && r.pendingApproval && <Chip size="small" color="warning" label="Awaiting CCO" />}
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

      {adopting && (
        <TemplateAdoptionDialog
          key={`${adopting.templateId}-${adoptionTemplateQuery.dataUpdatedAt || 0}`}
          template={adoptionTemplateQuery.data}
          loading={adoptionTemplateQuery.isPending}
          purpose={adoptionPurpose}
          setPurpose={setAdoptionPurpose}
          error={adoptionError}
          busy={requestAdoption.isPending}
          onClose={() => setAdopting(null)}
          onSubmit={(data) => requestAdoption.mutate(data)}
        />
      )}

      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}

const stateOptions = [
  { value: 'Available', label: 'Available' },
  { value: 'Active', label: 'Active' },
  { value: 'Pending', label: 'Pending approval' },
];
