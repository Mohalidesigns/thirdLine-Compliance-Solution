import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Box, Button, Chip, Typography } from '@mui/material';
import {
  SectionTable, PageHeader, KpiCards, FilterBar, StateBadge,
  PlusIcon, ScaleIcon, ShieldCheckIcon, ClipboardDocumentListIcon, DocumentTextIcon, Cog6ToothIcon,
} from 'shared';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { canWrite } from '../utils/rbac';
import CreateSourceDialog from '../components/sources/CreateSourceDialog';

const KIND_LABEL = {
  REGULATION: 'Act',
  STANDARD: 'Standard',
  INTERNAL_POLICY: 'Internal Policy',
  PROCESS: 'Process',
};

const KIND_TONE = {
  REGULATION: 'blue',
  STANDARD: 'teal',
  INTERNAL_POLICY: 'amber',
  PROCESS: 'purple',
};

const KIND_OPTIONS = Object.entries(KIND_LABEL).map(([value, label]) => ({ value, label }));

const COLUMNS = [
  { id: 'name', label: 'Source', minWidth: 320, truncate: true, maxWidth: 420, render: (r) => (
    <Typography variant="body2" sx={{ fontWeight: 500 }}>{r.name}</Typography>
  ) },
  { id: 'kind', label: 'Kind', minWidth: 150, render: (r) => (
    <StateBadge value={r.kind} label={KIND_LABEL[r.kind] || r.kind} tone={KIND_TONE[r.kind] || 'gray'} />
  ) },
  { id: 'issuer', label: 'Issuer', minWidth: 180, truncate: true, maxWidth: 220, render: (r) => r.issuer || '—' },
  { id: 'obligationCount', label: 'Obligations', minWidth: 110 },
  { id: 'controlCount', label: 'Controls', minWidth: 100 },
];

export default function ComplianceSourcesPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [search, setSearch] = useState(searchParams.get('q') || '');
  const [kind, setKind] = useState(searchParams.get('kind') || 'All');
  const [page, setPage] = useState(Number(searchParams.get('page') || 0));
  const [size, setSize] = useState(Number(searchParams.get('size') || 20));
  const [creating, setCreating] = useState(false);

  const writable = canWrite(user, 'SOURCES');

  const { data: stats } = useQuery({
    queryKey: ['sources', 'stats'],
    queryFn: ({ signal }) => api.sources.stats({ signal }),
  });

  const { data, isLoading, error } = useQuery({
    queryKey: ['sources', search, kind, page, size],
    queryFn: ({ signal }) => api.sources.list({
      q: search || undefined, kind: kind !== 'All' ? kind : undefined, page, size, sort: 'name,asc',
    }, { signal }),
    placeholderData: (prev) => prev,
  });

  const rows = data?.content || [];
  const total = data?.totalElements ?? 0;
  const byKind = stats?.byKind || {};

  const creatableKind = ['STANDARD', 'INTERNAL_POLICY', 'PROCESS'].includes(kind) ? kind : null;

  const setParam = (patch) => {
    const next = new URLSearchParams(searchParams);
    Object.entries(patch).forEach(([k, v]) => {
      if (v === undefined || v === '' || v === 'All' || v === 0) next.delete(k); else next.set(k, String(v));
    });
    setSearchParams(next, { replace: true });
  };

  const kpis = [
    { key: 'ALL', label: 'All Sources', value: stats?.total ?? 0, tone: 'purple', icon: <ClipboardDocumentListIcon />, active: kind === 'All' },
    { key: 'REGULATION', label: 'Acts', value: byKind.REGULATION ?? 0, tone: 'blue', icon: <ScaleIcon />, active: kind === 'REGULATION' },
    { key: 'STANDARD', label: 'Standards', value: byKind.STANDARD ?? 0, tone: 'teal', icon: <ShieldCheckIcon />, active: kind === 'STANDARD' },
    { key: 'INTERNAL_POLICY', label: 'Internal Policies', value: byKind.INTERNAL_POLICY ?? 0, tone: 'amber', icon: <DocumentTextIcon />, active: kind === 'INTERNAL_POLICY' },
    { key: 'PROCESS', label: 'Processes', value: byKind.PROCESS ?? 0, tone: 'green', icon: <Cog6ToothIcon />, active: kind === 'PROCESS' },
  ];

  return (
    <Box>
      <PageHeader
        title="Regulations"
        subtitle={`${total} source${total !== 1 ? 's' : ''} — acts, standards, internal policies and processes`}
        actions={writable && creatableKind && (
          <Button variant="contained" startIcon={<PlusIcon size={16} />} onClick={() => setCreating(true)}>
            Add {KIND_LABEL[creatableKind]}
          </Button>
        )}
      />

      <KpiCards items={kpis} columns={5}
        onSelect={(key) => { setKind(key === 'ALL' ? 'All' : key); setPage(0); }} />

      <FilterBar
        search={{ value: search, onChange: (v) => { setSearch(v); setPage(0); } , placeholder: 'Search name, code or issuer…' }}
        filters={[
          { key: 'kind', label: 'Kind', value: kind, onChange: (v) => { setKind(v); setPage(0); }, options: KIND_OPTIONS, allLabel: 'All kinds', minWidth: 200 },
        ]}
        showClear={!!search || kind !== 'All'}
        onClear={() => { setSearch(''); setKind('All'); setPage(0); }}
      />

      <SectionTable
        columns={COLUMNS}
        rows={rows}
        total={total}
        page={page}
        size={size}
        loading={isLoading}
        error={error}
        onPage={setPage}
        onSize={(s) => { setSize(s); setPage(0); }}
        onRowClick={(r) => navigate(`/sources/${r.sourceId}`)}
        rowKey={(r) => r.sourceId}
        emptyMessage="No sources match the filters."
      />

      {creating && (
        <CreateSourceDialog
          initialKind={creatableKind}
          onClose={() => setCreating(false)}
          onSaved={(created) => { setCreating(false); if (created?.sourceId) navigate(`/sources/${created.sourceId}`); }}
        />
      )}
    </Box>
  );
}
