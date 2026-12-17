import { useEffect, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Alert, Box, Button, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle,
  Divider, MenuItem, Tab, Tabs, TextField, Typography,
} from '@mui/material';
import OwnerPicker from '../org/OwnerPicker';
import PersonPicker from '../common/PersonPicker';
import { api } from '../../services/api';

const CONTROL_TYPES = ['Preventive', 'Detective', 'Corrective', 'Directive'];
const FREQUENCIES = ['Monthly', 'Quarterly', 'Semi-Annual', 'Annual'];
const DEFAULT_POLICY = '';
const MAX_LEVELS = 3;

const TABS = { DETAILS: 0, SCHEDULE: 1, RESPONSIBILITY: 2, ESCALATION: 3 };

function initialForm(control) {
  return {
    name: control?.name || '',
    description: control?.description || '',
    theme: control?.theme || '',
    controlType: control?.controlType || '',
    status: control?.status || 'Active',
    howTested: control?.howTested || '',
    testFrequency: control?.testFrequency || control?.frequency || '',
    firstDueDate: control?.firstDueDate || '',
    controlOwnerId: control?.controlOwnerId ?? null,
    testerOwnerId: control?.testerOwnerId ?? null,
    escalationPolicyId: control?.escalationPolicyId != null ? String(control.escalationPolicyId) : DEFAULT_POLICY,
    reminderStartValue: '', reminderStartUnit: 'DAYS',
    reminderRepeatValue: '', reminderRepeatUnit: 'DAYS',
    escLevels: [{ person: null, afterValue: '', afterUnit: 'DAYS' }],
  };
}

function levelsFromEscalation(config) {
  const rows = (config?.levels || []).map((l) => ({
    person: l.targetType === 'PERSON'
      ? { fullName: l.targetName || '', email: l.targetEmail || '', userId: l.targetUserId ?? null }
      : null,
    afterValue: l.afterValue != null ? String(l.afterValue) : '',
    afterUnit: l.afterUnit || 'DAYS',
  }));
  return rows.length ? rows : [{ person: null, afterValue: '', afterUnit: 'DAYS' }];
}

function levelsPayload(rows) {
  const out = [];
  let n = 1;
  for (const r of rows) {
    const blank = !r.person && String(r.afterValue).trim() === '';
    if (blank) continue;
    const afterValue = String(r.afterValue).trim() === '' ? 0 : Number(r.afterValue);
    if (r.person && (r.person.email || r.person.userId)) {
      out.push({ afterValue, afterUnit: r.afterUnit, targetType: 'PERSON',
        targetUserId: r.person.userId ? Number(r.person.userId) : null,
        targetName: r.person.fullName || null, targetEmail: r.person.email || null });
    } else {
      out.push({ afterValue, afterUnit: r.afterUnit, targetType: n === 1 ? 'MANAGER' : 'CCO' });
    }
    n += 1;
  }
  return out;
}

function body(form) {
  const out = {
    name: form.name.trim(),
    description: form.description,
    theme: form.theme || null,
    controlType: form.controlType,
    status: form.status,
    howTested: form.howTested,
    testFrequency: form.testFrequency,
    firstDueDate: form.firstDueDate || null,
    controlOwnerId: form.controlOwnerId || null,
    testerOwnerId: form.testerOwnerId || null,
    escalationPolicyId: form.escalationPolicyId === DEFAULT_POLICY ? null : Number(form.escalationPolicyId),
  };
  return out;
}

