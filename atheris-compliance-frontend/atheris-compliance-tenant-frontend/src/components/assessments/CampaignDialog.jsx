import { useState } from 'react';
import { Dialog, DialogTitle, DialogContent, DialogActions, Button, TextField, Box, MenuItem, Alert, Stack } from '@mui/material';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';

export default function CampaignDialog({ campaign, onClose, onSaved }) {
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
    plannedStartDate: campaign.plannedStartDate || '',
    responseDeadline: campaign.responseDeadline || '',
    reviewDeadline: campaign.reviewDeadline || '',
    attestationDeadline: campaign.attestationDeadline || '',
  });
  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));
  const [error, setError] = useState('');

  const templatesQuery = useQuery({
    queryKey: ['assessments', 'adopted-templates'],
    queryFn: ({ signal }) => api.assessments.templates({ size: 200 }, { signal }),
  });
  const adopted = (templatesQuery.data?.content || []).filter(
    (t) => t.status === 'APPROVED' || t.source === 'ADOPTED');

  const save = useMutation({
    mutationFn: () => {
      const payload = { ...form, templateId: form.templateId ? Number(form.templateId) : null };
      ['plannedStartDate', 'responseDeadline', 'reviewDeadline', 'attestationDeadline'].forEach((k) => {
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
      <DialogTitle>{editing ? 'Edit campaign' : 'Create campaign'}</DialogTitle>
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
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!form.name.trim() || !form.templateId || save.isPending} onClick={() => save.mutate()}>
          {save.isPending ? 'Saving…' : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
