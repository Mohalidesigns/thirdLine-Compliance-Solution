import { useState, useEffect } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient, keepPreviousData } from '@tanstack/react-query';
import {
  Box, Typography, Chip, Button, CircularProgress, Alert, IconButton,
  Table, TableBody, TableCell, TableContainer, TableHead, TableRow,
  TextField, MenuItem, Tooltip, Autocomplete,
  Snackbar, Alert as MuiAlert, Grid,
  Dialog, DialogTitle, DialogContent, DialogActions,
} from '@mui/material';
import { api } from '../services/api';
import { usePlacementOptions, departmentOptions, unitOptions } from '../hooks/usePlacementOptions';
import { EvidenceFileList } from '../components/evidence/EvidenceFiles';
import ViewTaskButton from '../components/tasks/ViewTaskButton';
import {
  KpiCards, FilterBar, FilterField, SectionTable, PageHeader, StatusBadge, StateBadge, RiskBadge, controlRegisterColumns, effectivenessLabel, effectivenessTone, TL,
  ArrowPathIcon, PlusIcon, ArrowUpTrayIcon, TrashIcon, EyeIcon, PencilSquareIcon, ClipboardDocumentCheckIcon,
  ScaleIcon, ShieldCheckIcon, ClockIcon, CalendarDaysIcon,
  ExclamationTriangleIcon, ExclamationCircleIcon, DocumentTextIcon, LinkIcon, QueueListIcon,
  UserCircleIcon,
} from 'shared';
import { useAuth } from '../contexts/AuthContext';
import OwnerPicker from '../components/org/OwnerPicker';
import ControlEditDialog from '../components/controls/ControlEditDialog';
import CreateControlDialog from '../components/modals/CreateControlDialog';
import ImportDialog from '../components/modals/ImportDialog';
import BulkActivationDialog from '../components/modals/BulkActivationDialog';
import { Section, Field, FieldGrid, StatTile } from '../components/detailKit';
import { isReadOnly } from '../utils/roles';
import { readOnlyScreen } from '../utils/rbac';

function formatDate(d) {
  if (!d) return '-';
  return new Date(d).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
}

const TEST_RESULT_TONE = { Passed: 'green', Failed: 'red', Partial: 'orange' };
const REVIEW_TONE = { Accepted: 'green', Rejected: 'red' };

const COLUMNS = controlRegisterColumns();

