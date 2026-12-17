import { useEffect, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Alert, Box, Button, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle,
  Divider, FormControlLabel, MenuItem, Radio, RadioGroup, Tab, Tabs, TextField, Typography,
} from '@mui/material';
import MultiPersonPicker from '../common/MultiPersonPicker';
import PersonPicker from '../common/PersonPicker';
import { api } from '../../services/api';

const FREQUENCIES = ['Daily', 'Weekly', 'Monthly', 'Quarterly', 'Semi-Annual', 'Annual', 'Biennial', 'On event'];
const NO_RULE = ['On event'];
const OFFSET_FREQ = ['Monthly', 'Quarterly', 'Semi-Annual', 'Annual'];
const TYPE_TO_LABEL = {
  DAILY: 'Daily', WEEKLY: 'Weekly', MONTHLY: 'Monthly', QUARTERLY: 'Quarterly',
  SEMI_ANNUAL: 'Semi-Annual', ANNUAL: 'Annual', BIENNIAL: 'Biennial', EVENT_DRIVEN: 'On event',
};
const UNITS = [{ value: 'DAYS', label: 'Days' }, { value: 'HOURS', label: 'Hours' }];
const MAX_LEVELS = 3;
const CUSTOM = 'CUSTOM';
const SCHEDULE_TAB = 0;
const RESPONSIBILITY_TAB = 1;
const ESCALATION_TAB = 2;

const norm = (s) => String(s || '').toLowerCase().replace(/[\s_-]/g, '');

function frequencyLabel(item) {
  if (item?.frequencyType && TYPE_TO_LABEL[item.frequencyType]) return TYPE_TO_LABEL[item.frequencyType];
  const f = norm(item?.frequency);
  if (!f) return '';
  return FREQUENCIES.find(l => norm(l) === f) || FREQUENCIES.find(l => f.startsWith(norm(l))) || '';
}

function initialSchedule(item) {
  const frequency = frequencyLabel(item);
  let ruleType = item?.dueRuleType || (item?.daysAfterPeriodEnd != null ? 'OFFSET' : 'DATE');
  if (frequency === 'Biennial') ruleType = 'DATE';
  return {
    frequency,
    ruleType,
    firstDueDate: item?.firstDueDate || '',
    daysAfterPeriodEnd: item?.daysAfterPeriodEnd != null ? String(item.daysAfterPeriodEnd) : '',
    externalDueDate: item?.currentExternalDueDate || '',
  };
}

function validateSchedule(form) {
  if (!form.frequency) return 'Choose a frequency.';
  if (NO_RULE.includes(form.frequency)) return '';
  if (form.ruleType === 'DATE') return form.firstDueDate ? '' : 'Enter the first due date.';
  if (form.ruleType === 'OFFSET') {
    if (!OFFSET_FREQ.includes(form.frequency)) return `Days after period end is not available for ${form.frequency} returns.`;
    const d = Number(form.daysAfterPeriodEnd);
    if (form.daysAfterPeriodEnd === '' || !Number.isInteger(d)) return 'Enter the days after period end.';
    const max = form.frequency === 'Monthly' ? 28 : 365;
    if (d < 1 || d > max) return `Days after period end must be between 1 and ${max} for ${form.frequency} returns.`;
    return '';
  }
  return 'Choose a due rule.';
}

function scheduleBody(form) {
  if (NO_RULE.includes(form.frequency)) {
    return { frequency: form.frequency, ruleType: null, firstDueDate: null, daysAfterPeriodEnd: null };
  }
  const externalDueDate = form.externalDueDate || null;
  if (form.ruleType === 'DATE') {
    return { frequency: form.frequency, ruleType: 'DATE', firstDueDate: form.firstDueDate, daysAfterPeriodEnd: null, externalDueDate };
  }
  return {
    frequency: form.frequency, ruleType: 'OFFSET', firstDueDate: null,
    daysAfterPeriodEnd: Number(form.daysAfterPeriodEnd), externalDueDate,
  };
}

function toPersonObjects(names) {
  return (names || [])
    .map(n => (typeof n === 'string' ? { email: '', fullName: n } : n))
    .filter(p => p && (p.fullName || p.email));
}

function initialResponsibility(item) {
  const names = item?.responsiblePersons?.length
    ? item.responsiblePersons
    : (item?.responsiblePerson ? [item.responsiblePerson] : []);
  return { persons: toPersonObjects(names) };
}

