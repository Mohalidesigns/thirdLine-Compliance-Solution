import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, TextField, Box, MenuItem, Stack, Alert,
} from '@mui/material';
import { api } from '../../services/api';

const KIND_OPTIONS = [
  { value: 'STANDARD', label: 'Standard' },
  { value: 'INTERNAL_POLICY', label: 'Internal Policy' },
  { value: 'PROCESS', label: 'Process' },
];

export default function CreateSourceDialog({ source, initialKind, onClose, onSaved }) {
  const qc = useQueryClient();
  const editing = !!source?.sourceId;
  const [form, setForm] = useState({
    kind: source?.kind || initialKind || 'INTERNAL_POLICY',
    name: source?.name || '',
    code: source?.code || '',
    theme: source?.theme || '',
    issuer: source?.issuer || '',
    jurisdiction: source?.jurisdiction || '',
    versionLabel: source?.versionLabel || '',
    sourceUrl: source?.sourceUrl || '',
    description: source?.description || '',
  });
  const [error, setError] = useState('');
  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));

  const save = useMutation({
    mutationFn: () => (editing ? api.sources.update(source.sourceId, form) : api.sources.create(form)),
    onSuccess: (saved) => { qc.invalidateQueries({ queryKey: ['sources'] }); onSaved(saved); },
    onError: (e) => setError(e.message || 'Could not save the source.'),
  });

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>{editing ? 'Edit source' : 'New source'}</DialogTitle>
      <DialogContent dividers>
        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <TextField select label="Kind" size="small" sx={{ minWidth: 200 }} value={form.kind}
              disabled={editing} onChange={(e) => set('kind', e.target.value)}>
              {KIND_OPTIONS.map((k) => <MenuItem key={k.value} value={k.value}>{k.label}</MenuItem>)}
            </TextField>
            <TextField label="Code" size="small" sx={{ width: 180 }} value={form.code}
              onChange={(e) => set('code', e.target.value)} />
          </Box>
          <TextField label="Name" required fullWidth value={form.name} onChange={(e) => set('name', e.target.value)} />
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <TextField label="Theme" size="small" sx={{ flex: '1 1 200px' }} value={form.theme}
              onChange={(e) => set('theme', e.target.value)} placeholder="e.g. Cybersecurity" />
            <TextField label="Issuer" size="small" sx={{ flex: '1 1 220px' }} value={form.issuer}
              onChange={(e) => set('issuer', e.target.value)} />
          </Box>
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <TextField label="Jurisdiction" size="small" sx={{ flex: '1 1 160px' }} value={form.jurisdiction}
              onChange={(e) => set('jurisdiction', e.target.value)} />
            <TextField label="Version" size="small" sx={{ width: 140 }} value={form.versionLabel}
              onChange={(e) => set('versionLabel', e.target.value)} />
          </Box>
          <TextField label="Source URL" size="small" fullWidth value={form.sourceUrl}
            onChange={(e) => set('sourceUrl', e.target.value)} />
          <TextField label="Description" multiline minRows={2} value={form.description}
            onChange={(e) => set('description', e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!form.name.trim() || save.isPending} onClick={() => save.mutate()}>
          {save.isPending ? 'Saving…' : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
