import { useState, useEffect } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Box, Typography, Button, Alert, CircularProgress, Table, TableHead, TableBody,
  TableRow, TableCell, TableContainer, MenuItem, TextField, IconButton,
  Dialog, DialogTitle, DialogContent, DialogActions, Grid, Checkbox, FormControlLabel, Tooltip,
} from '@mui/material';
import { DataCard, PlusIcon, PencilSquareIcon, TrashIcon } from 'shared';
import { api } from '../../services/api';

const SUBJECT_TYPES = [
  { value: 'RETURN', label: 'Returns' },
  { value: 'CONTROL', label: 'Controls' },
  { value: 'FINDING', label: 'Findings' },
  { value: 'ASSESSMENT', label: 'Assessments' },
];
const UNITS = [
  { value: 'DAYS', label: 'Days' },
  { value: 'HOURS', label: 'Hours' },
];
const TARGETS = [
  { value: 'UNIT_HEAD', label: 'Unit head' },
  { value: 'DEPT_HEAD', label: 'Department head' },
  { value: 'ASSIGNEE', label: 'Responsible person' },
  { value: 'MANAGER', label: "Person's manager" },
  { value: 'MANAGER_OF_MANAGER', label: "Manager's manager" },
  { value: 'PERSON', label: 'A specific person' },
  { value: 'ROLE', label: 'Everyone in a role' },
];
const ROLES = ['TENANT_ADMIN', 'CCO', 'ANALYST', 'VIEWER', 'DEPARTMENT_VIEW', 'UNIT_VIEW'];

function defaultLevels() {
  return [
    { levelNo: 1, afterValue: 0, afterUnit: 'DAYS', targetType: 'UNIT_HEAD' },
    { levelNo: 2, afterValue: 3, afterUnit: 'DAYS', targetType: 'DEPT_HEAD' },
    { levelNo: 3, afterValue: 7, afterUnit: 'DAYS', targetType: 'ROLE', targetRole: 'CCO' },
  ];
}

function emptyPolicy() {
  return {
    name: '', subjectType: 'RETURN', isDefault: true, isActive: true, sendLink: true,
    reminderStartValue: 10, reminderStartUnit: 'DAYS',
    reminderRepeatValue: 2, reminderRepeatUnit: 'DAYS',
    levels: defaultLevels(),
  };
}

export default function NotificationsTab() {
  const qc = useQueryClient();
  const [policyEdit, setPolicyEdit] = useState(null);
  const [error, setError] = useState('');

  const policiesQuery = useQuery({
    queryKey: ['escalation', 'policies', 'templates'],
    queryFn: ({ signal }) => api.escalation.policies(null, { defaultsOnly: true }, { signal }),
  });

  const taskCentreQuery = useQuery({
    queryKey: ['settings', 'task-centre'],
    queryFn: ({ signal }) => api.settings.taskCentre({ signal }),
  });
  const [horizon, setHorizon] = useState('');
  useEffect(() => {
    if (taskCentreQuery.data) setHorizon(String(taskCentreQuery.data.controlDueHorizonDays ?? 0));
  }, [taskCentreQuery.data]);
  const saveTaskCentre = useMutation({
    mutationFn: () => api.settings.saveTaskCentre({ controlDueHorizonDays: Number(horizon || 0) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['settings', 'task-centre'] }); setError(''); },
    onError: (e) => setError(e.message || 'Could not save the Task Centre setting.'),
  });

  const savePolicy = useMutation({
    mutationFn: (p) => (p.policyId ? api.escalation.updatePolicy(p.policyId, p) : api.escalation.createPolicy(p)),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['escalation', 'policies'] }); setPolicyEdit(null); },
    onError: (e) => setError(e.message),
  });
  const deletePolicy = useMutation({
    mutationFn: (id) => api.escalation.deletePolicy(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['escalation', 'policies'] }),
    onError: (e) => setError(e.message),
  });
  const policies = policiesQuery.data || [];

  return (
    <Box>
      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}

      <DataCard title="Task Centre" sx={{ mb: 3 }}>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          How far ahead control tests appear on the Tasks page. Leave 0 to use each control&apos;s own test cadence
          (a monthly control is always visible; a quarterly one shows when it is within its cadence).
        </Typography>
        <Box sx={{ display: 'flex', alignItems: 'flex-end', gap: 2 }}>
          <TextField size="small" type="number" label="Control-test look-ahead (days)"
            helperText="0 = each control's own cadence"
            slotProps={{ htmlInput: { min: 0 } }}
            value={horizon} onChange={(e) => setHorizon(e.target.value)} sx={{ width: 260 }} />
          <Button variant="contained" size="small" disabled={saveTaskCentre.isPending}
            onClick={() => saveTaskCentre.mutate()}>
            {saveTaskCentre.isPending ? 'Saving…' : 'Save'}
          </Button>
        </Box>
      </DataCard>

      <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
        Reusable frequency templates (Daily, Weekly, Monthly …) applied to any return of that frequency, or to a return
        that has no policy of its own. A single return's escalation is edited on that return's page.
      </Typography>
      <DataCard title="Escalation templates"
        actions={(
          <Button size="small" variant="contained" startIcon={<PlusIcon size={16} />}
            onClick={() => setPolicyEdit(emptyPolicy())}>New template</Button>
        )}>
        {policiesQuery.isPending ? <CircularProgress size={22} /> : (
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Name</TableCell>
                  <TableCell>Applies to</TableCell>
                  <TableCell>Reminders</TableCell>
                  <TableCell>Levels</TableCell>
                  <TableCell sx={{ width: 96 }} />
                </TableRow>
              </TableHead>
              <TableBody>
                {policies.map((p) => (
                  <TableRow key={p.policyId} hover>
                    <TableCell>
                      <Typography variant="body2" sx={{ fontWeight: 500 }}>{p.name}</Typography>
                    </TableCell>
                    <TableCell>{SUBJECT_TYPES.find(s => s.value === p.subjectType)?.label || p.subjectType}</TableCell>
                    <TableCell>
                      {p.reminderStartValue != null
                        ? `${p.reminderStartValue} ${p.reminderStartUnit?.toLowerCase() || ''} before, repeat every ${p.reminderRepeatValue} ${p.reminderRepeatUnit?.toLowerCase() || ''}`
                        : '—'}
                    </TableCell>
                    <TableCell>{(p.levels || []).length}</TableCell>
                    <TableCell>
                      <Tooltip title="Edit"><IconButton size="small" onClick={() => setPolicyEdit({ ...p, levels: p.levels?.length ? p.levels : defaultLevels() })}>
                        <PencilSquareIcon size={16} />
                      </IconButton></Tooltip>
                      <Tooltip title="Delete"><span>
                        <IconButton size="small" disabled={p.isDefault} onClick={() => deletePolicy.mutate(p.policyId)}>
                          <TrashIcon size={16} />
                        </IconButton>
                      </span></Tooltip>
                    </TableCell>
                  </TableRow>
                ))}
                {policies.length === 0 && (
                  <TableRow><TableCell colSpan={5}><Typography variant="body2" color="text.secondary">No policies yet.</Typography></TableCell></TableRow>
                )}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </DataCard>

      <TaskCentreCard />

      {policyEdit && (
        <PolicyDialog value={policyEdit} saving={savePolicy.isPending}
          onClose={() => setPolicyEdit(null)} onSave={(p) => savePolicy.mutate(p)} />
      )}
    </Box>
  );
}