function responsibilityBody(people, owner) {
  const body = {
    responsiblePersons: (people.persons || []).map(p => p.fullName || p.email).filter(Boolean),
  };
  if (owner?.userId) {
    body.returnOwnerUserId = Number(owner.userId);
    body.returnOwnerName = owner.fullName || owner.email || null;
  } else if (owner?.email) {
    body.returnOwnerName = owner.fullName || 'Compliance Team';
    body.returnOwnerEmail = owner.email;
  }
  return body;
}

function toEscalationForm(escalation) {
  const levels = escalation?.levels?.length
    ? escalation.levels
    : [{ levelNo: 1, afterValue: 0, afterUnit: 'DAYS', targetType: 'ASSIGNEE' }];
  return {
    reminderStartValue: escalation?.reminderStartValue ?? 10,
    reminderStartUnit: escalation?.reminderStartUnit || 'DAYS',
    reminderRepeatValue: escalation?.reminderRepeatValue ?? 2,
    reminderRepeatUnit: escalation?.reminderRepeatUnit || 'DAYS',
    levels: levels.map((l) => ({
      afterValue: l.afterValue ?? 0,
      afterUnit: l.afterUnit || 'DAYS',
      targetType: l.targetType || 'MANAGER',
      person: l.targetType === 'PERSON'
        ? { fullName: l.targetName || '', email: l.targetEmail || '', userId: l.targetUserId ?? null }
        : null,
    })),
  };
}

function toLevels(levels) {
  return levels.map((l) => {
    const row = { afterValue: Number(l.afterValue || 0), afterUnit: l.afterUnit };
    if (l.person && (l.person.email || l.person.userId)) {
      return { ...row, targetType: 'PERSON', targetUserId: l.person.userId ? Number(l.person.userId) : null,
        targetName: l.person.fullName || null, targetEmail: l.person.email || null };
    }
    if (l.targetType === 'ROLE' || l.targetType === 'CCO') return { ...row, targetType: 'ROLE', targetRole: 'CCO' };
    return { ...row, targetType: l.targetType || 'MANAGER' };
  });
}