export default function ControlsPage() {
  const { user: currentUser } = useAuth();
  const readOnly = isReadOnly(currentUser?.role) || readOnlyScreen(currentUser, 'CONTROLS');
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();

  // "Linked obligation" filter lives in the URL (?obligationId=) so it survives navigation
  // from the obligation detail page and can be cleared with a chip.
  const obligationIdParam = searchParams.get('obligationId');
  const fromTasks = searchParams.get('from') === 'tasks';
  const obligationFilter = obligationIdParam && !Number.isNaN(Number(obligationIdParam))
    ? Number(obligationIdParam) : null;

  const [detailId, setDetailId] = useState(null);

  const [search, setSearch] = useState('');
  const [themeFilter, setThemeFilter] = useState('All');
  const [ownerFilter, setOwnerFilter] = useState('All');
  const [statusFilter, setStatusFilter] = useState('All');
  const [effectivenessFilter, setEffectivenessFilter] = useState('All');
  const [deptFilter, setDeptFilter] = useState('All');
  const [unitFilter, setUnitFilter] = useState('All');
  const [dueFrom, setDueFrom] = useState('');
  const [dueTo, setDueTo] = useState('');
  const { departments, units } = usePlacementOptions();
  const [obligationInput, setObligationInput] = useState('');
  const [page, setPage] = useState(0);
  const [rowsPerPage, setRowsPerPage] = useState(20);
  const [sortField, setSortField] = useState('');
  const [sortDir, setSortDir] = useState('asc');

  const [createOpen, setCreateOpen] = useState(false);
  const [importOpen, setImportOpen] = useState(false);
  const [editOpen, setEditOpen] = useState(false);
  const [recordTestOpen, setRecordTestOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [snackbar, setSnackbar] = useState('');
  const [selectedIds, setSelectedIds] = useState([]);
  const [bulkOpen, setBulkOpen] = useState(false);
  const [bulkActive, setBulkActive] = useState(true);

  useEffect(() => {
    const cid = searchParams.get('controlId');
    if (cid && !Number.isNaN(Number(cid))) setDetailId(Number(cid));
  }, [searchParams]);

  const hasFilters = search || themeFilter !== 'All'
    || ownerFilter !== 'All' || statusFilter !== 'All'
    || deptFilter !== 'All' || unitFilter !== 'All'
    || effectivenessFilter !== 'All' || obligationFilter != null || dueFrom || dueTo;

  const filterParams = {};
  if (search) filterParams.q = search;
  if (themeFilter !== 'All') filterParams.theme = themeFilter;
  if (statusFilter !== 'All') filterParams.status = statusFilter;
  if (effectivenessFilter !== 'All') filterParams.effectiveness = effectivenessFilter;
  if (deptFilter !== 'All') filterParams.departmentId = deptFilter;
  if (unitFilter !== 'All') filterParams.teamId = unitFilter;
  if (dueFrom) filterParams.dueFrom = dueFrom;
  if (dueTo) filterParams.dueTo = dueTo;
  if (obligationFilter != null) filterParams.obligationId = obligationFilter;

  const params = { page, size: rowsPerPage, ...filterParams };
  if (sortField) params.sort = `${sortField},${sortDir}`;

  const listQuery = useQuery({
    queryKey: ['controls', 'register', params],
    queryFn: () => api.controls.register(params),
    placeholderData: keepPreviousData,
  });

  const statsQuery = useQuery({
    queryKey: ['controls', 'stats'],
    queryFn: () => api.controls.stats(),
  });
  const themesQuery = useQuery({
    queryKey: ['control-themes', 'active'],
    queryFn: ({ signal }) => api.controlThemes.list({ signal }),
  });
  const themes = themesQuery.data || [];

  // Typeahead source for the "Linked obligation" filter.
  const obligationOptionsQuery = useQuery({
    queryKey: ['controls', 'obligation-options', obligationInput],
    queryFn: () => api.obligations.register({ q: obligationInput.trim(), size: 15 }),
    enabled: obligationInput.trim().length >= 2,
    staleTime: 60 * 1000,
  });

  // Resolve the currently-selected obligation (deep link or chip) to a readable label.
  const selectedObligationQuery = useQuery({
    queryKey: ['obligations', 'detail', String(obligationFilter)],
    queryFn: ({ signal }) => api.obligations.obligationDetail(obligationFilter, signal),
    enabled: obligationFilter != null,
    staleTime: 5 * 60 * 1000,
  });

  const detailQuery = useQuery({
    queryKey: ['controls', 'detail', String(detailId)],
    queryFn: () => api.controls.detail(detailId),
    enabled: detailId != null,
    staleTime: 5 * 60 * 1000,
  });

  const items = listQuery.data?.content || [];
  const total = listQuery.data?.totalElements || 0;
  const stats = statsQuery.data;
  const loading = listQuery.isPending;
  const error = listQuery.error?.message || '';

  const obligationOptions = obligationOptionsQuery.data?.content || [];
  const selectedObligation = selectedObligationQuery.data;
  const obligationChipLabel = obligationFilter == null ? ''
    : (selectedObligation?.name || `Obligation #${obligationFilter}`);
  const obligationAutocompleteValue = obligationFilter == null ? null
    : (obligationOptions.find((o) => o.obligationId === obligationFilter)
        || { obligationId: obligationFilter, title: obligationChipLabel });

  const refreshAll = () => {
    queryClient.invalidateQueries({ queryKey: ['controls'] });
    queryClient.invalidateQueries({ queryKey: ['tasks'] });
    queryClient.invalidateQueries({ queryKey: ['dashboard'] });
  };

  function setObligationFilter(id) {
    const next = new URLSearchParams(searchParams);
    if (id == null) next.delete('obligationId'); else next.set('obligationId', String(id));
    setSearchParams(next, { replace: true });
    setObligationInput('');
    setPage(0);
  }

  function clearFilters() {
    setSearch(''); setThemeFilter('All');
    setOwnerFilter('All'); setStatusFilter('All'); setEffectivenessFilter('All');
    setDeptFilter('All'); setUnitFilter('All'); setDueFrom(''); setDueTo('');
    setObligationFilter(null); setSelectedIds([]);
    setPage(0);
  }

  function toggleRow(id) {
    setSelectedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  }

  function toggleAll(keys, checked) {
    setSelectedIds((prev) => {
      const set = new Set(prev);
      keys.forEach((k) => (checked ? set.add(k) : set.delete(k)));
      return [...set];
    });
  }

  function openBulk(active) {
    setBulkActive(active);
    setBulkOpen(true);
  }

  const inactiveControls = (stats?.total ?? 0) - (stats?.active ?? 0);
  const kpis = [
    { key: 'total', label: 'Total Controls', value: stats?.total ?? 0, tone: 'blue', icon: <QueueListIcon />,
      caption: `${stats?.active ?? 0} active · ${inactiveControls} inactive`,
      breakdown: { Active: stats?.active ?? 0, Inactive: inactiveControls } },
    { key: 'effective', label: 'Effective', value: stats?.effective ?? 0, tone: 'green', icon: <ShieldCheckIcon />,
      drill: () => setEffectivenessFilter('EFFECTIVE') },
    { key: 'partial', label: 'Partially Effective', value: stats?.partiallyEffective ?? 0, tone: 'amber', icon: <ExclamationCircleIcon />,
      drill: () => setEffectivenessFilter('PARTIAL') },
    { key: 'ineffective', label: 'Ineffective', value: stats?.ineffective ?? 0, tone: 'red', icon: <ExclamationTriangleIcon />,
      breakdown: stats?.findingsBySeverity, drill: () => setEffectivenessFilter('INEFFECTIVE') },
    { key: 'untested', label: 'Untested', value: stats?.untested ?? 0, tone: 'gray', icon: <ClipboardDocumentCheckIcon />,
      drill: () => setEffectivenessFilter('UNTESTED') },
  ];

  const kpiItems = kpis.map((k) => ({
    key: k.key, label: k.label, tone: k.tone, icon: k.icon, value: k.value, breakdown: k.breakdown,
    caption: k.caption,
    active: k.key === 'total' ? statusFilter !== 'All' : false,
  }));

  const onKpiSelect = (key) => {
    setPage(0);
    if (key === 'untested') { setEffectivenessFilter('UNTESTED'); return; }
    setEffectivenessFilter('All');
  };

  const onKpiDrill = (key, label) => {
    setPage(0);
    if (key === 'total') { setStatusFilter(label); return; }
    const hit = kpis.find((k) => k.key === key);
    if (hit?.drill) hit.drill(label);
  };

  const filters = [
    { key: 'effectiveness', label: 'State', minWidth: 160, value: effectivenessFilter,
      onChange: (v) => { setEffectivenessFilter(v); setPage(0); }, allLabel: 'All states',
      options: [
        { value: 'EFFECTIVE', label: 'Effective' },
        { value: 'PARTIAL', label: 'Partially Effective' },
        { value: 'INEFFECTIVE', label: 'Ineffective' },
        { value: 'UNTESTED', label: 'Untested' },
      ] },
    { key: 'theme', label: 'Theme', minWidth: 140, value: themeFilter,
      onChange: (v) => { setThemeFilter(v); setPage(0); }, allLabel: 'All themes',
      options: (themes?.map((t) => t.name) || stats?.themes || []).map((t) => ({ value: t, label: t })) },
    { key: 'status', label: 'Status', minWidth: 130, value: statusFilter,
      onChange: (v) => { setStatusFilter(v); setPage(0); }, allLabel: 'All statuses',
      options: ['Active', 'Inactive'].map((s) => ({ value: s, label: s })) },
    { key: 'department', label: 'Department', minWidth: 170, value: deptFilter,
      onChange: (v) => { setDeptFilter(v); setUnitFilter('All'); setPage(0); }, allLabel: 'All departments',
      options: departmentOptions(departments) },
    { key: 'unit', label: 'Unit', minWidth: 170, value: unitFilter,
      onChange: (v) => { setUnitFilter(v); setPage(0); }, allLabel: 'All units',
      options: unitOptions(units, deptFilter) },
  ];

  if (detailId != null) {
    const goBack = () => { if (fromTasks) { navigate('/tasks'); return; } setDetailId(null); setEditOpen(false); setRecordTestOpen(false); };
    if (detailQuery.isPending) {
      return <Box sx={{ display: 'flex', justifyContent: 'center', mt: 8 }}><CircularProgress /></Box>;
    }
    if (detailQuery.error || !detailQuery.data) {
      return (
        <Box>
          <Alert severity="error" sx={{ mb: 2 }}>{detailQuery.error?.message || 'Failed to load control.'}</Alert>
          <Button onClick={goBack}>Back to Controls Register</Button>
        </Box>
      );
    }
    return (
      <DetailView
        detail={detailQuery.data}
        onBack={goBack}
        onRefresh={refreshAll}
        onEdit={() => setEditOpen(true)}
        onRecordTest={() => setRecordTestOpen(true)}
        editOpen={editOpen} setEditOpen={setEditOpen}
        recordTestOpen={recordTestOpen} setRecordTestOpen={setRecordTestOpen}
        onSnackbar={setSnackbar} saving={saving} setSaving={setSaving}
      />
    );
  }

  return (
    <Box>
      <PageHeader
        title="Controls Register"
        subtitle={`${total} control${total !== 1 ? 's' : ''} — inventory, testing and risk assessment`}
        actions={(
          <>
            <Tooltip title="Refresh">
              <IconButton onClick={refreshAll}><ArrowPathIcon size={18} /></IconButton>
            </Tooltip>
            {!readOnly && (
              <>
                <Button variant="outlined" startIcon={<ArrowUpTrayIcon size={16} />} onClick={() => setImportOpen(true)}>
                  Import
                </Button>
                <Button variant="contained" startIcon={<PlusIcon size={16} />} onClick={() => setCreateOpen(true)}>
                  New Control
                </Button>
              </>
            )}
          </>
        )}
      />

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      <KpiCards items={kpiItems} onSelect={onKpiSelect} onDrill={onKpiDrill} />

      <FilterBar
        search={{ value: search, onChange: (v) => { setSearch(v); setPage(0); }, placeholder: 'Search control, number or owner...', minWidth: 260 }}
        filters={filters}
        showClear={hasFilters}
        onClear={clearFilters}
      >
        <FilterField label="Linked Obligation" minWidth={260}>
          <Autocomplete
            size="small"
            options={obligationOptions}
            value={obligationAutocompleteValue}
            onChange={(_, opt) => setObligationFilter(opt ? opt.obligationId : null)}
            onInputChange={(_, v) => setObligationInput(v)}
            getOptionLabel={(o) => o.name || `Obligation #${o.obligationId}`}
            isOptionEqualToValue={(o, v) => o.obligationId === v.obligationId}
            filterOptions={(x) => x}
            loading={obligationOptionsQuery.isFetching}
            noOptionsText={obligationInput.trim().length >= 2 ? 'No obligations found' : 'Type to search obligations'}
            renderInput={(params) => <TextField {...params} placeholder="Search obligation…" />}
            sx={{ minWidth: 260 }}
          />
        </FilterField>
        <FilterField label="Due from" minWidth={160}>
          <TextField type="date" size="small" value={dueFrom} onChange={(e) => { setDueFrom(e.target.value); setPage(0); }}
            slotProps={{ inputLabel: { shrink: true } }} sx={{ '& .MuiOutlinedInput-root': { height: 40 } }} />
        </FilterField>
        <FilterField label="Due to" minWidth={160}>
          <TextField type="date" size="small" value={dueTo} onChange={(e) => { setDueTo(e.target.value); setPage(0); }}
            slotProps={{ inputLabel: { shrink: true } }} sx={{ '& .MuiOutlinedInput-root': { height: 40 } }} />
        </FilterField>
      </FilterBar>

      {obligationFilter != null && (
        <Box sx={{ mb: 2, display: 'flex', alignItems: 'center', gap: 1, flexWrap: 'wrap' }}>
          <Chip
            color="primary"
            variant="outlined"
            label={`Linked obligation: ${obligationChipLabel}`}
            onDelete={() => setObligationFilter(null)}
          />
          <Typography variant="caption" color="text.secondary">
            Showing controls traced to this obligation
          </Typography>
        </Box>
      )}

      {!readOnly && (
        <Box sx={{ mb: 2, display: 'flex', alignItems: 'center', gap: 1, flexWrap: 'wrap' }}>
          <Typography variant="body2" color="text.secondary">
            {selectedIds.length > 0 ? `${selectedIds.length} selected` : 'Bulk status'}
          </Typography>
          <Button size="small" variant="outlined" color="success" startIcon={<ShieldCheckIcon size={16} />}
            onClick={() => openBulk(true)}>Activate</Button>
          <Button size="small" variant="outlined" color="error" startIcon={<ExclamationTriangleIcon size={16} />}
            onClick={() => openBulk(false)}>Deactivate</Button>
          {selectedIds.length > 0 && (
            <Button size="small" onClick={() => setSelectedIds([])}>Clear selection</Button>
          )}
        </Box>
      )}

      <SectionTable
        columns={COLUMNS}
        rows={items}
        total={total}
        page={page}
        size={rowsPerPage}
        loading={loading}
        error={null}
        selectable={!readOnly}
        selectedKeys={selectedIds}
        onToggleRow={toggleRow}
        onToggleAll={toggleAll}
        sortField={sortField}
        sortDir={sortDir}
        onSort={(field) => {
          if (sortField === field) {
            setSortDir(sortDir === 'asc' ? 'desc' : 'asc');
          } else {
            setSortField(field);
            setSortDir('asc');
          }
          setPage(0);
        }}
        onPage={setPage}
        onSize={(s) => { setRowsPerPage(s); setPage(0); }}
        onRowClick={(c) => setDetailId(c.controlId)}
        rowKey={(c) => c.controlId}
        emptyMessage="No controls found."
      />

      <CreateControlDialog open={createOpen} onClose={() => setCreateOpen(false)}
        onSaved={() => { setCreateOpen(false); refreshAll(); }} onSnackbar={setSnackbar} />

      <ImportDialog entityType="controls" entityLabel="controls" open={importOpen}
        itemLabel="Control" contextLabel="Theme / Frequency / Links"
        invalidateKeys={[['controls'], ['obligations'], ['dashboard']]}
        onClose={() => setImportOpen(false)}
        onImported={(r) => setSnackbar(`Imported ${r?.importedRows ?? 0} controls.`)} />

      {!readOnly && bulkOpen && (
        <BulkActivationDialog
          open
          onClose={() => setBulkOpen(false)}
          entityLabel="controls"
          active={bulkActive}
          selectedIds={selectedIds}
          filterParams={filterParams}
          registerFn={(p) => api.controls.register(p)}
          idKey="controlId"
          bulkFn={api.controls.bulkActivation}
          invalidateKeys={[['controls'], ['dashboard'], ['tasks']]}
          onDone={(n, act) => {
            setSelectedIds([]);
            refreshAll();
            setSnackbar(`${act ? 'Activated' : 'Deactivated'} ${n} control${n === 1 ? '' : 's'}.`);
          }}
        />
      )}

      <Snackbar open={!!snackbar} autoHideDuration={3000} onClose={() => setSnackbar('')}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>
        <MuiAlert severity="success" variant="filled" onClose={() => setSnackbar('')}>{snackbar}</MuiAlert>
      </Snackbar>
    </Box>
  );
}

/* ───────── Detail View ───────── */
function DetailView({ detail, onBack, onRefresh, onEdit, onRecordTest, editOpen, setEditOpen, recordTestOpen, setRecordTestOpen, onSnackbar, saving, setSaving }) {
  const navigate = useNavigate();
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const readOnly = isReadOnly(user?.role) || readOnlyScreen(user, 'CONTROLS');
  const canReview = ['ANALYST', 'CCO', 'TENANT_ADMIN'].includes(user?.role);
  const isInactive = detail.status === 'Inactive';
  const statusMutation = useMutation({
    mutationFn: () => api.controls.update(detail.controlId, { status: isInactive ? 'Active' : 'Inactive' }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['controls'] });
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      onSnackbar?.(isInactive ? 'Control activated.' : 'Control deactivated.');
      onRefresh();
    },
    onError: (e) => onSnackbar?.(e.message),
  });
  const [reviewTarget, setReviewTarget] = useState(null);
  const [testLinkOpen, setTestLinkOpen] = useState(false);
  const obligations = detail.linkedObligations || [];
  const testHistory = detail.testHistory || [];
  const findings = detail.findings || [];
  return (
    <Box>
      <PageHeader
        title={detail.name || 'Control'}
        onBack={onBack}
        backLabel="Back to Controls Register"
        actions={(
          <>
            <ViewTaskButton subjectType="CONTROL" subjectId={detail.controlId} category="CONTROLS" />
            <Button variant="outlined" startIcon={<PencilSquareIcon size={16} />} onClick={onEdit}>Edit</Button>
            {!readOnly && (
              <Button variant="outlined" color={isInactive ? 'success' : 'inherit'}
                onClick={() => statusMutation.mutate()} disabled={statusMutation.isPending}>
                {isInactive ? 'Activate' : 'Deactivate'}
              </Button>
            )}
            <Button variant="outlined" startIcon={<LinkIcon size={16} />} disabled={isInactive}
              onClick={() => setTestLinkOpen(true)}>Send link</Button>
            <Button variant="contained" startIcon={<ClipboardDocumentCheckIcon size={16} />} disabled={isInactive}
              onClick={onRecordTest}>Record Test</Button>
          </>
        )}
      >
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, flexWrap: 'wrap' }}>
          {detail.controlType && <StateBadge value={detail.controlType} />}
          {detail.status && <StateBadge value={detail.status} tone={detail.status === 'Active' ? 'green' : 'gray'} />}
          {detail.effectivenessState && (
            <StateBadge value={effectivenessLabel(detail.effectivenessState)}
              tone={effectivenessTone(detail.effectivenessState)} />
          )}
        </Box>
      </PageHeader>

      {/* Headline numbers */}
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: 'repeat(2, 1fr)', sm: 'repeat(3, 1fr)', md: 'repeat(5, 1fr)' }, gap: 2, mb: 2.5 }}>
        <StatTile icon={<ShieldCheckIcon />} label="Effectiveness"
          value={effectivenessLabel(detail.effectivenessState)} />
        <StatTile icon={<ClipboardDocumentCheckIcon />} label="Latest Test"
          value="Not tested"
          chip={detail.lastTestResult ? (
            <Box sx={{ display: 'flex', flexDirection: 'column', gap: 0.5 }}>
              <StateBadge value={detail.lastTestResult}
                tone={{ Passed: 'green', Partial: 'amber', Failed: 'red' }[detail.lastTestResult] || 'gray'} />
              {detail.lastTestedByName && (
                <Typography variant="caption" color="text.secondary">Tested by {detail.lastTestedByName}</Typography>
              )}
            </Box>
          ) : undefined} />
        <StatTile icon={<ClockIcon />} label="Test Frequency" value={detail.testFrequency || 'Not set'} />
        <StatTile icon={<CalendarDaysIcon />} label="Due Date"
          value={detail.nextTestDueDate ? formatDate(detail.nextTestDueDate) : 'Not scheduled'} />
        <StatTile icon={<UserCircleIcon />} label="Tester" value={detail.testerName || 'Not assigned'} />
      </Box>
      {detail.effectivenessReason && (
        <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 2.5 }}>
          {detail.effectivenessReason}
        </Typography>
      )}

      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: '2fr 1fr' }, gap: 2.5, alignItems: 'start' }}>
        <Box>
          <Section icon={<DocumentTextIcon />} title="Design">
            {detail.description
              ? <Field label="Description" value={detail.description} />
              : <Typography variant="body2" color="text.secondary" sx={{ fontStyle: 'italic' }}>
                  No description recorded — use Edit to describe what this control is.
                </Typography>}
          </Section>

          <Section icon={<ClipboardDocumentCheckIcon />} title="How it's tested">
            {detail.howTested
              ? <Field label="Test steps" value={detail.howTested} />
              : <Typography variant="body2" color="text.secondary" sx={{ fontStyle: 'italic' }}>
                  Not documented — use Edit to describe how this control is tested.
                </Typography>}
          </Section>

          <Section icon={<LinkIcon />} title="Linked Obligations"
            subtitle={obligations.length
              ? `${obligations.length} obligation${obligations.length !== 1 ? 's' : ''} traced to this control`
              : 'Traceability from this control back to the register'}
            action={obligations.length > 0
              ? <StatusBadge label={obligations.length} tone="blue" />
              : null}>
            {obligations.length > 0 ? (
              <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.75 }}>
                {obligations.map((o) => (
                  <Tooltip key={o.obligationId} arrow
                    title={o.instrumentTitle ? `Instrument: ${o.instrumentTitle}` : (o.description || '')}>
                    <Chip clickable size="small"
                      label={o.name || 'Untitled obligation'}
                      onClick={() => navigate(`/obligations/${o.obligationId}`)}
                      sx={{ height: 'auto', py: 0.4, borderRadius: '6px', bgcolor: TL.gray100, color: TL.gray700,
                        '& .MuiChip-label': { display: 'block', whiteSpace: 'normal', maxWidth: 460, fontSize: '0.75rem', lineHeight: 1.35, py: 0.25 } }} />
                  </Tooltip>
                ))}
              </Box>
            ) : (
              <Box sx={{ textAlign: 'center', py: 3 }}>
                <ScaleIcon size={40} sx={{ opacity: 0.3, mb: 1 }} />
                <Typography variant="body2" color="text.secondary">
                  No obligations are linked to this control yet.
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  Link this control from an obligation — obligations are the source of truth for the link.
                </Typography>
              </Box>
            )}
          </Section>

          <Section icon={<ExclamationTriangleIcon />} title="Findings"
            subtitle={findings.length
              ? `${findings.length} finding${findings.length !== 1 ? 's' : ''} raised from this control`
              : 'Gaps raised automatically when this control fails a test'}
            action={findings.length > 0 ? <StatusBadge label={findings.length} tone="red" /> : null}
            contentSx={findings.length > 0 ? { p: 0 } : undefined}>
            {findings.length > 0 ? (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Finding</TableCell>
                      <TableCell>Severity</TableCell>
                      <TableCell>Owner</TableCell>
                      <TableCell>Status</TableCell>
                      <TableCell>Deadline</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {findings.map((f) => (
                      <TableRow key={f.findingId} hover sx={{ cursor: 'pointer' }}
                        onClick={() => navigate(`/findings?findingId=${f.findingId}`)}>
                        <TableCell sx={{ maxWidth: 380 }}>
                          <Typography variant="body2" sx={{ fontFamily: TL.mono, fontSize: '0.75rem', color: 'primary.main' }}>
                            {f.displayId}
                          </Typography>
                          <Tooltip title={f.description || ''}>
                            <Typography variant="body2" sx={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                              {f.description}
                            </Typography>
                          </Tooltip>
                        </TableCell>
                        <TableCell><RiskBadge value={f.severity} /></TableCell>
                        <TableCell>{f.assignedToName || '-'}</TableCell>
                        <TableCell><StateBadge value={f.status} /></TableCell>
                        <TableCell>{f.remediationDeadline ? formatDate(f.remediationDeadline) : '-'}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            ) : (
              <Box sx={{ textAlign: 'center', py: 3 }}>
                <ExclamationTriangleIcon size={40} sx={{ opacity: 0.3, mb: 1 }} />
                <Typography variant="body2" color="text.secondary">No findings raised from this control</Typography>
                <Typography variant="caption" color="text.secondary">A failed control test raises a finding here automatically.</Typography>
              </Box>
            )}
          </Section>

          <Section icon={<ClipboardDocumentCheckIcon />} title="Test History"
            action={testHistory.length > 0
              ? <StatusBadge label={testHistory.length} tone="blue" />
              : null}
            contentSx={testHistory.length > 0 ? { p: 0 } : undefined}>
            {testHistory.length > 0 ? (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Date</TableCell>
                      <TableCell>Tested by</TableCell>
                      <TableCell>Result</TableCell>
                      <TableCell>Review</TableCell>
                      <TableCell>Evidence</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {testHistory.map((t) => (
                      <TableRow key={t.testId}>
                        <TableCell>{formatDate(t.testDate)}</TableCell>
                        <TableCell>{t.testedByName || '-'}</TableCell>
                        <TableCell>
                          <StatusBadge label={t.result} tone={TEST_RESULT_TONE[t.result] || 'gray'} />
                          {t.failureSeverity && (
                            <Typography sx={{ display: 'block', mt: 0.25, fontSize: '0.75rem', color: TL.gray500 }}>
                              Severity: {t.failureSeverity}
                            </Typography>
                          )}
                          {t.resultDescription && t.resultDescription.trim().toLowerCase() !== (t.result || '').toLowerCase() && (
                            <Typography sx={{ display: 'block', mt: 0.25, fontSize: '0.75rem', color: TL.gray500, maxWidth: 320 }}>
                              {t.resultDescription}
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell>
                          <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
                            <StatusBadge label={t.reviewStatus === 'Pending' ? 'Pending review' : (t.reviewStatus || 'Pending review')}
                              tone={REVIEW_TONE[t.reviewStatus] || 'gray'} />
                            {t.reviewStatus === 'Pending' && canReview && (
                              <Tooltip title="Review this test result">
                                <IconButton size="small" color="warning" onClick={() => setReviewTarget(t)}>
                                  <ScaleIcon size={16} />
                                </IconButton>
                              </Tooltip>
                            )}
                          </Box>
                          {t.reviewStatus === 'Pending' && (
                            <Typography variant="caption" color="text.secondary" display="block" sx={{ mt: 0.25 }}>
                              {t.testedByUserId === user?.userId
                                ? 'Awaiting review (you may self-review)'
                                : 'Awaiting review by an Analyst / CCO / Admin'}
                            </Typography>
                          )}
                          {t.reviewNotes && (
                            <Typography variant="caption" color="text.secondary" display="block" sx={{ mt: 0.25 }}>
                              {t.reviewNotes}
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell>
                          <EvidenceFileList sourceType="control_test" sourceId={t.testId} emptyText="—" />
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            ) : (
              <Box sx={{ textAlign: 'center', py: 3 }}>
                <ClipboardDocumentCheckIcon size={40} sx={{ opacity: 0.3, mb: 1 }} />
                <Typography variant="body2" color="text.secondary">No tests recorded yet</Typography>
              </Box>
            )}
          </Section>
        </Box>

        <Box>
          <Section icon={<QueueListIcon />} title="Classification">
            <FieldGrid min={130}>
              <Field label="Theme" value={detail.theme} />
              <Field label="Type" value={detail.controlType} />
              <Field label="Status" value={detail.status} />
            </FieldGrid>
          </Section>

          <Section icon={<UserCircleIcon />} title="Ownership">
            <FieldGrid min={130}>
              <Field label="Responsible person (tester)"
                value={detail.testerName || 'Not set — set it to send the test link'} />
              <Field label="Control Owner" value={detail.controlOwnerName || 'Unassigned'} />
              <Field label="Department" value={detail.department} />
            </FieldGrid>
          </Section>
        </Box>
      </Box>

      <ControlEditDialog open={editOpen} control={detail}
        onClose={() => setEditOpen(false)}
        onSaved={() => { setEditOpen(false); onRefresh(); }} onSnackbar={onSnackbar} />

      {testLinkOpen && <SendTestLinkDialog open control={detail}
        onClose={() => setTestLinkOpen(false)} onSnackbar={onSnackbar} />}
      <RecordTestDialog open={recordTestOpen} onClose={() => setRecordTestOpen(false)} controlId={detail.controlId}
        controlOwnerId={detail.controlOwnerId}
        onSaved={() => { setRecordTestOpen(false); onRefresh(); }} onSnackbar={onSnackbar} saving={saving} setSaving={setSaving} />

      <TestReviewDialog open={!!reviewTarget} test={reviewTarget} controlId={detail.controlId}
        onClose={() => setReviewTarget(null)}
        onSaved={() => { setReviewTarget(null); onRefresh(); }}
        onSnackbar={onSnackbar} saving={saving} setSaving={setSaving} />
    </Box>
  );
}

/* ───────── Test Review Dialog ───────── */
function TestReviewDialog({ open, test, controlId, onClose, onSaved, onSnackbar, saving, setSaving }) {
  const [decision, setDecision] = useState('Accepted');
  const [notes, setNotes] = useState('');
  useEffect(() => { if (open) { setDecision('Accepted'); setNotes(''); } }, [open]);
  if (!test) return null;

  const handleSave = async () => {
    setSaving(true);
    try {
      await api.controls.reviewTest(controlId, test.testId, decision, notes.trim() || undefined);
      onSaved();
    } catch (e) { onSnackbar(e.message); } finally { setSaving(false); }
  };

  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Review Test Result</DialogTitle>
      <DialogContent>
        <Alert severity={decision === 'Accepted' ? 'success' : 'warning'} sx={{ mb: 2 }}>
          {decision === 'Accepted'
            ? 'Accepting records this result as reviewed.'
            : 'Rejecting reopens the control and lines up a fresh test task.'}
        </Alert>
        <Box sx={{ mb: 2, p: 1.5, bgcolor: TL.gray50, borderRadius: '8px' }}>
          <Typography variant="body2"><strong>{test.result}</strong> · recorded by {test.testedByName || 'unknown'} on {formatDate(test.testDate)}</Typography>
          {test.resultDescription && (
            <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>{test.resultDescription}</Typography>
          )}
        </Box>
        <Grid container spacing={2}>
          <Grid size={{ xs: 12 }}>
            <TextField select label="Decision" fullWidth size="small" value={decision}
              onChange={e => setDecision(e.target.value)}>
              <MenuItem value="Accepted">Accept</MenuItem>
              <MenuItem value="Rejected">Reject</MenuItem>
            </TextField>
          </Grid>
          <Grid size={{ xs: 12 }}>
            <TextField label="Review notes" fullWidth size="small" multiline minRows={3} value={notes}
              onChange={e => setNotes(e.target.value)} />
          </Grid>
        </Grid>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" color={decision === 'Accepted' ? 'success' : 'warning'}
          onClick={handleSave} disabled={saving}>
          {saving ? 'Saving...' : decision === 'Accepted' ? 'Accept' : 'Reject'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}

/* ───────── Send the test link to the responsible person ───────── */
function SendTestLinkDialog({ open, control, onClose, onSnackbar }) {
  const queryClient = useQueryClient();
  const [copied, setCopied] = useState(false);
  const send = useMutation({
    mutationFn: () => api.controls.sendTestLink(control.controlId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['controls'] }),
  });
  const { reset } = send;

  useEffect(() => { if (open) { setCopied(false); reset(); } }, [open, reset]);

  if (!control) return null;

  const link = send.data?.path ? `${window.location.origin}${send.data.path}` : '';
  const recipients = send.data?.recipients || [];
  const cc = send.data?.cc || [];

  const copy = async () => {
    try { await navigator.clipboard.writeText(link); setCopied(true); }
    catch { onSnackbar?.('Copy failed — select the link manually.'); }
  };

  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Send the test link</DialogTitle>
      <DialogContent>
        {send.isError && <Alert severity="error" sx={{ mb: 2 }}>{send.error.message}</Alert>}
        {link && (
          <>
            <Box sx={{ border: 1, borderColor: 'divider', borderRadius: 2, p: 2, bgcolor: 'action.hover' }}>
              <Typography variant="caption" color="text.secondary">To</Typography>
              <Typography variant="body2" sx={{ mb: 1 }}>{recipients.join(', ')}</Typography>
              {cc.length > 0 && (
                <>
                  <Typography variant="caption" color="text.secondary">Cc</Typography>
                  <Typography variant="body2" sx={{ mb: 1 }}>{cc.join(', ')}</Typography>
                </>
              )}
              <Typography variant="caption" color="text.secondary">Subject</Typography>
              <Typography variant="body2" sx={{ mb: 1 }}>{send.data.subject}</Typography>
              <Typography variant="caption" color="text.secondary">Message</Typography>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>{send.data.body}</Typography>
            </Box>
            <TextField fullWidth size="small" label="Link" value={link} onFocus={(e) => e.target.select()}
              slotProps={{ input: { readOnly: true } }} sx={{ mt: 2 }} />
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
        {link
          ? <Button variant="contained" onClick={copy}>{copied ? 'Copied' : 'Copy link'}</Button>
          : <Button variant="contained" onClick={() => send.mutate()} disabled={send.isPending}>
              {send.isPending ? 'Sending…' : 'Send link'}
            </Button>}
      </DialogActions>
    </Dialog>
  );
}

/* ───────── Record Test Dialog ───────── */
function RecordTestDialog({ open, onClose, controlId, controlOwnerId, onSaved, onSnackbar, saving, setSaving }) {
  const [form, setForm] = useState({
    testDate: new Date().toISOString().split('T')[0], result: '', resultDescription: '',
    failureSeverity: '', remediationRequired: false, remediationOwnerId: null, remediationDeadline: '',
  });
  const [files, setFiles] = useState([]);
  useEffect(() => {
    if (open) { setForm(f => ({ ...f, remediationOwnerId: controlOwnerId ?? null })); setFiles([]); }
  }, [open, controlOwnerId]);
  const showFailure = form.result === 'Failed' || form.result === 'Partial';
  const handleSave = async () => {
    setSaving(true);
    try {
      const fd = new FormData();
      fd.append('testDate', form.testDate);
      fd.append('result', form.result);
      if (form.resultDescription) fd.append('resultDescription', form.resultDescription);
      if (form.failureSeverity) fd.append('failureSeverity', form.failureSeverity);
      if (form.remediationOwnerId) fd.append('remediationOwnerId', String(form.remediationOwnerId));
      if (form.remediationDeadline) fd.append('remediationDeadline', form.remediationDeadline);
      files.forEach(f => fd.append('files', f));
      await api.controls.recordTest(controlId, fd);
      onSaved();
    } catch (e) { onSnackbar(e.message); } finally { setSaving(false); }
  };
  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Record Test Result</DialogTitle>
      <DialogContent>
        <Grid container spacing={2} sx={{ mt: 0.5 }}>
          <Grid size={{ xs: 6 }}><TextField label="Test Date" type="date" fullWidth size="small" required
            InputLabelProps={{ shrink: true }} value={form.testDate}
            onChange={e => setForm(f => ({ ...f, testDate: e.target.value }))} /></Grid>
          <Grid size={{ xs: 6 }}>
            <TextField select label="Result" fullWidth size="small" required value={form.result}
              onChange={e => setForm(f => ({ ...f, result: e.target.value }))}>
              <MenuItem value="">Select...</MenuItem>
              <MenuItem value="Passed">Passed</MenuItem>
              <MenuItem value="Failed">Failed</MenuItem>
              <MenuItem value="Partial">Partial</MenuItem>
            </TextField>
          </Grid>
          <Grid size={{ xs: 12 }}><TextField label="Notes" fullWidth size="small" multiline minRows={2}
            placeholder="Describe how the control was tested and what you observed."
            value={form.resultDescription}
            onChange={e => setForm(f => ({ ...f, resultDescription: e.target.value }))} /></Grid>
          <Grid size={{ xs: 12 }}>
            <Button variant="outlined" component="label" fullWidth startIcon={<ArrowUpTrayIcon size={16} />}
              sx={{ py: 2, borderStyle: 'dashed' }}>
              {files.length ? `${files.length} file(s) selected` : 'Attach evidence * (PDF, PNG, JPG, XLSX)'}
              <input type="file" hidden multiple
                onChange={e => setFiles(Array.from(e.target.files || []))} />
            </Button>
            {files.length > 0 && (
              <Box sx={{ mt: 1 }}>
                {files.map((f, i) => (
                  <Box key={`${f.name}-${i}`} sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
                    <Typography variant="caption" sx={{ flex: 1, overflow: 'hidden', textOverflow: 'ellipsis' }}>{f.name}</Typography>
                    <IconButton size="small" onClick={() => setFiles(fs => fs.filter((_, idx) => idx !== i))}>
                      <TrashIcon size={16} />
                    </IconButton>
                  </Box>
                ))}
              </Box>
            )}
          </Grid>
          {showFailure && (
            <>
              <Grid size={{ xs: 6 }}><OwnerPicker value={form.remediationOwnerId} label="Remediation Owner"
                onChange={id => setForm(f => ({ ...f, remediationOwnerId: id }))} /></Grid>
              <Grid size={{ xs: 6 }}><TextField label="Remediation Deadline" type="date" fullWidth size="small"
                InputLabelProps={{ shrink: true }} value={form.remediationDeadline}
                onChange={e => setForm(f => ({ ...f, remediationDeadline: e.target.value }))} /></Grid>
            </>
          )}
        </Grid>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={handleSave} disabled={saving || !form.testDate || !form.result || files.length === 0}>
          {saving ? 'Saving...' : 'Record Test'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
