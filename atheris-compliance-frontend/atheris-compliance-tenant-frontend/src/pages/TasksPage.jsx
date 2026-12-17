import { useMemo, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useSearchParams, useLocation } from 'react-router-dom';
import { Box, Button, Chip, Stack, Typography, Snackbar, Alert, Tooltip,
  Dialog, DialogTitle, DialogContent, DialogActions } from '@mui/material';
import {
  PageHeader, KpiCards, FilterBar, SectionTable, SectionTabs,
  ClockIcon, ExclamationTriangleIcon, CheckCircleIcon, InboxIcon,
} from 'shared';
import MultiPersonPicker from '../components/common/MultiPersonPicker';
import OwnerPicker from '../components/org/OwnerPicker';
import TextField from '@mui/material/TextField';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';

const opt = (values) => values.map((v) => ({ value: v, label: v }));
const PRIORITIES = ['OVERDUE', 'HIGH', 'MEDIUM', 'SOON', 'LOW'];
const CATEGORIES = [
  { key: 'CONTROLS', label: 'Controls' },
  { key: 'RETURNS', label: 'Returns' },
  { key: 'FINDINGS', label: 'Findings' },
  { key: 'OBLIGATIONS', label: 'Obligations' },
];
const CATEGORY_HELP = {
  CONTROLS: 'Control tests to run, tests waiting for your review, and controls that need a tester or a follow-up after a failed test.',
  RETURNS: 'Regulatory filings to start, submit or review — including the data review and the CCO report sign-off.',
  FINDINGS: 'Findings to remediate or sign off, unassigned findings, and gap findings still waiting for a control.',
  OBLIGATIONS: 'Applicable obligations that have a requirement with no control linked — a coverage gap to close.',
};
const CATEGORY_ORDER = CATEGORIES.map((c) => c.key);
const priorityChip = {
  OVERDUE: { label: 'Overdue', color: 'error' },
  HIGH: { label: 'High', color: 'warning' },
  MEDIUM: { label: 'Medium', color: 'default' },
  SOON: { label: 'Due soon', color: 'info' },
  LOW: { label: 'Low', color: 'default' },
};

function relText(t) {
  if (t.dueDate == null || t.daysRemaining == null) return null;
  if (t.daysRemaining < 0) return `${Math.abs(t.daysRemaining)} days overdue`;
  if (t.daysRemaining === 0) return 'today';
  if (t.daysRemaining === 1) return '1 day';
  return `${t.daysRemaining} days`;
}

