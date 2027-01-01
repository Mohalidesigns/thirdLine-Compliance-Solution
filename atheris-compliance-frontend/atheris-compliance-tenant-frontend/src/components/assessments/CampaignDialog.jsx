import { useState } from 'react';
import { Dialog, DialogTitle, DialogContent, DialogActions, Button, TextField, Box, MenuItem, Alert, Stack, Checkbox, ListItemText, FormControlLabel } from '@mui/material';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';

export default function CampaignDialog({ campaign, activeTemplates = [], onClose, onSaved }) {
  const qc = useQueryClient();
  const editing = !!campaign.campaignId;
  const [form, setForm] = useState({
    name: campaign.name || '',
    description: campaign.description || '',
    purpose: campaign.purpose || '',
    assessmentType: campaign.assessmentType || '',
    framework: campaign.framework || '',
    assessmentPeriod: campaign.assessmentPeriod || '',
    templateId: campaign.templateId ? String(campaign.templateId) : '',
    respondentIds: campaign.respondents?.userIds?.map(String) || [],
    reviewerUserId: campaign.settings?.reviewerUserId ? String(campaign.settings.reviewerUserId) : '',
    departmentId: campaign.scope?.departmentId ? String(campaign.scope.departmentId) : '',
    teamId: campaign.scope?.teamId ? String(campaign.scope.teamId) : '',
    notApplicableAllowed: campaign.settings?.notApplicableAllowed ?? true,
    partialCompletionAllowed: campaign.settings?.partialCompletionAllowed ?? false,
    evidenceRequired: campaign.settings?.evidenceRequired ?? true,
    plannedStartDate: campaign.plannedStartDate || '',
    responseDeadline: campaign.responseDeadline || '',
    reviewDeadline: campaign.reviewDeadline || '',
  });
  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));
  const [error, setError] = useState('');

  const orgQuery = useQuery({
    queryKey: ['org', 'tree'],
    queryFn: ({ signal }) => api.org.tree({ signal }),
  });
  const adopted = activeTemplates.filter((t) => t.adopted && !t.pendingApproval);
  const departments = orgQuery.data?.departments || [];
  const selectedDepartment = departments.find((n) => String(n.department.departmentId) === form.departmentId);
  const teams = selectedDepartment?.teams || [];
  const allUsers = orgQuery.data?.users || [];
  const users = allUsers.filter((person) => {
    if (!person.departmentId) return !form.departmentId && !form.teamId;
    if (form.departmentId && String(person.departmentId) !== form.departmentId) return false;
    if (form.teamId && String(person.teamId) !== form.teamId) return false;
    return true;
  });
  const selectedUsers = allUsers.filter((person) => form.respondentIds.includes(String(person.userId)));
  const outOfScopeRespondents = selectedUsers.filter((person) => {
    if (!form.departmentId && !form.teamId) return false;
    return (form.departmentId && String(person.departmentId) !== form.departmentId)
      || (form.teamId && String(person.teamId) !== form.teamId);
  });
  const changeDepartment = (value) => {
    setForm((f) => {
      const kept = f.respondentIds.filter((id) => {
        const person = allUsers.find((p) => String(p.userId) === id);
        if (!person) return false;
        if (!value) return true;
        return String(person.departmentId) === value;
      });
      return { ...f, departmentId: value, teamId: '', respondentIds: kept };
    });
  };
  const changeTeam = (value) => {
    setForm((f) => {
      const kept = f.respondentIds.filter((id) => {
        const person = allUsers.find((p) => String(p.userId) === id);
        if (!person) return false;
        if (!value) return true;
        return String(person.teamId) === value;
      });
      return { ...f, teamId: value, respondentIds: kept };
    });
  };

  const save = useMutation({
    mutationFn: () => {
      const payload = { ...form, templateId: form.templateId ? Number(form.templateId) : null,
        respondents: { ...(campaign.respondents || {}), userIds: form.respondentIds.map(Number) },
        scope: { ...(campaign.scope || {}), departmentId: form.departmentId ? Number(form.departmentId) : null, teamId: form.teamId ? Number(form.teamId) : null },
        settings: { ...(campaign.settings || {}), reviewerUserId: form.reviewerUserId ? Number(form.reviewerUserId) : null,
          notApplicableAllowed: form.notApplicableAllowed,
          partialCompletionAllowed: form.partialCompletionAllowed, evidenceRequired: form.evidenceRequired } };
       ['respondentIds', 'reviewerUserId', 'departmentId', 'teamId', 'notApplicableAllowed', 'partialCompletionAllowed', 'evidenceRequired'].forEach((k) => delete payload[k]);
      ['plannedStartDate', 'responseDeadline', 'reviewDeadline'].forEach((k) => {
        if (!payload[k]) payload[k] = null;
      });
      return editing ? api.assessments.updateCampaign(campaign.campaignId, payload)
        : api.assessments.createCampaign(payload);
    },
    onSuccess: () => onSaved(),
    onError: (e) => setError(e.message || 'Could not save the campaign.'),
  });

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>{editing ? 'Edit assessment' : 'Start assessment'}</DialogTitle>
      <DialogContent dividers>
        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField label="Campaign name" required value={form.name} onChange={(e) => set('name', e.target.value)} />
          <TextField select label="Adopted template" required value={form.templateId} onChange={(e) => set('templateId', e.target.value)}
            helperText="Only CCO-approved (adopted) templates can be used">
            <MenuItem value="">Select a template</MenuItem>
            {adopted.map((t) => <MenuItem key={t.templateId} value={String(t.templateId)}>{t.name}</MenuItem>)}
          </TextField>
          <TextField label="Purpose" value={form.purpose} onChange={(e) => set('purpose', e.target.value)} />
          <TextField select label="Department scope" required value={form.departmentId} onChange={(e) => changeDepartment(e.target.value)}
            helperText="Pick the department first — respondents are chosen from within it">
            <MenuItem value="">Whole organisation</MenuItem>
            {departments.map((n) => <MenuItem key={n.department.departmentId} value={String(n.department.departmentId)}>{n.department.name}</MenuItem>)}
          </TextField>
          {form.departmentId && <TextField select label="Unit scope" value={form.teamId} onChange={(e) => changeTeam(e.target.value)}>
            <MenuItem value="">All units in department</MenuItem>
            {teams.map((n) => <MenuItem key={n.team.teamId} value={String(n.team.teamId)}>{n.team.name}</MenuItem>)}
          </TextField>}
          <TextField select SelectProps={{ multiple: true, renderValue: (values) => values.map((id) => allUsers.find((person) => String(person.userId) === id)?.fullName || id).join(', ') }} label="Respondents" value={form.respondentIds}
            onChange={(e) => set('respondentIds', e.target.value)}
            disabled={!form.departmentId && users.length === 0}
            helperText={`${users.length} user${users.length === 1 ? '' : 's'} in the selected scope — each completes an individual self-assessment`}>
            {users.map((person) => <MenuItem key={person.userId} value={String(person.userId)}>
              <Checkbox checked={form.respondentIds.includes(String(person.userId))} />
              <ListItemText primary={person.fullName || person.email} secondary={person.departmentName || person.email} />
            </MenuItem>)}
          </TextField>
          <TextField select label="Compliance reviewer" value={form.reviewerUserId} onChange={(e) => set('reviewerUserId', e.target.value)}>
            <MenuItem value="">CCO review queue</MenuItem>
            {allUsers.map((person) => <MenuItem key={person.userId} value={String(person.userId)}>{person.fullName} · {person.jobTitle || person.role}</MenuItem>)}
          </TextField>
          {outOfScopeRespondents.length > 0 && <Alert severity="error">These respondents are outside the selected scope: {outOfScopeRespondents.map((u) => u.fullName).join(', ')}. Adjust the scope or respondent list.</Alert>}
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <TextField label="Type" sx={{ flex: '1 1 200px' }} value={form.assessmentType} onChange={(e) => set('assessmentType', e.target.value)} />
            <TextField label="Framework" sx={{ flex: '1 1 200px' }} value={form.framework} onChange={(e) => set('framework', e.target.value)} />
            <TextField label="Period" sx={{ flex: '1 1 200px' }} value={form.assessmentPeriod} onChange={(e) => set('assessmentPeriod', e.target.value)} placeholder="e.g. Q1 2027" />
          </Box>
          <TextField label="Description" multiline minRows={2} value={form.description} onChange={(e) => set('description', e.target.value)} />
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <TextField label="Planned start" type="date" sx={{ flex: '1 1 200px' }} InputLabelProps={{ shrink: true }} value={form.plannedStartDate} onChange={(e) => set('plannedStartDate', e.target.value)} />
            <TextField label="Response deadline" type="date" sx={{ flex: '1 1 200px' }} InputLabelProps={{ shrink: true }} value={form.responseDeadline} onChange={(e) => set('responseDeadline', e.target.value)} />
            <TextField label="Review deadline" type="date" sx={{ flex: '1 1 200px' }} InputLabelProps={{ shrink: true }} value={form.reviewDeadline} onChange={(e) => set('reviewDeadline', e.target.value)} />
          </Box>
          <Stack spacing={0.5}>
            <ListItemText primary="Assessment rules" secondary={`Scope: ${selectedDepartment?.department.name || 'Whole organisation'}${form.teamId ? ` · ${teams.find((n) => String(n.team.teamId) === form.teamId)?.team.name || ''}` : ''}.`} />
            <FormControlLabel control={<Checkbox checked={form.notApplicableAllowed} onChange={(e) => set('notApplicableAllowed', e.target.checked)} />} label="Allow Not Applicable responses" />
            <FormControlLabel control={<Checkbox checked={form.partialCompletionAllowed} onChange={(e) => set('partialCompletionAllowed', e.target.checked)} />} label="Allow partial submission" />
            <FormControlLabel control={<Checkbox checked={form.evidenceRequired} onChange={(e) => set('evidenceRequired', e.target.checked)} />} label="Require evidence where questions specify it" />
          </Stack>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!form.name.trim() || !form.templateId || !form.respondentIds.length
          || outOfScopeRespondents.length > 0 || save.isPending} onClick={() => save.mutate()}>
          {save.isPending ? 'Saving…' : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