export default function ControlEditDialog({ open, control, onClose, onSaved, onSnackbar }) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useState(TABS.DETAILS);
  const [form, setForm] = useState(() => initialForm(control));
  const [levelCount, setLevelCount] = useState(1);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const themesQuery = useQuery({
    queryKey: ['control-themes', 'active'],
    queryFn: ({ signal }) => api.controlThemes.list({ signal }),
    enabled: open,
  });
  const themes = themesQuery.data || [];

  const escalationQuery = useQuery({
    queryKey: ['controls', 'escalation', control?.controlId],
    queryFn: ({ signal }) => api.controls.escalation(control.controlId, { signal }),
    enabled: open && !!control?.controlId,
  });
  const escalation = escalationQuery.data;
  const [escTouched, setEscTouched] = useState(false);

  useEffect(() => {
    if (!open) return;
    setTab(TABS.DETAILS);
    setForm(initialForm(control));
    setLevelCount(1);
    setEscTouched(false);
    setError('');
  }, [open, control]);

  useEffect(() => {
    if (!escalation || escTouched) return;
    setForm((f) => ({
      ...f,
      reminderStartValue: escalation.reminderStartValue ?? '',
      reminderStartUnit: escalation.reminderStartUnit || 'DAYS',
      reminderRepeatValue: escalation.reminderRepeatValue ?? '',
      reminderRepeatUnit: escalation.reminderRepeatUnit || 'DAYS',
      escLevels: levelsFromEscalation(escalation),
    }));
  }, [escalation, escTouched]);

  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));

  const addLevel = () => {
    const next = Math.min(levelCount + 1, MAX_LEVELS);
    if (next <= levelCount) return;
    setForm((f) => ((f.escLevels || []).length < next
      ? { ...f, escLevels: [...(f.escLevels || []), { person: null, afterValue: '', afterUnit: 'DAYS' }] }
      : f));
    setLevelCount(next);
  };

  const removeLevel = (index) => {
    setForm((f) => ({ ...f, escLevels: (f.escLevels || []).filter((_, i) => i !== index) }));
    setLevelCount((n) => Math.max(1, n - 1));
  };

  async function save() {
    if (!form.name.trim()) { setError('Control name is required.'); setTab(TABS.DETAILS); return; }
    setSaving(true);
    setError('');
    try {
      await api.controls.update(control.controlId, body(form));
      if (escTouched) {
        await api.controls.updateEscalation(control.controlId, {
          reminderStartValue: form.reminderStartValue === '' ? null : Number(form.reminderStartValue),
          reminderStartUnit: form.reminderStartUnit,
          reminderRepeatValue: form.reminderRepeatValue === '' ? null : Number(form.reminderRepeatValue),
          reminderRepeatUnit: form.reminderRepeatUnit,
          levels: levelsPayload((form.escLevels || []).slice(0, levelCount)),
        });
      }
      queryClient.invalidateQueries({ queryKey: ['controls'] });
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      onSaved?.();
      onClose();
    } catch (e) {
      const msg = e.message || 'Failed to save the control.';
      setError(msg);
      onSnackbar?.(msg);
    } finally {
      setSaving(false);
    }
  }

  if (!control) return null;

  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Edit control</DialogTitle>
      <DialogContent sx={{ '&&': { pt: 1 } }}>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mb: 2, borderBottom: 1, borderColor: 'divider' }}>
          <Tab label="Details" />
          <Tab label="Testing schedule" />
          <Tab label="Responsibility" />
          <Tab label="Escalation" />
        </Tabs>

        {tab === TABS.DETAILS && (
          <>
            <TextField fullWidth size="small" label="Control name" value={form.name}
              onChange={(e) => set('name', e.target.value)} sx={{ mb: 2 }} />
            <TextField fullWidth size="small" multiline minRows={2} label="Description" value={form.description}
              onChange={(e) => set('description', e.target.value)} sx={{ mb: 2 }} />
            <TextField select fullWidth size="small" label="Control type" value={form.controlType}
              onChange={(e) => set('controlType', e.target.value)} sx={{ mb: 2 }}>
              <MenuItem value=""><em>Not set</em></MenuItem>
              {CONTROL_TYPES.map((t) => <MenuItem key={t} value={t}>{t}</MenuItem>)}
            </TextField>
            <TextField select fullWidth size="small" label="Status" value={form.status}
              onChange={(e) => set('status', e.target.value)} sx={{ mb: 2 }}
              helperText="An inactive control is not tested and does not count toward obligation coverage until activated.">
              <MenuItem value="Active">Active</MenuItem>
              <MenuItem value="Inactive">Inactive</MenuItem>
            </TextField>
            <TextField select fullWidth size="small" label="Theme" value={form.theme}
              onChange={(e) => set('theme', e.target.value)} sx={{ mb: 2 }}>
              <MenuItem value=""><em>No theme</em></MenuItem>
              {Array.from(new Set(themes.map((t) => t.name))).map((name) => <MenuItem key={name} value={name}>{name}</MenuItem>)}
            </TextField>
            <TextField fullWidth size="small" multiline minRows={3} label="How it's tested" value={form.howTested}
              placeholder={"1. Obtain the evidence (e.g. the filed return) and source data.\n2. Re-perform or recalculate the key figures.\n3. Confirm the control operated as described and record the outcome."}
              onChange={(e) => set('howTested', e.target.value)} />
          </>
        )}

        {tab === TABS.SCHEDULE && (
          <>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
              How often this control is tested. The next test is scheduled from the day the last test is recorded.
            </Typography>
            <TextField select fullWidth size="small" label="Test frequency" value={form.testFrequency}
              onChange={(e) => set('testFrequency', e.target.value)} sx={{ maxWidth: 240 }}>
              <MenuItem value=""><em>Not set</em></MenuItem>
              {FREQUENCIES.map((f) => <MenuItem key={f} value={f}>{f}</MenuItem>)}
            </TextField>
            <TextField fullWidth size="small" type="date" label="First test due date" value={form.firstDueDate}
              onChange={(e) => set('firstDueDate', e.target.value)} sx={{ mt: 2 }}
              slotProps={{ inputLabel: { shrink: true } }}
              helperText="Optional. Sets when the first test is due; later tests follow the frequency. Leave blank to schedule from today." />
            <Divider sx={{ my: 2 }} />
            <Typography variant="overline" color="text.secondary">Reminders</Typography>
            <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 2, mt: 1 }}>
              <Box>
                <Typography variant="caption" sx={{ fontWeight: 600, color: 'text.secondary' }}>Remind before</Typography>
                <Box sx={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: 1 }}>
                  <TextField fullWidth size="small" type="number" value={form.reminderStartValue}
                    slotProps={{ htmlInput: { min: 0 } }}
                    onChange={(e) => { setEscTouched(true); set('reminderStartValue', e.target.value); }} />
                  <TextField select fullWidth size="small" value={form.reminderStartUnit}
                    onChange={(e) => { setEscTouched(true); set('reminderStartUnit', e.target.value); }}>
                    <MenuItem value="DAYS">Days</MenuItem><MenuItem value="HOURS">Hours</MenuItem>
                  </TextField>
                </Box>
              </Box>
              <Box>
                <Typography variant="caption" sx={{ fontWeight: 600, color: 'text.secondary' }}>Remind after every</Typography>
                <Box sx={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: 1 }}>
                  <TextField fullWidth size="small" type="number" value={form.reminderRepeatValue}
                    slotProps={{ htmlInput: { min: 0 } }}
                    onChange={(e) => { setEscTouched(true); set('reminderRepeatValue', e.target.value); }} />
                  <TextField select fullWidth size="small" value={form.reminderRepeatUnit}
                    onChange={(e) => { setEscTouched(true); set('reminderRepeatUnit', e.target.value); }}>
                    <MenuItem value="DAYS">Days</MenuItem><MenuItem value="HOURS">Hours</MenuItem>
                  </TextField>
                </Box>
              </Box>
            </Box>
          </>
        )}

        {tab === TABS.ESCALATION && (
          <>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
              {escalation?.isDefault === false && escalation?.policyName
                ? `This control uses its own policy: ${escalation.policyName}.`
                : 'Defaults follow the test frequency. Change anything here to give this control its own rule.'}
            </Typography>
            <Typography variant="overline" color="text.secondary">Ladder (after the due date)</Typography>
            {(form.escLevels || []).slice(0, levelCount).map((level, index) => (
              <Box key={index} sx={{ mt: 2 }}>
                <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                  <Typography variant="caption" sx={{ fontWeight: 600 }}>Level {index + 1}</Typography>
                  {levelCount > 1 && (
                    <Button size="small" color="inherit" sx={{ minWidth: 0, p: 0, fontSize: '0.7rem' }}
                      onClick={() => { setEscTouched(true); removeLevel(index); }}>
                      Remove
                    </Button>
                  )}
                </Box>
                <Box sx={{ display: 'grid', gridTemplateColumns: '2fr 0.8fr 0.8fr', gap: 1 }}>
                  <PersonPicker mode="user" label={`Level ${index + 1} escalate to`} value={level.person}
                    onChange={(p) => { setEscTouched(true); set('escLevels', form.escLevels.map((l, i) => i === index ? { ...l, person: p } : l)); }} />
                  <TextField label="After" fullWidth size="small" type="number" value={level.afterValue}
                    slotProps={{ htmlInput: { min: 0 } }} placeholder="0"
                    onChange={(e) => { setEscTouched(true); set('escLevels', form.escLevels.map((l, i) => i === index ? { ...l, afterValue: e.target.value } : l)); }} />
                  <TextField select label="Unit" fullWidth size="small" value={level.afterUnit}
                    onChange={(e) => { setEscTouched(true); set('escLevels', form.escLevels.map((l, i) => i === index ? { ...l, afterUnit: e.target.value } : l)); }}>
                    <MenuItem value="DAYS">Days</MenuItem><MenuItem value="HOURS">Hours</MenuItem>
                  </TextField>
                </Box>
              </Box>
            ))}
            <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mt: 1 }}>
              <Button size="small" variant="text" disabled={levelCount >= MAX_LEVELS}
                onClick={() => { setEscTouched(true); addLevel(); }}>
                + Add level
              </Button>
              <Typography variant="caption" color="text.secondary" sx={{ ml: 'auto' }}>After the due date.</Typography>
            </Box>
            <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 1 }}>
              An empty “escalate to” falls back to the tester's manager, then the CCO.
            </Typography>
          </>
        )}

        {tab === TABS.RESPONSIBILITY && (
          <>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
              The responsible person performs the test and receives the test link and reminders. The owner is
              the analyst accountable for the control and is copied on those emails.
            </Typography>
            <Box sx={{ mb: 2 }}>
              <Typography variant="caption" sx={{ fontWeight: 600, color: 'text.secondary', display: 'block', mb: 0.5 }}>
                Tester
              </Typography>
              <OwnerPicker value={form.testerOwnerId} onChange={(id) => set('testerOwnerId', id)}
                label="Who performs the test" />
            </Box>
            <Divider sx={{ my: 2 }} />
            <Typography variant="caption" sx={{ fontWeight: 600, color: 'text.secondary', display: 'block', mb: 0.5 }}>
              Control owner
            </Typography>
            <OwnerPicker value={form.controlOwnerId} onChange={(id) => set('controlOwnerId', id)}
              label="Control owner" />
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save} disabled={saving}>
          {saving ? <CircularProgress size={18} sx={{ color: '#fff' }} /> : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