export default function TasksPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const location = useLocation();
  const { user } = useAuth();
  const openTask = (t) => {
    if (t.linkPath && /REVIEW|RESUBMIT|RETURN_SUBMIT/.test(t.type || '')) {
      navigate(t.linkPath); return;
    }
    const map = { RETURNS: ['RETURN', 'returnId'], CONTROLS: ['CONTROL', 'controlId'], FINDINGS: ['FINDING', 'findingId'], OBLIGATIONS: ['OBLIGATION', 'obligationId'] }[t.category];
    const id = map ? t.sourceRef?.[map[1]] : null;
    if (!map || id == null) return;
    const back = location.search ? `&back=${encodeURIComponent('/tasks' + location.search)}` : '';
    navigate(`/tasks/view?subjectType=${map[0]}&subjectId=${id}${back}`);
  };
  const [sp, setSp] = useSearchParams();
  const isCco = user?.role === 'CCO';
  const subjectType = sp.get('subjectType');
  const subjectId = sp.get('subjectId');
  const subjectCategory = { CONTROL: 'CONTROLS', FINDING: 'FINDINGS', RETURN: 'RETURNS', OBLIGATION: 'OBLIGATIONS' }[subjectType];
  const assignee = (subjectType && subjectId) ? 'all' : (isCco ? (sp.get('assignee') || 'me') : 'all');
  const categoryParam = sp.get('category');
  const priority = sp.get('priority') || '';
  const setFilter = (patch) => {
    const next = new URLSearchParams(sp);
    Object.entries(patch).forEach(([k, v]) => {
      if (v === undefined || v === null || v === '') next.delete(k); else next.set(k, v);
    });
    setSp(next, { replace: true });
  };
  const setAssignee = (v) => { setFilter({ assignee: v }); setPage(0); };
  const setCategory = (v) => { setFilter({ category: v }); setKpi(null); setPage(0); };
  const setPriority = (v) => { setFilter({ priority: v }); setPage(0); };
  const [q, setQ] = useState('');
  const [kpi, setKpi] = useState(null);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [snackbar, setSnackbar] = useState('');
  const [assignFor, setAssignFor] = useState(null);

  const { data: allStats } = useQuery({
    queryKey: ['tasks', 'center-stats-all', assignee],
    queryFn: ({ signal }) => api.tasks.centerStats({ assignee }, { signal }),
  });
  const byCategory = allStats?.byCategory || {};
  const category = categoryParam
    || subjectCategory
    || CATEGORY_ORDER.find((k) => (byCategory[k] ?? 0) > 0)
    || 'CONTROLS';

  const params = { assignee, category, page, size };
  if (priority) params.priority = priority;
  if (q) params.q = q;
  if (subjectType && subjectId) { params.subjectType = subjectType; params.subjectId = subjectId; }

  const { data, isPending, isError, error, refetch } = useQuery({
    queryKey: ['tasks', 'center', params],
    queryFn: ({ signal }) => api.tasks.center(params, { signal }),
    placeholderData: (prev) => prev,
  });
  const { data: stats } = useQuery({
    queryKey: ['tasks', 'center-stats', assignee, category],
    queryFn: ({ signal }) => api.tasks.centerStats({ assignee, category }, { signal }),
  });

  const startMut = useMutation({
    mutationFn: (instanceId) => api.returns.advance(instanceId, {}),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['tasks'] });
      setSnackbar('Filing started — the responsible person can submit the data now.');
    },
    onError: (e) => setSnackbar(e.message || 'Could not start the filing.'),
  });
  const assignDone = (msg) => {
    qc.invalidateQueries({ queryKey: ['tasks'] });
    setAssignFor(null);
    setSnackbar(msg);
  };
  const assignMut = useMutation({
    mutationFn: ({ task, persons, ownerId }) => {
      if (task.category === 'CONTROLS') return api.controls.assignTester(task.sourceRef.controlId, ownerId);
      if (task.category === 'FINDINGS') {
        return api.findings.assign(task.sourceRef.findingId, {
          assignedToOwnerId: ownerId, remediationDeadline: undefined,
        });
      }
      return api.returns.update(task.sourceRef.returnId, { responsiblePersons: persons });
    },
    onSuccess: (_r, vars) => assignDone(vars.task.category === 'CONTROLS'
      ? 'Tester set — the test task is now assigned to them.'
      : 'Responsible person set — the finding/deadline has been updated.'),
    onError: (e) => setSnackbar(e.message || 'Could not assign.'),
  });

  const rows = data?.content || [];
  const total = data?.totalElements || 0;

  const tabs = CATEGORIES.map((c) => ({ ...c, count: byCategory[c.key] ?? 0 }));

  const kpis = useMemo(() => [
    { key: 'overdue', label: 'Overdue', value: stats?.overdue ?? 0, tone: 'red', icon: <ExclamationTriangleIcon size={16} /> },
    { key: 'today', label: 'Due today', value: stats?.dueToday ?? 0, tone: 'orange', icon: <ClockIcon size={16} /> },
    { key: 'week', label: 'Due this week', value: stats?.dueThisWeek ?? 0, tone: 'amber', icon: <ClockIcon size={16} /> },
    { key: 'unassigned', label: 'Unassigned', value: stats?.unassigned ?? 0, tone: 'gray', icon: <InboxIcon size={16} /> },
    { key: 'done', label: 'Completed (7d)', value: stats?.completedLast7d ?? 0, tone: 'green', icon: <CheckCircleIcon size={16} /> },
  ], [stats]);

  const visible = useMemo(() => {
    if (!kpi || kpi === 'done') return rows;
    if (kpi === 'overdue') return rows.filter((t) => t.priority === 'OVERDUE');
    if (kpi === 'today') return rows.filter((t) => t.daysRemaining === 0);
    if (kpi === 'week') return rows.filter((t) => t.daysRemaining != null && t.daysRemaining >= 0 && t.daysRemaining <= 7);
    if (kpi === 'unassigned') return rows.filter((t) => t.ownerUserId == null);
    return rows;
  }, [rows, kpi]);

  const titleColumn = {
    id: 'title', label: 'Task', minWidth: 340, render: (t) => (
      <Stack direction="row" spacing={1} alignItems="center" sx={{ minWidth: 0 }}>
        <Tooltip title={t.title || ''}>
          <Typography variant="body2" sx={{ fontWeight: 500, maxWidth: 400, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
            {t.title}
          </Typography>
        </Tooltip>
        <Chip size="small" variant="outlined" label={priorityChip[t.priority]?.label || t.priority}
          color={priorityChip[t.priority]?.color || 'default'} />
      </Stack>
    ),
  };
  const dueColumn = {
    id: 'due', label: 'Due date', minWidth: 160, render: (t) => (
      t.dueDate ? (
        <Typography variant="body2" sx={{ color: t.daysRemaining < 0 ? 'error.main' : 'text.primary' }} noWrap>
          {t.dueDate}
          {relText(t) ? <Typography component="span" variant="caption" color="text.secondary">{` (${relText(t)})`}</Typography> : null}
        </Typography>
      ) : <Typography variant="body2" color="text.secondary">—</Typography>
    ),
  };
  const regulatorColumn = {
    id: 'regulator', label: 'Regulator', minWidth: 130, render: (t) => (
      t.regulator ? <Chip size="small" variant="outlined" label={t.regulator} /> : <Typography variant="body2" color="text.secondary">—</Typography>
    ),
  };
  const responsibleColumn = { id: 'responsible', label: 'Responsible', minWidth: 180, render: (t) => (
    <>
      <Typography variant="body2" noWrap>{t.responsiblePerson || '—'}</Typography>
      {t.department && (
        <Typography variant="caption" color="text.secondary" noWrap sx={{ display: 'block' }}>
          {t.department}
        </Typography>
      )}
    </>
  ) };

  const obligationColumns = [
    titleColumn,
    {
      id: 'act', label: 'Act / Regulation', minWidth: 180, render: (t) => (
        t.regulator ? <Typography variant="body2" noWrap>{t.regulator}</Typography>
          : <Typography variant="body2" color="text.secondary">—</Typography>
      ),
    },
    {
      id: 'area', label: 'Area of focus', minWidth: 160, render: (t) => (
        t.areaOfFocus ? <Chip size="small" variant="outlined" label={t.areaOfFocus} />
          : <Typography variant="body2" color="text.secondary">—</Typography>
      ),
    },
    {
      id: 'risk', label: 'Risk', minWidth: 110, render: (t) => (
        t.stage ? <Chip size="small" label={t.stage} color={/critical|high/i.test(t.stage) ? 'error' : 'warning'}
          variant="outlined" /> : <Typography variant="body2" color="text.secondary">—</Typography>
      ),
    },
    { ...responsibleColumn, label: 'Accountable owner' },
  ];

  const defaultColumns = [titleColumn, dueColumn, regulatorColumn, responsibleColumn];
  const controlColumns = [titleColumn, dueColumn, responsibleColumn];
  const columns = category === 'OBLIGATIONS' ? obligationColumns
    : category === 'CONTROLS' ? controlColumns
    : defaultColumns;

  return (
    <Box>
      <PageHeader
        title="Tasks"
        subtitle="Actionable work across the compliance calendar — prepare, submit, or chase."
        actions={(
          <Stack direction="row" spacing={1} alignItems="center">
            {isCco && (
              <Button variant={assignee === 'me' ? 'contained' : 'outlined'} size="small"
                onClick={() => setAssignee('me')}>My work</Button>
            )}
            {isCco && (
              <Button variant={assignee === 'all' ? 'contained' : 'outlined'} size="small"
                onClick={() => setAssignee('all')}>Whole organisation</Button>
            )}
            <Button variant="outlined" size="small" onClick={() => refetch()}>Refresh</Button>
          </Stack>
        )}
      />

      <SectionTabs tabs={tabs} value={category} onChange={setCategory} sx={{ mb: 2 }} />

      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        {CATEGORY_HELP[category]}
      </Typography>

      <KpiCards items={kpis.map((k) => ({ ...k, active: kpi === k.key }))}
        onSelect={(key) => { setKpi((v) => (v === key ? null : key)); setPage(0); }} columns={5} />

      <FilterBar
        search={{ value: q, onChange: (v) => { setQ(v); setPage(0); }, placeholder: 'Search task, regulator, or owner…' }}
        filters={[
          { key: 'priority', label: 'Priority', value: priority, onChange: setPriority,
            options: opt(PRIORITIES), allLabel: 'All', minWidth: 150 },
        ]}
        showClear={!!(q || priority || kpi)}
        onClear={() => { setQ(''); setPriority(''); setKpi(null); setPage(0); }}
      />

      {isError ? (
        <Alert severity="error" action={<Button size="small" onClick={() => refetch()}>Retry</Button>}>
          {error?.message || 'Could not load tasks.'}
        </Alert>
      ) : (
        <SectionTable
          columns={columns}
          rows={visible}
          total={total}
          page={page}
          size={size}
          loading={isPending}
          onPage={setPage}
          onSize={(s) => { setSize(s); setPage(0); }}
          rowKey={(t) => t.key}
          onRowClick={(t) => openTask(t)}
          emptyMessage="Nothing to action in this category."
          emptyIcon={<CheckCircleIcon size={44} sx={{ mb: 1, opacity: 0.35 }} />}
          actions={(t) => {
            const viewLabel = { RETURNS: 'View return', CONTROLS: 'View control', FINDINGS: 'View finding', OBLIGATIONS: 'View obligation' }[t.category] || 'View';
            const view = (
              <Button size="small" variant="text" onClick={() => openTask(t)}>{viewLabel}</Button>
            );
            if (t.actionType === 'START') {
              return (
                <Box sx={{ display: 'flex', gap: 0.5 }}>
                  <Button size="small" variant="contained" disabled={startMut.isPending}
                    onClick={() => startMut.mutate(t.sourceRef?.instanceId)}>Start</Button>
                  {view}
                </Box>
              );
            }
            if (t.actionType === 'ASSIGN') {
              return (
                <Box sx={{ display: 'flex', gap: 0.5 }}>
                  <Button size="small" variant="contained" onClick={() => setAssignFor(t)}>Assign</Button>
                  {view}
                </Box>
              );
            }
            return <Button size="small" variant="outlined" onClick={() => openTask(t)}>{t.actionLabel || viewLabel}</Button>;
          }}
        />
      )}

      {assignFor && (
        <AssignDialog task={assignFor} saving={assignMut.isPending}
          onClose={() => setAssignFor(null)}
          onSave={(payload) => assignMut.mutate({ task: assignFor, ...payload })} />
      )}

      <Snackbar open={!!snackbar} autoHideDuration={3000} onClose={() => setSnackbar('')}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>
        <Alert severity="success" variant="filled" onClose={() => setSnackbar('')}>{snackbar}</Alert>
      </Snackbar>
    </Box>
  );
}

function AssignDialog({ task, saving, onClose, onSave }) {
  const [persons, setPersons] = useState([]);
  const [ownerId, setOwnerId] = useState(null);
  const isReturns = task.category === 'RETURNS';
  const isControls = task.category === 'CONTROLS';
  const title = isControls ? 'Assign tester' : isReturns ? 'Assign filer' : 'Assign remediation owner';
  const blurb = isControls
    ? `${task.title} — the tester is the person responsible for running this control test.`
    : isReturns
      ? `${task.title} — the filer receives the filing request and submits the data.`
      : `${task.title} — the remediation owner is asked to remediate and submit the evidence.`;
  const ready = isReturns ? persons.length > 0 : ownerId != null;
  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>{title}</DialogTitle>
      <DialogContent>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>{blurb}</Typography>
        {isReturns
          ? <MultiPersonPicker label="Filer(s)" value={persons} onChange={setPersons} />
          : isControls
            ? <OwnerPicker value={ownerId} onChange={setOwnerId} label="Tester" />
            : <OwnerPicker value={ownerId} onChange={setOwnerId} label="Remediation owner" />}
        {!isReturns && !isControls && (
          <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 1.5 }}>
            The remediation deadline defaults to the finding&apos;s SLA.
          </Typography>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={saving || !ready}
          onClick={() => onSave(isReturns
            ? { persons: (persons || []).map((p) => p.fullName || p.email).filter(Boolean) }
            : { ownerId })}>
          {saving ? 'Saving…' : 'Assign'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
