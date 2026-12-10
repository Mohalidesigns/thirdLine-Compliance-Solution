import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Box, Button, Chip, IconButton, Tooltip, Snackbar, Alert,
} from '@mui/material';
import {
  SectionTable, KpiCards, FilterBar, FilterField, DataCard,
  StateBadge, PlusIcon, PencilSquareIcon, DocumentTextIcon, ExclamationTriangleIcon,
  ShieldCheckIcon, Squares2x2Icon, MagnifyingGlassIcon,
} from 'shared';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import QuestionDialog from './QuestionDialog';

const RESPONSE_TYPES = [
  { value: 'YES_NO', label: 'Yes / No' },
  { value: 'YES_NO_PARTIAL', label: 'Yes / No / Partially' },
  { value: 'MULTIPLE_CHOICE', label: 'Multiple choice' },
  { value: 'SINGLE_CHOICE', label: 'Single choice' },
  { value: 'FREE_TEXT', label: 'Free text' },
  { value: 'NUMERIC', label: 'Numeric' },
  { value: 'DATE', label: 'Date' },
  { value: 'EVIDENCE_ONLY', label: 'Evidence only' },
];

export const responseTypeLabel = (value) =>
  RESPONSE_TYPES.find((t) => t.value === value)?.label || value;

export default function QuestionBankTab({ writable }) {
  const qc = useQueryClient();
  const [params, setParams] = useSearchParams();
  const page = parseInt(params.get('qpage') || '0', 10);
  const size = parseInt(params.get('qsize') || '25', 10);
  const search = params.get('qq') || '';
  const themeFilter = params.get('qtheme') || 'All';
  const typeFilter = params.get('qtype') || 'All';
  const statusFilter = params.get('qstatus') || 'All';

  const [edit, setEdit] = useState(null);
  const [toast, setToast] = useState('');

  const setParam = (key, value) => {
    const next = new URLSearchParams(params);
    if (value === '' || value == null || value === 'All') next.delete(key);
    else next.set(key, value);
    if (key !== 'qpage') next.delete('qpage');
    setParams(next, { replace: true });
  };

  const themesQuery = useQuery({
    queryKey: ['assessments', 'themes'],
    queryFn: ({ signal }) => api.assessments.themes(false, { signal }),
  });

  const listQuery = useQuery({
    queryKey: ['assessments', 'questions', { q: search, themeId: themeFilter, responseType: typeFilter, status: statusFilter, page, size }],
    queryFn: ({ signal }) => api.assessments.questions({
      q: search, themeId: themeFilter === 'All' ? undefined : themeFilter,
      responseType: typeFilter === 'All' ? undefined : typeFilter,
      status: statusFilter === 'All' ? undefined : statusFilter, page, size,
    }, { signal }),
    placeholderData: (prev) => prev,
  });

  const rows = listQuery.data?.content || [];
  const total = listQuery.data?.totalElements || 0;

  const archive = useMutation({
    mutationFn: (id) => api.assessments.archiveQuestion(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['assessments'] });
      setToast('Question archived.');
    },
  });

  const themes = themesQuery.data || [];
  const themeOptions = useMemo(
    () => themes.map((t) => ({ value: String(t.themeId), label: t.name })),
    [themes],
  );

  const stats = useMemo(() => {
    const active = rows.filter((r) => r.status === 'Active').length;
    const mandatory = rows.filter((r) => r.isMandatory).length;
    const evidence = rows.filter((r) => r.evidenceRequired).length;
    return [
      { key: 'total', label: 'Questions', value: total, tone: 'blue', icon: <DocumentTextIcon size={16} /> },
      { key: 'themes', label: 'Themes', value: themes.length, tone: 'teal', icon: <Squares2x2Icon size={16} /> },
      { key: 'onpage', label: 'Active (page)', value: active, tone: 'green', icon: <ShieldCheckIcon size={16} /> },
      { key: 'evidence', label: 'Evidence required (page)', value: evidence, tone: 'amber', icon: <ExclamationTriangleIcon size={16} /> },
    ];
  }, [rows, total, themes.length]);

  const columns = [
    {
      id: 'text', label: 'Question', minWidth: 320, truncate: true, maxWidth: 520,
      render: (r) => <Box component="span" sx={{ color: 'inherit' }}>{r.text}</Box>,
    },
    { id: 'themeName', label: 'Theme', render: (r) => r.themeName || '—' },
    { id: 'responseType', label: 'Response type', render: (r) => responseTypeLabel(r.responseType) },
    {
      id: 'flags', label: 'Requirements',
      render: (r) => (
        <Box sx={{ display: 'flex', gap: 0.5, flexWrap: 'wrap' }}>
          {r.isMandatory && <Chip size="small" label="Mandatory" />}
          {r.evidenceRequired && <Chip size="small" color="warning" label="Evidence" />}
        </Box>
      ),
    },
    { id: 'status', label: 'Status', render: (r) => <StateBadge value={r.status} /> },
  ];

  const canEdit = writable;

  return (
    <Box>
      <KpiCards items={stats} columns={4} />

      <FilterBar
        search={{ value: search, onChange: (v) => setParam('qq', v), placeholder: 'Search question text or code…', minWidth: 300 }}
        filters={[
          { key: 'theme', label: 'Theme', value: themeFilter, onChange: (v) => setParam('qtheme', v), options: themeOptions, allLabel: 'All themes' },
          { key: 'type', label: 'Response type', value: typeFilter, onChange: (v) => setParam('qtype', v), options: RESPONSE_TYPES, allLabel: 'All types' },
          { key: 'status', label: 'Status', value: statusFilter, onChange: (v) => setParam('qstatus', v), options: [{ value: 'Active', label: 'Active' }, { value: 'Archived', label: 'Archived' }], allLabel: 'All statuses' },
        ]}
        showClear={!!(search || themeFilter !== 'All' || typeFilter !== 'All' || statusFilter !== 'All')}
        onClear={() => {
          const next = new URLSearchParams();
          setParams(next, { replace: true });
        }}
      >
        {canEdit && (
          <FilterField label=" ">
            <Box sx={{ display: 'flex', gap: 1 }}>
              <Button variant="outlined" startIcon={<MagnifyingGlassIcon size={16} />} sx={{ height: 40 }}
                onClick={() => setParam('qsearch', search ? '' : '1')}>{params.get('qsearch') === '1' ? 'Hide search' : 'Search questions'}</Button>
              <Button variant="contained" startIcon={<PlusIcon size={16} />} sx={{ height: 40 }}
                onClick={() => setEdit({})}>New question</Button>
            </Box>
          </FilterField>
        )}
      </FilterBar>

      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', px: 1, py: 1 }}>
        <Box component="h2" sx={{ m: 0, fontSize: '1.1rem', fontWeight: 600 }}>Questionnaire</Box>
        <Chip size="small" label={`${total} questions`} />
      </Box>
      <Box sx={{ bgcolor: 'background.paper', borderRadius: 2, overflow: 'hidden' }}>
        <SectionTable
          columns={columns}
          rows={rows}
          total={total}
          page={page}
          size={size}
          loading={listQuery.isPending}
          error={listQuery.error}
          rowKey={(r) => r.questionId}
          onPage={(p) => setParam('qpage', String(p))}
          onSize={(s) => setParam('qsize', String(s))}
          onRowClick={canEdit ? (r) => setEdit(r) : undefined}
          emptyMessage="No questions match the filters."
          actions={canEdit ? (r) => (
            <>
              <Tooltip title="Edit">
                <IconButton size="small" onClick={() => setEdit(r)}><PencilSquareIcon size={16} /></IconButton>
              </Tooltip>
              {r.status !== 'Archived' && (
                <Tooltip title="Archive">
                  <IconButton size="small" onClick={() => archive.mutate(r.questionId)}>
                    <ExclamationTriangleIcon size={16} />
                  </IconButton>
                </Tooltip>
              )}
            </>
          ) : undefined}
        />
      </Box>

      {edit && (
        <QuestionDialog
          key={edit.questionId || 'new'}
          question={edit}
          themes={themes}
          writable={writable}
          onClose={() => setEdit(null)}
          onSaved={() => { setEdit(null); qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Question saved.'); }}
        />
      )}

      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}
