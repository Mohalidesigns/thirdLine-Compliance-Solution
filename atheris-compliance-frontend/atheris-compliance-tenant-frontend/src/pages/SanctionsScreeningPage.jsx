import { useState, useEffect, useMemo } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import {
  Box, Button, TextField, MenuItem, Alert, Snackbar, Dialog, DialogTitle, DialogContent,
  DialogActions, Typography, IconButton, Tooltip,
} from '@mui/material';
import { useQuery, useMutation, useQueryClient, keepPreviousData } from '@tanstack/react-query';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { readOnlyScreen } from '../utils/rbac';
import {
  PageHeader, SectionTable, KpiCards, FilterBar, SectionTabs, StatusBadge,
  UserGroupIcon, FingerPrintIcon, TrashIcon, ArrowPathIcon, GlobeAltIcon,
} from 'shared';

const ENTITY_TYPES = ['PERSON', 'ORGANISATION'];
const formatDate = (d) => (d ? new Date(d).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' }) : '—');
const formatStamp = (d) => (d ? new Date(d).toLocaleString('en-GB', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '—');
const NG = 'ng_nigsac_sanctions';

export default function SanctionsScreeningPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const tab = params.get('tab') || 'search';
  const qc = useQueryClient();
  const { user } = useAuth();
  const readOnly = readOnlyScreen(user, 'SCREENING');
  const [snack, setSnack] = useState('');

  const searchQuery = params.get('q') || '';
  const [searchInput, setSearchInput] = useState(searchQuery);
  const [dataset, setDataset] = useState(params.get('dataset') ?? NG);
  const [entryType, setEntryType] = useState(params.get('type') || 'All');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);

  const [monQ, setMonQ] = useState('');
  const [monPage, setMonPage] = useState(0);
  const [monMatched, setMonMatched] = useState('All');

  const [addOpen, setAddOpen] = useState(false);
  const [form, setForm] = useState({ entityType: 'PERSON', name: '', aliases: '', country: '', notes: '' });

  useEffect(() => {
    const t = setTimeout(() => { setPage(0); setParams((p) => { const n = new URLSearchParams(p); searchInput ? n.set('q', searchInput) : n.delete('q'); return n; }, { replace: true }); }, 300);
    return () => clearTimeout(t);
  }, [searchInput, setParams]);

  useEffect(() => { setParams((p) => { const n = new URLSearchParams(p); dataset === 'All' ? n.delete('dataset') : n.set('dataset', dataset); return n; }, { replace: true }); }, [dataset, setParams]);

  useEffect(() => { setParams((p) => { const n = new URLSearchParams(p); entryType === 'All' ? n.delete('type') : n.set('type', entryType); return n; }, { replace: true }); }, [entryType, setParams]);

  const statsQ = useQuery({ queryKey: ['screening', 'stats'], queryFn: ({ signal }) => api.screening.stats({ signal }) });
  const stats = statsQ.data;
  const datasets = stats?.datasets || [];

  const searchQ = useQuery({
    queryKey: ['screening', 'search', searchQuery, dataset, entryType, page, size],
    queryFn: ({ signal }) => api.screening.search({ q: searchQuery, datasetCode: dataset === 'All' ? '' : dataset, schemaType: entryType === 'All' ? '' : entryType, page, size }, { signal }),
    placeholderData: keepPreviousData,
    enabled: tab === 'search',
  });

  const monitoredQ = useQuery({
    queryKey: ['screening', 'monitored', monQ, monPage, monMatched],
    queryFn: ({ signal }) => api.screening.monitored({ q: monQ, matched: monMatched === 'Matched' ? 'true' : '', page: monPage, size: 20 }, { signal }),
    placeholderData: keepPreviousData,
    enabled: tab === 'monitored',
  });

  const invalidate = () => qc.invalidateQueries({ queryKey: ['screening'] });

  const addMut = useMutation({
    mutationFn: (body) => api.screening.createMonitored(body),
    onSuccess: () => { setAddOpen(false); invalidate(); setSnack('Monitored entity added and screened.'); },
    onError: (e) => setSnack(e.message),
  });
  const delMut = useMutation({
    mutationFn: (id) => api.screening.deleteMonitored(id),
    onSuccess: () => { invalidate(); setSnack('Monitored entity removed.'); },
    onError: (e) => setSnack(e.message),
  });
  const rescreenMut = useMutation({
    mutationFn: (id) => api.screening.rescreen(id),
    onSuccess: () => { invalidate(); setSnack('Re-screened.'); },
    onError: (e) => setSnack(e.message),
  });

  const setTab = (t) => setParams((p) => { const n = new URLSearchParams(p); n.set('tab', t); return n; }, { replace: true });

  const kpis = useMemo(() => {
    const listCards = datasets.map((d) => ({
      key: d.datasetCode,
      label: d.label,
      value: d.entryCount ?? 0,
      tone: d.datasetCode === NG ? 'green' : 'blue',
      icon: d.datasetCode === NG ? <FingerPrintIcon size={16} /> : <GlobeAltIcon size={16} />,
      caption: `updated ${formatStamp(d.lastSyncedAt)}`,
      active: tab === 'search' && dataset === d.datasetCode,
    }));
    return [
      { key: 'total', label: 'Total targets on lists', value: stats?.listEntryCount ?? 0, tone: 'gray', icon: <FingerPrintIcon size={16} /> },
      { key: 'monitored', label: 'Monitored entities', value: stats?.monitoredCount ?? 0, tone: 'amber', icon: <UserGroupIcon size={16} />, active: tab === 'monitored' },
      ...listCards,
    ];
  }, [stats, datasets, dataset, tab]);

  const onKpi = (key) => {
    if (key === 'total') { setTab('search'); setDataset('All'); }
    else if (key === 'monitored') { setTab('monitored'); }
    else { setTab('search'); setDataset((prev) => (prev === key ? 'All' : key)); }
  };

  const searchColumns = [
    { id: 'name', label: 'Name', render: (r) => (
      <Box>
        <Typography variant="body2" sx={{ fontWeight: 600 }}>{r.name || r.caption || '—'}</Typography>
        {r.aliases?.length > 0 && <Typography variant="caption" color="text.secondary" sx={{ display: 'block', maxWidth: 360, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>aka {r.aliases.slice(0, 4).join(', ')}</Typography>}
      </Box>) },
    { id: 'schemaType', label: 'Type', render: (r) => <span>{r.schemaType === 'LegalEntity' ? 'Entity' : 'Individual'}</span> },
    { id: 'referenceNo', label: 'Reference', render: (r) => <span>{r.referenceNo || '—'}</span> },
    { id: 'listingDate', label: 'Record Date', render: (r) => <span>{formatDate(r.listingDate)}</span> },
    { id: 'view', label: '', render: (r) => (
      <Button size="small" variant="outlined" onClick={(e) => { e.stopPropagation(); navigate(`/screening/${r.entryId}`); }}>View Details</Button>) },
  ];

  const monitoredColumns = [
    { id: 'name', label: 'Name', render: (r) => (
      <Box>
        <Typography variant="body2" sx={{ fontWeight: 600 }}>{r.name}</Typography>
        {r.aliases?.length > 0 && <Typography variant="caption" color="text.secondary">{r.aliases.join(', ')}</Typography>}
      </Box>) },
    { id: 'entityType', label: 'Type', render: (r) => <span>{r.entityType === 'PERSON' ? 'Person' : 'Entity'}</span> },
    { id: 'result', label: 'Screening result', render: (r) => {
      const results = r.results || [];
      if (results.length === 0) return <StatusBadge label="No match" tone="green" />;
      return (
        <Box sx={{ display: 'flex', flexDirection: 'column', gap: 0.5 }}>
          <StatusBadge label={`${results.length} match${results.length > 1 ? 'es' : ''}`} tone="red" />
          {results.map((m, i) => (
            <Typography key={i} variant="caption" color="text.secondary">
              {m.matchedName} — {m.datasetLabel}
            </Typography>
          ))}
        </Box>
      );
    } },
    { id: 'lastScreenedAt', label: 'Last screened', render: (r) => <span>{formatStamp(r.lastScreenedAt)}</span> },
    ...(readOnly ? [] : [{ id: 'actions', label: '', render: (r) => (
      <Box sx={{ display: 'flex', gap: 0.5 }}>
        <Tooltip title="Re-screen"><IconButton size="small" onClick={(e) => { e.stopPropagation(); rescreenMut.mutate(r.entityId); }}><ArrowPathIcon size={16} /></IconButton></Tooltip>
        <Tooltip title="Remove"><IconButton size="small" onClick={(e) => { e.stopPropagation(); delMut.mutate(r.entityId); }}><TrashIcon size={16} /></IconButton></Tooltip>
      </Box>) },
    ]),
  ];

  return (
    <Box>
      <PageHeader title="Sanctions Screening" subtitle="Search sanctions lists and monitor counterparties — lists are synced from the platform."
        actions={readOnly ? null : <Button variant="contained" startIcon={<UserGroupIcon size={16} />} onClick={() => { setForm({ entityType: 'PERSON', name: '', aliases: '', country: '', notes: '' }); setAddOpen(true); }}>Add & monitor</Button>} />

      <KpiCards items={kpis} onSelect={onKpi} />

      <SectionTabs value={tab} onChange={(v) => setTab(v)}
        tabs={[
          { key: 'search', label: 'Search lists' },
          { key: 'monitored', label: 'Monitored entities' },
        ]} />

      {tab === 'search' && (
        <>
          <FilterBar search={{ value: searchInput, onChange: setSearchInput, placeholder: 'Search name or alias…', minWidth: 320 }}
            filters={[
              { key: 'type', label: 'Type', value: entryType, onChange: (v) => { setEntryType(v); setPage(0); }, allLabel: 'All types', options: [{ value: 'INDIVIDUAL', label: 'Individual' }, { value: 'ENTITY', label: 'Entity' }] },
              { key: 'dataset', label: 'List', value: dataset, onChange: (v) => { setDataset(v); setPage(0); }, allLabel: 'All lists', options: datasets.map((d) => ({ value: d.datasetCode, label: d.label })) },
            ]} />
          <SectionTable columns={searchColumns} rows={searchQ.data?.content || []} total={searchQ.data?.totalElements || 0}
            page={page} size={size} loading={searchQ.isPending} error={searchQ.error?.message}
            onPage={setPage} onSize={(s) => { setSize(s); setPage(0); }} rowKey={(r) => r.entryId}
            onRowClick={(r) => navigate(`/screening/${r.entryId}`)} emptyMessage={searchQuery ? 'No matching list entries.' : 'Type a name to screen against the list.'} />
        </>
      )}

      {tab === 'monitored' && (
        <>
          <FilterBar search={{ value: monQ, onChange: (v) => { setMonQ(v); setMonPage(0); }, placeholder: 'Search monitored…', minWidth: 300 }}
            filters={[{ key: 'matched', label: 'View', value: monMatched, onChange: (v) => { setMonMatched(v); setMonPage(0); }, allLabel: 'All', options: [
              { value: 'All', label: 'All entities' },
              { value: 'Matched', label: 'Matched entities' },
            ] }]} />
          <SectionTable columns={monitoredColumns} rows={monitoredQ.data?.content || []} total={monitoredQ.data?.totalElements || 0}
            page={monPage} size={20} loading={monitoredQ.isPending} error={monitoredQ.error?.message}
            onPage={setMonPage} rowKey={(r) => r.entityId} emptyMessage="No monitored entities yet." />
        </>
      )}

      <Dialog open={addOpen} onClose={() => setAddOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>Add a monitored entity</DialogTitle>
        <DialogContent dividers>
          <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2, mt: 0.5 }}>
            <TextField select label="Type" size="small" value={form.entityType} onChange={(e) => setForm((f) => ({ ...f, entityType: e.target.value }))}>
              {ENTITY_TYPES.map((t) => <MenuItem key={t} value={t}>{t === 'PERSON' ? 'Person' : 'Organisation'}</MenuItem>)}
            </TextField>
            <TextField label="Name" size="small" required value={form.name} onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))} />
            <TextField label="Aliases (comma-separated)" size="small" value={form.aliases} onChange={(e) => setForm((f) => ({ ...f, aliases: e.target.value }))} />
            <TextField label="Country" size="small" value={form.country} onChange={(e) => setForm((f) => ({ ...f, country: e.target.value }))} />
            <TextField label="Notes" size="small" multiline minRows={2} value={form.notes} onChange={(e) => setForm((f) => ({ ...f, notes: e.target.value }))} />
          </Box>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setAddOpen(false)}>Cancel</Button>
          <Button variant="contained" disabled={!form.name.trim() || addMut.isPending}
            onClick={() => addMut.mutate({ ...form, aliases: form.aliases.split(',').map((s) => s.trim()).filter(Boolean) })}>Add & screen</Button>
        </DialogActions>
      </Dialog>

      <Snackbar open={!!snack} autoHideDuration={3500} onClose={() => setSnack('')} anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>
        <Alert severity="info" onClose={() => setSnack('')}>{snack}</Alert>
      </Snackbar>
    </Box>
  );
}
