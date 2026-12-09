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

const statusTone = (s) => s || 'gray';

export default function TemplatesTab({ writable }) {
  const qc = useQueryClient();
  const [params, setParams] = useSearchParams();
  const page = parseInt(params.get('tpage') || '0', 10);
  const size = parseInt(params.get('tsize') || '25', 10);
  const search = params.get('tq') || '';
  const category = params.get('tcat') || 'All';
  const status = params.get('tstatus') || 'All';

  const [edit, setEdit] = useState(null);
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
    queryKey: ['assessments', 'templates', { q: search, category, status, page, size }],
    queryFn: ({ signal }) => api.assessments.templates({
      q: search, category: category === 'All' ? undefined : category,
      status: status === 'All' ? undefined : status, page, size,
    }, { signal }),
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

  const categories = categoriesQuery.data || [];
  const categoryOptions = useMemo(() => categories.map((c) => ({ value: c, label: c })), [categories]);

  const stats = useMemo(() => {
    const draft = rows.filter((r) => r.status === 'DRAFT').length;
    const approved = rows.filter((r) => r.status === 'APPROVED').length;
    const pending = rows.filter((r) => r.status === 'PENDING_APPROVAL').length;
    return [
      { key: 'total', label: 'Templates', value: total, tone: 'purple', icon: <ClipboardDocumentListIcon size={16} /> },
      { key: 'draft', label: 'Draft', value: draft, tone: 'amber', icon: <PencilSquareIcon size={16} /> },
      { key: 'pending', label: 'Pending approval', value: pending, tone: 'orange', icon: <InboxArrowDownIcon size={16} /> },
      { key: 'approved', label: 'Approved', value: approved, tone: 'green', icon: <ShieldCheckIcon size={16} /> },
    ];
  }, [rows, total]);

  const columns = [
    {
      id: 'name', label: 'Template', minWidth: 260, truncate: true,
      render: (r) => (
        <Box>
          <Box component="span">{r.name}</Box>
          {r.source === 'BUNDLED' && <Chip size="small" label="Bundled" sx={{ ml: 1 }} />}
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

      <DataCard title="Assessment Templates" subtitle={`${total} template${total === 1 ? '' : 's'}`}>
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
          onRowClick={writable ? (r) => setEdit(r) : undefined}
          emptyMessage="No templates match the filters."
          actions={writable ? (r) => (
            <>
              <Tooltip title="Edit"><IconButton size="small" onClick={() => setEdit(r)}><PencilSquareIcon size={16} /></IconButton></Tooltip>
              <Tooltip title="Copy"><IconButton size="small" onClick={() => copy.mutate(r.templateId)}><DocumentCheckIcon size={16} /></IconButton></Tooltip>
              {r.status !== 'APPROVED' && (
                <Tooltip title="Delete"><IconButton size="small" onClick={() => remove.mutate(r.templateId)}><TrashIcon size={16} /></IconButton></Tooltip>
              )}
            </>
          ) : undefined}
        />
      </DataCard>

      {edit && (
        <TemplateDialog
          key={edit.templateId || 'new'}
          template={edit}
          writable={writable}
          onClose={() => setEdit(null)}
          onSaved={() => { setEdit(null); qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Template saved.'); }}
        />
      )}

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