export default function ReturnEditDialog({ open, item, canEditSchedule, onClose, onSaved, onSnackbar }) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useState(canEditSchedule ? 0 : 1);
  const [schedule, setSchedule] = useState(() => initialSchedule(item));
  const [people, setPeople] = useState(() => initialResponsibility(item));
  const [owner, setOwner] = useState(null);
  const [escalation, setEscalation] = useState(null);
  const [levelCount, setLevelCount] = useState(1);
  const [policyChoice, setPolicyChoice] = useState(CUSTOM);
  const [active, setActive] = useState(item?.active ?? true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const returnId = item?.returnId;

  const usersQuery = useQuery({
    queryKey: ['users', 'active'],
    queryFn: () => api.users.list(''),
    enabled: open,
  });

  const complianceQuery = useQuery({
    queryKey: ['settings', 'compliance'],
    queryFn: ({ signal }) => api.settings.compliance({ signal }),
    enabled: open,
  });
  const complianceTeamEmail = complianceQuery.data?.complianceTeamEmail || '';

  const templatesQuery = useQuery({
    queryKey: ['escalation', 'policies', 'RETURN', 'templates'],
    queryFn: ({ signal }) => api.escalation.policies('RETURN', { defaultsOnly: true }, { signal }),
    enabled: open,
  });
  const templates = templatesQuery.data || [];

  const escalationQuery = useQuery({
    queryKey: ['returns', 'escalation', String(returnId)],
    queryFn: ({ signal }) => api.returns.escalation(returnId, { signal }),
    enabled: open && returnId != null,
  });

  useEffect(() => {
    if (!open) return;
    setTab(canEditSchedule ? 0 : 1);
    setSchedule(initialSchedule(item));
    setPeople(initialResponsibility(item));
    setActive(item?.active ?? true);
    setError('');
  }, [open, item, canEditSchedule]);

  useEffect(() => {
    if (!open) return;
    const match = (usersQuery.data || [])
      .find(u => String(u.userId) === String(item?.returnOwnerUserId));
    if (match) setOwner({ email: match.email, fullName: match.fullName, userId: match.userId });
    else if (item?.returnOwnerEmail) setOwner({ email: item.returnOwnerEmail, fullName: item.returnOwnerName || 'Compliance Team', userId: null });
    else if (complianceTeamEmail) setOwner({ email: complianceTeamEmail, fullName: 'Compliance Team', userId: null });
    else setOwner(null);
  }, [open, item?.returnOwnerUserId, item?.returnOwnerEmail, item?.returnOwnerName, usersQuery.data, complianceTeamEmail]);

  useEffect(() => {
    if (!open || !escalationQuery.data) return;
    setEscalation(toEscalationForm(escalationQuery.data));
    setLevelCount(1);
  }, [open, escalationQuery.data]);

  useEffect(() => {
    if (!open) return;
    const current = item?.escalationPolicyId;
    const isTemplate = current != null && templates.some(t => String(t.policyId) === String(current));
    setPolicyChoice(isTemplate ? String(current) : CUSTOM);
  }, [open, item?.escalationPolicyId, templates]);

  const setS = (k, v) => setSchedule((f) => ({ ...f, [k]: v }));
  const setE = (k, v) => setEscalation((f) => ({ ...f, [k]: v }));
  const setLevel = (index, key, value) => setEscalation((f) => ({
    ...f, levels: f.levels.map((l, i) => (i === index ? { ...l, [key]: value } : l)),
  }));

  const addLevel = () => {
    const next = Math.min(levelCount + 1, MAX_LEVELS);
    if (next <= levelCount) return;
    if (!escalation || escalation.levels.length < next) {
      setEscalation((f) => ({ ...f, levels: [...f.levels,
        { afterValue: 3, afterUnit: 'DAYS', targetType: 'MANAGER', person: null }] }));
    }
    setLevelCount(next);
  };

  const removeLevel = (index) => {
    setEscalation((f) => ({ ...f, levels: f.levels.filter((_, i) => i !== index) }));
    setLevelCount((n) => Math.max(1, n - 1));
  };

  const showRule = schedule.frequency && !NO_RULE.includes(schedule.frequency);

  async function save() {
    setError('');
    if (canEditSchedule) {
      const msg = validateSchedule(schedule);
      if (msg) { setError(msg); setTab(0); return; }
    }
    const peopleBody = responsibilityBody(people, owner);
    const peopleBefore = responsibilityBody(initialResponsibility(item),
      item?.returnOwnerUserId
        ? { userId: item.returnOwnerUserId, fullName: item.returnOwnerName || '' }
        : (item?.returnOwnerEmail
          ? { email: item.returnOwnerEmail, fullName: item.returnOwnerName || 'Compliance Team' }
          : null));
    const peopleChanged = JSON.stringify(peopleBody) !== JSON.stringify(peopleBefore);
    const activeChanged = active !== (item?.active ?? true);
    if (peopleChanged && !peopleBody.responsiblePersons.length) {
      setError('Select at least one responsible person.');
      setTab(RESPONSIBILITY_TAB);
      return;
    }
    setSaving(true);
    try {
      if (canEditSchedule) {
        const body = scheduleBody(schedule);
        const before = scheduleBody(initialSchedule(item));
        const promoteToUser = item?.dueDateSource !== 'user' && body.ruleType != null;
        if (JSON.stringify(body) !== JSON.stringify(before) || promoteToUser) {
          await api.returns.updateSchedule(returnId, body);
        }
      }
      if (peopleChanged) {
        await api.returns.update(returnId, peopleBody);
      }
      if (policyChoice === CUSTOM) {
        if (!escalation) throw new Error('Escalation values are still loading.');
        await api.returns.updateEscalation(returnId, {
          reminderStartValue: escalation.reminderStartValue === '' ? null : Number(escalation.reminderStartValue),
          reminderStartUnit: escalation.reminderStartUnit,
          reminderRepeatValue: escalation.reminderRepeatValue === '' ? null : Number(escalation.reminderRepeatValue),
          reminderRepeatUnit: escalation.reminderRepeatUnit,
          levels: toLevels(escalation.levels.slice(0, levelCount)),
        });
      } else {
        await api.returns.updateEscalationPolicy(returnId, Number(policyChoice));
      }
      if (activeChanged) {
        await api.returns.setActive(returnId, active);
      }
      queryClient.invalidateQueries({ queryKey: ['returns'] });
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      onSaved?.();
      onClose();
    } catch (e) {
      const msg = e.message || 'Failed to save the return.';
      setError(msg);
      onSnackbar?.(msg);
    } finally { setSaving(false); }
  }

  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Edit return</DialogTitle>
      <DialogContent sx={{ '&&': { pt: 1 } }}>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        <TextField select fullWidth size="small" label="Status" value={active ? 'Active' : 'Inactive'}
          onChange={e => setActive(e.target.value === 'Active')} sx={{ mb: 2 }}>
          <MenuItem value="Active">Active</MenuItem>
          <MenuItem value="Inactive">Inactive</MenuItem>
        </TextField>
        {canEditSchedule && (
          <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mb: 2, borderBottom: 1, borderColor: 'divider' }}>
            <Tab label="Schedule" />
            <Tab label="Responsibility" />
            <Tab label="Escalation" />
          </Tabs>
        )}

        {canEditSchedule && tab === SCHEDULE_TAB && (
          <>
            <TextField select fullWidth size="small" label="Frequency" value={schedule.frequency}
              onChange={e => setS('frequency', e.target.value)} sx={{ mb: 2 }}>
              <MenuItem value=""><em>None</em></MenuItem>
              {FREQUENCIES.map(f => <MenuItem key={f} value={f}>{f}</MenuItem>)}
            </TextField>
            {item?.deadlineText && (
              <Alert severity="info" sx={{ mb: 2 }}>
                Regulator's wording: “{item.deadlineText}”
              </Alert>
            )}
            {showRule && (
              <>
                <Typography variant="caption" sx={{ fontWeight: 600, color: 'text.secondary' }}>When is it due?</Typography>
                <RadioGroup row value={schedule.ruleType} onChange={e => setS('ruleType', e.target.value)} sx={{ mb: 1 }}>
                  <FormControlLabel value="DATE" control={<Radio size="small" />} label="Fixed date" />
                  <FormControlLabel value="OFFSET" control={<Radio size="small" />} label="Days after period end"
                    disabled={!OFFSET_FREQ.includes(schedule.frequency)} />
                </RadioGroup>
                {schedule.ruleType === 'DATE' ? (
                  <TextField fullWidth size="small" type="date" label="First due date" value={schedule.firstDueDate}
                    onChange={e => setS('firstDueDate', e.target.value)}
                    helperText={NO_RULE.includes(schedule.frequency) ? undefined
                      : `The next due date — ${schedule.frequency.toLowerCase()} periods ride the cycle from this date.`}
                    slotProps={{ inputLabel: { shrink: true } }} sx={{ mb: 2 }} />
                ) : (
                  <TextField fullWidth size="small" type="number" label="Days after period end"
                    value={schedule.daysAfterPeriodEnd}
                    onChange={e => setS('daysAfterPeriodEnd', e.target.value)}
                    helperText="e.g. 10 → due the 10th day of the following month."
                    sx={{ mb: 2 }} />
                )}
                <TextField fullWidth size="small" type="date" label="External due date (regulator)"
                  value={schedule.externalDueDate}
                  onChange={e => setS('externalDueDate', e.target.value)}
                  helperText="The regulator's/statutory deadline for the current period. Leave blank to match the current due date."
                  slotProps={{ inputLabel: { shrink: true } }} sx={{ mb: 2 }} />
              </>
            )}
            {schedule.frequency === 'On event' && (
              <Alert severity="info" sx={{ mb: 2 }}>
                The deadline is anchored to the event — configure the trigger on the return.
              </Alert>
            )}
            {policyChoice === CUSTOM && escalation && (
              <>
                <Divider sx={{ my: 2 }} />
                <Typography variant="overline" color="text.secondary">Reminders</Typography>
                <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 2, mt: 1 }}>
                  <Box>
                    <Typography variant="caption" sx={{ display: 'block', mb: 0.5, fontWeight: 600, color: 'text.secondary' }}>
                      Remind before
                    </Typography>
                    <Box sx={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: 1 }}>
                      <TextField fullWidth size="small" type="number" value={escalation.reminderStartValue}
                        slotProps={{ htmlInput: { min: 0 } }}
                        onChange={(e) => setE('reminderStartValue', e.target.value)} />
                      <TextField select fullWidth size="small" value={escalation.reminderStartUnit}
                        onChange={(e) => setE('reminderStartUnit', e.target.value)}>
                        {UNITS.map((u) => <MenuItem key={u.value} value={u.value}>{u.label}</MenuItem>)}
                      </TextField>
                    </Box>
                  </Box>
                  <Box>
                    <Typography variant="caption" sx={{ display: 'block', mb: 0.5, fontWeight: 600, color: 'text.secondary' }}>
                      Remind after every
                    </Typography>
                    <Box sx={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: 1 }}>
                      <TextField fullWidth size="small" type="number" value={escalation.reminderRepeatValue}
                        slotProps={{ htmlInput: { min: 0 } }}
                        onChange={(e) => setE('reminderRepeatValue', e.target.value)} />
                      <TextField select fullWidth size="small" value={escalation.reminderRepeatUnit}
                        onChange={(e) => setE('reminderRepeatUnit', e.target.value)}>
                        {UNITS.map((u) => <MenuItem key={u.value} value={u.value}>{u.label}</MenuItem>)}
                      </TextField>
                    </Box>
                  </Box>
                </Box>
              </>
            )}
          </>
        )}

        {canEditSchedule && tab === ESCALATION_TAB && (
          <>
            <TextField select fullWidth size="small" label="Escalation policy" value={policyChoice}
              onChange={e => setPolicyChoice(e.target.value)} sx={{ mb: 2 }}>
              <MenuItem value={CUSTOM}>Custom for this return (edit the ladder)</MenuItem>
              {templates.map(t => (
                <MenuItem key={t.policyId} value={String(t.policyId)}>
                  {t.name}{t.frequencyScope ? ` (${t.frequencyScope.toLowerCase()})` : ''}
                </MenuItem>
              ))}
            </TextField>
            {policyChoice !== CUSTOM ? (
              <Typography variant="body2" color="text.secondary">
                This return follows a shared template — edit it in Settings → Notifications, or choose
                “Custom for this return” to give this return its own ladder.
              </Typography>
            ) : !escalation ? (
              <Box sx={{ display: 'flex', justifyContent: 'center', py: 3 }}><CircularProgress size={22} /></Box>
            ) : (
              <>
                <Typography variant="overline" color="text.secondary">Ladder (after the due date)</Typography>
                {escalation.levels.slice(0, levelCount).map((level, index) => (
                  <Box key={index} sx={{ mb: 1.5 }}>
                    <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                      <Typography variant="caption" sx={{ fontWeight: 600 }}>Level {index + 1}</Typography>
                      {levelCount > 1 && (
                        <Button size="small" color="inherit" sx={{ minWidth: 0, p: 0, fontSize: '0.7rem' }}
                          onClick={() => removeLevel(index)}>
                          Remove
                        </Button>
                      )}
                    </Box>
                    <Box sx={{ display: 'grid', gridTemplateColumns: '2fr 1fr 1fr', gap: 1 }}>
                      <PersonPicker mode="user" label={`Level ${index + 1} escalate to`} value={level.person}
                        onChange={(p) => setLevel(index, 'person', p)} />
                      <TextField label="After" fullWidth size="small" type="number" value={level.afterValue}
                        slotProps={{ htmlInput: { min: 0 } }}
                        onChange={(e) => setLevel(index, 'afterValue', e.target.value)} />
                      <TextField select label="Unit" fullWidth size="small" value={level.afterUnit}
                        onChange={(e) => setLevel(index, 'afterUnit', e.target.value)}>
                        {UNITS.map((u) => <MenuItem key={u.value} value={u.value}>{u.label}</MenuItem>)}
                      </TextField>
                    </Box>
                  </Box>
                ))}
                <Button size="small" variant="text" disabled={levelCount >= MAX_LEVELS} onClick={addLevel}>
                  + Add level
                </Button>
                <Typography variant="caption" color="text.secondary">
                  An empty “escalate to” falls back to the responsible person's manager, then the CCO.
                </Typography>
              </>
            )}
          </>
        )}

        {canEditSchedule && tab === RESPONSIBILITY_TAB && (
          <>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
              The responsible person receives the filing request and submits the data; the owner is copied
              and sees the return in their work queue.
            </Typography>
            <Box sx={{ mb: 2 }}>
              <MultiPersonPicker label="Filer" value={people.persons}
                onChange={(list) => setPeople({ persons: list })} />
            </Box>
            <PersonPicker mode="user" label="Return owner" value={owner} onChange={setOwner}
              helperText="Directory users can be responsible persons; the owner must be a platform user." />
            {owner && !owner.userId && (
              <Typography variant="caption" color="text.secondary">
                Defaults to the compliance team ({owner.email})
              </Typography>
            )}
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save} disabled={saving}>{saving ? 'Saving…' : 'Save'}</Button>
      </DialogActions>
    </Dialog>
  );
}
