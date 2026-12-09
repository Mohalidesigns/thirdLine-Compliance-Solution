import { useMemo, useState } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, TextField, Box, MenuItem,
  FormControlLabel, Checkbox, Chip, IconButton, Tooltip, Typography, Alert, Stack,
} from '@mui/material';
import { PlusIcon, TrashIcon, LinkIcon } from 'shared';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import LinkObligationsPicker from '../modals/LinkObligationsPicker';
import LinkControlsPicker from '../modals/LinkControlsPicker';

const RESPONSE_TYPES = [
  { value: 'YES_NO', label: 'Yes / No' },
  { value: 'YES_NO_PARTIAL', label: 'Yes / No / Partially' },
  { value: 'MULTIPLE_CHOICE', label: 'Multiple choice' },
  { value: 'SINGLE_CHOICE', label: 'Single choice' },
  { value: 'FREE_TEXT', label: 'Free text' },
  { value: 'NUMERIC', label: 'Numeric' },
  { value: 'DATE', label: 'Date' },
  { value: 'EVIDENCE_ONLY', label: 'Evidence only' },
];

const CHOICE_TYPES = ['MULTIPLE_CHOICE', 'SINGLE_CHOICE'];

export default function QuestionDialog({ question, themes, writable, onClose, onSaved }) {
  const qc = useQueryClient();
  const editing = !!question.questionId;
  const [form, setForm] = useState({
    code: question.code || '',
    text: question.text || '',
    guidance: question.guidance || '',
    themeId: question.themeId ? String(question.themeId) : '',
    responseType: question.responseType || 'YES_NO',
    isMandatory: question.isMandatory ?? true,
    evidenceRequired: question.evidenceRequired ?? false,
    commentRequired: question.commentRequired ?? false,
    weight: question.weight ?? 1,
    status: question.status || 'Active',
    linkedObligationId: question.linkedObligationId || null,
    linkedControlId: question.linkedControlId || null,
  });
  const [options, setOptions] = useState(question.options || []);
  const [newOption, setNewOption] = useState('');
  const [newTheme, setNewTheme] = useState('');
  const [showNewTheme, setShowNewTheme] = useState(false);
  const [oblPicker, setOblPicker] = useState(false);
  const [ctlPicker, setCtlPicker] = useState(false);
  const [error, setError] = useState('');

  const set = (key, value) => setForm((f) => ({ ...f, [key]: value }));

  const themeList = useMemo(() => themes || [], [themes]);
  const selectedThemeName = themeList.find((t) => String(t.themeId) === form.themeId)?.name;

  const createTheme = useMutation({
    mutationFn: (name) => api.assessments.createTheme({ name }),
    onSuccess: (created) => {
      qc.invalidateQueries({ queryKey: ['assessments', 'themes'] });
      set('themeId', String(created.themeId));
      setNewTheme('');
      setShowNewTheme(false);
    },
    onError: (e) => setError(e.message || 'Could not create the theme.'),
  });

  const save = useMutation({
    mutationFn: () => {
      const payload = {
        ...form,
        themeId: form.themeId ? parseInt(form.themeId, 10) : null,
        weight: parseInt(form.weight, 10) || 1,
        options: CHOICE_TYPES.includes(form.responseType) ? options : null,
      };
      return editing
        ? api.assessments.updateQuestion(question.questionId, payload)
        : api.assessments.createQuestion(payload);
    },
    onSuccess: () => onSaved(),
    onError: (e) => setError(e.message || 'Could not save the question.'),
  });

  const addOption = () => {
    const v = newOption.trim();
    if (!v || options.includes(v)) return;
    setOptions((o) => [...o, v]);
    setNewOption('');
  };

  return (
    <>
      <Dialog open onClose={onClose} fullWidth maxWidth="sm">
        <DialogTitle>{editing ? 'Edit question' : 'New question'}</DialogTitle>
        <DialogContent dividers>
          {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField label="Question text" value={form.text} multiline minRows={2} required fullWidth
              onChange={(e) => set('text', e.target.value)} />
            <TextField label="Guidance" value={form.guidance} multiline minRows={2} fullWidth
              onChange={(e) => set('guidance', e.target.value)} />
            <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
              <TextField label="Code" size="small" value={form.code} sx={{ width: 160 }}
                onChange={(e) => set('code', e.target.value)} />
              <TextField select label="Theme" size="small" sx={{ minWidth: 200 }} value={form.themeId}
                onChange={(e) => set('themeId', e.target.value)}>
                <MenuItem value="">None</MenuItem>
                {themeList.map((t) => <MenuItem key={t.themeId} value={String(t.themeId)}>{t.name}</MenuItem>)}
              </TextField>
              <Button size="small" startIcon={<PlusIcon size={16} />} onClick={() => setShowNewTheme((s) => !s)}>
                Add theme
              </Button>
            </Box>
            {showNewTheme && (
              <Box sx={{ display: 'flex', gap: 1, alignItems: 'center' }}>
                <TextField label="New theme name" size="small" value={newTheme} onChange={(e) => setNewTheme(e.target.value)} />
                <Button size="small" variant="contained" disabled={!newTheme.trim() || createTheme.isPending}
                  onClick={() => createTheme.mutate(newTheme.trim())}>
                  Create
                </Button>
              </Box>
            )}
            <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap', alignItems: 'center' }}>
              <TextField select label="Response type" size="small" sx={{ minWidth: 200 }} value={form.responseType}
                onChange={(e) => set('responseType', e.target.value)}>
                {RESPONSE_TYPES.map((t) => <MenuItem key={t.value} value={t.value}>{t.label}</MenuItem>)}
              </TextField>
              <TextField label="Weight" size="small" type="number" sx={{ width: 120 }} value={form.weight}
                onChange={(e) => set('weight', e.target.value)} />
              {editing && (
                <TextField select label="Status" size="small" sx={{ minWidth: 150 }} value={form.status}
                  onChange={(e) => set('status', e.target.value)}>
                  <MenuItem value="Active">Active</MenuItem>
                  <MenuItem value="Archived">Archived</MenuItem>
                </TextField>
              )}
            </Box>
            {CHOICE_TYPES.includes(form.responseType) && (
              <Box>
                <TextField label="Add option" size="small" value={newOption}
                  onChange={(e) => setNewOption(e.target.value)}
                  onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); addOption(); } }}
                  sx={{ width: 240 }} />
                <Button size="small" sx={{ ml: 1 }} onClick={addOption}>Add</Button>
                <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.5, mt: 1 }}>
                  {options.map((o) => (
                    <Chip key={o} label={o} onDelete={() => setOptions((prev) => prev.filter((x) => x !== o))} />
                  ))}
                </Box>
              </Box>
            )}
            <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
              <FormControlLabel control={<Checkbox checked={form.isMandatory} onChange={(e) => set('isMandatory', e.target.checked)} />} label="Mandatory" />
              <FormControlLabel control={<Checkbox checked={form.evidenceRequired} onChange={(e) => set('evidenceRequired', e.target.checked)} />} label="Evidence required" />
              <FormControlLabel control={<Checkbox checked={form.commentRequired} onChange={(e) => set('commentRequired', e.target.checked)} />} label="Comment required" />
            </Box>
            <Box sx={{ display: 'flex', gap: 1, alignItems: 'center', flexWrap: 'wrap' }}>
              <Chip
                icon={<LinkIcon size={14} />}
                label={form.linkedObligationId ? `Obligation #${form.linkedObligationId}` : 'Link obligation'}
                onClick={() => setOblPicker(true)}
                onDelete={form.linkedObligationId ? () => set('linkedObligationId', null) : undefined}
                variant="outlined"
              />
              <Chip
                icon={<LinkIcon size={14} />}
                label={form.linkedControlId ? `Control #${form.linkedControlId}` : 'Link control'}
                onClick={() => setCtlPicker(true)}
                onDelete={form.linkedControlId ? () => set('linkedControlId', null) : undefined}
                variant="outlined"
              />
            </Box>
            {selectedThemeName && (
              <Typography variant="caption" color="text.secondary">Theme: {selectedThemeName}</Typography>
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button variant="contained" disabled={!writable || !form.text.trim() || save.isPending}
            onClick={() => save.mutate()}>
            {save.isPending ? 'Saving…' : 'Save'}
          </Button>
        </DialogActions>
      </Dialog>

      {oblPicker && (
        <LinkObligationsPicker open onClose={() => setOblPicker(false)}
          initialIds={form.linkedObligationId ? [form.linkedObligationId] : []}
          onSave={(ids) => set('linkedObligationId', ids[0] || null)} />
      )}
      {ctlPicker && (
        <LinkControlsPicker open onClose={() => setCtlPicker(false)}
          initialIds={form.linkedControlId ? [form.linkedControlId] : []}
          onSave={(ids) => set('linkedControlId', ids[0] || null)} />
      )}
    </>
  );
}