function TaskCentreCard() {
  const qc = useQueryClient();
  const [value, setValue] = useState('');
  const [saved, setSaved] = useState(false);
  const { data } = useQuery({
    queryKey: ['settings', 'task-centre'],
    queryFn: ({ signal }) => api.settings.taskCentre({ signal }),
  });
  useEffect(() => {
    if (data) setValue(String(data.controlDueHorizonDays ?? 0));
  }, [data]);
  const save = useMutation({
    mutationFn: () => api.settings.saveTaskCentre({ controlDueHorizonDays: Number(value) || 0 }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['settings', 'task-centre'] }); qc.invalidateQueries({ queryKey: ['tasks'] }); setSaved(true); },
  });
  return (
    <DataCard title="Task Centre" sx={{ mt: 3 }}
      actions={(
        <Button size="small" variant="contained" disabled={save.isPending}
          onClick={() => { setSaved(false); save.mutate(); }}>{save.isPending ? 'Saving…' : 'Save'}</Button>
      )}>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        How far ahead control tests appear on the Tasks page. <strong>0</strong> uses each control&apos;s own test
        cadence (monthly controls show a month out); set a number to use one flat horizon in days for every control.
      </Typography>
      <TextField size="small" type="number" label="Control test horizon (days)"
        value={value} onChange={(e) => { setValue(e.target.value); setSaved(false); }}
        slotProps={{ htmlInput: { min: 0 } }} sx={{ width: 260 }}
        helperText={String(value) === '0' || value === '' ? 'Using each control’s own cadence' : `Flat ${value}-day horizon`} />
      {saved && <Alert severity="success" sx={{ mt: 2 }}>Task Centre settings saved.</Alert>}
    </DataCard>
  );
}

function PolicyDialog({ value, saving, onClose, onSave }) {
  const [form, setForm] = useState(value);
  const set = (k, v) => setForm(f => ({ ...f, [k]: v }));
  const setLevel = (i, k, v) => setForm(f => {
    const levels = [...f.levels];
    levels[i] = { ...levels[i], [k]: v };
    return { ...f, levels };
  });

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>{form.policyId ? 'Edit policy' : 'New policy'}</DialogTitle>
      <DialogContent>
        <Grid container spacing={2} sx={{ mt: 0.25 }}>
          <Grid size={{ xs: 8 }}>
            <TextField label="Name" fullWidth size="small" value={form.name}
              onChange={e => set('name', e.target.value)} />
          </Grid>
          <Grid size={{ xs: 4 }}>
            <TextField select label="Applies to" fullWidth size="small" value={form.subjectType}
              onChange={e => set('subjectType', e.target.value)}>
              {SUBJECT_TYPES.map(s => <MenuItem key={s.value} value={s.value}>{s.label}</MenuItem>)}
            </TextField>
          </Grid>

          <Grid size={{ xs: 6 }}>
            <TextField label="Start reminding before due" type="number" fullWidth size="small"
              slotProps={{ htmlInput: { min: 0 } }}
              value={form.reminderStartValue ?? ''} onChange={e => set('reminderStartValue', e.target.value === '' ? null : Number(e.target.value))} />
          </Grid>
          <Grid size={{ xs: 6 }}>
            <TextField select label="Unit" fullWidth size="small" value={form.reminderStartUnit || 'DAYS'}
              onChange={e => set('reminderStartUnit', e.target.value)}>
              {UNITS.map(u => <MenuItem key={u.value} value={u.value}>{u.label}</MenuItem>)}
            </TextField>
          </Grid>
          <Grid size={{ xs: 6 }}>
            <TextField label="Repeat every" type="number" fullWidth size="small"
              slotProps={{ htmlInput: { min: 0 } }}
              value={form.reminderRepeatValue ?? ''} onChange={e => set('reminderRepeatValue', e.target.value === '' ? null : Number(e.target.value))} />
          </Grid>
          <Grid size={{ xs: 6 }}>
            <TextField select label="Repeat unit" fullWidth size="small" value={form.reminderRepeatUnit || 'DAYS'}
              onChange={e => set('reminderRepeatUnit', e.target.value)}>
              {UNITS.map(u => <MenuItem key={u.value} value={u.value}>{u.label}</MenuItem>)}
            </TextField>
          </Grid>

          <Grid size={{ xs: 12 }}>
            <Typography variant="overline" color="text.secondary">Escalation levels (after the due date)</Typography>
          </Grid>
          {(form.levels || []).map((l, i) => (
            <Grid size={{ xs: 12 }} key={i}>
              <Grid container spacing={2}>
                <Grid size={{ xs: 1 }}>
                  <TextField label="Lvl" size="small" fullWidth value={l.levelNo} disabled />
                </Grid>
                <Grid size={{ xs: 2 }}>
                  <TextField label="After" type="number" size="small" fullWidth value={l.afterValue ?? 0}
                    slotProps={{ htmlInput: { min: 0 } }}
                    onChange={e => setLevel(i, 'afterValue', e.target.value === '' ? 0 : Number(e.target.value))} />
                </Grid>
                <Grid size={{ xs: 2 }}>
                  <TextField select label="Unit" size="small" fullWidth value={l.afterUnit || 'DAYS'}
                    onChange={e => setLevel(i, 'afterUnit', e.target.value)}>
                    {UNITS.map(u => <MenuItem key={u.value} value={u.value}>{u.label}</MenuItem>)}
                  </TextField>
                </Grid>
                <Grid size={{ xs: 3 }}>
                  <TextField select label="Notify" size="small" fullWidth value={l.targetType || 'ASSIGNEE'}
                    onChange={e => setLevel(i, 'targetType', e.target.value)}>
                    {TARGETS.map(t => <MenuItem key={t.value} value={t.value}>{t.label}</MenuItem>)}
                  </TextField>
                </Grid>
                {l.targetType === 'ROLE' && (
                  <Grid size={{ xs: 4 }}>
                    <TextField select label="Role" size="small" fullWidth value={l.targetRole || ''}
                      onChange={e => setLevel(i, 'targetRole', e.target.value)}>
                      {ROLES.map(r => <MenuItem key={r} value={r}>{r}</MenuItem>)}
                    </TextField>
                  </Grid>
                )}
                {l.targetType === 'PERSON' && (
                  <>
                    <Grid size={{ xs: 2 }}>
                      <TextField label="Name" size="small" fullWidth value={l.targetName || ''}
                        onChange={e => setLevel(i, 'targetName', e.target.value)} />
                    </Grid>
                    <Grid size={{ xs: 2 }}>
                      <TextField label="Email" size="small" fullWidth value={l.targetEmail || ''}
                        onChange={e => setLevel(i, 'targetEmail', e.target.value)} />
                    </Grid>
                  </>
                )}
              </Grid>
            </Grid>
          ))}

          <Grid size={{ xs: 12 }}>
            <FormControlLabel control={<Checkbox checked={!!form.isDefault} onChange={e => set('isDefault', e.target.checked)} />}
              label="Default policy for this type" />
            <FormControlLabel control={<Checkbox checked={!!form.sendLink} onChange={e => set('sendLink', e.target.checked)} />}
              label="Include a filing link in reminders" />
            <FormControlLabel control={<Checkbox checked={form.isActive !== false} onChange={e => set('isActive', e.target.checked)} />}
              label="Active" />
          </Grid>
        </Grid>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={saving || !form.name} onClick={() => onSave(form)}>
          {saving ? 'Saving…' : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
