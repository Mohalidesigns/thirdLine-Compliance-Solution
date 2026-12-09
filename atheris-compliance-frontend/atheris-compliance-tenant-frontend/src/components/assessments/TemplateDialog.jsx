import { useMemo, useState } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, TextField, Box, MenuItem,
  Checkbox, Chip, Typography, Alert, Stack, CircularProgress, Divider, Accordion,
  AccordionSummary, AccordionDetails,
} from '@mui/material';
import { ChevronDownIcon, MagnifyingGlassIcon } from 'shared';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import { responseTypeLabel } from './QuestionBankTab';

export default function TemplateDialog({ template, writable, onClose, onSaved }) {
  const qc = useQueryClient();
  const editing = !!template.templateId;
  const locked = template.status === 'APPROVED';

  const [meta, setMeta] = useState({
    name: template.name || '',
    category: template.category || '',
    framework: template.framework || '',
    description: template.description || '',
    ownerName: template.ownerName || '',
  });
  const [selected, setSelected] = useState(new Set());
  const [sections, setSections] = useState({});
  const [section, setSection] = useState('');
  const [qFilter, setQFilter] = useState('');
  const [themeFilter, setThemeFilter] = useState('all');
  const [loaded, setLoaded] = useState(!editing);
  const [error, setError] = useState('');

  const setM = (k, v) => setMeta((m) => ({ ...m, [k]: v }));

  const detailQuery = useQuery({
    queryKey: ['assessments', 'template', String(template.templateId)],
    queryFn: ({ signal }) => api.assessments.template(template.templateId, { signal }),
    enabled: editing,
  });

  const questionsQuery = useQuery({
    queryKey: ['assessments', 'bank-all'],
    queryFn: ({ signal }) => api.assessments.questions({ size: 200, status: 'Active' }, { signal }),
  });

  const themesQuery = useQuery({
    queryKey: ['assessments', 'themes'],
    queryFn: ({ signal }) => api.assessments.themes(true, { signal }),
  });

  if (editing && !loaded && detailQuery.data) {
    const d = detailQuery.data;
    const nextSel = new Set();
    const nextSec = {};
    (d.questions || []).forEach((q) => {
      nextSel.add(q.questionId);
      if (q.section) nextSec[q.questionId] = q.section;
    });
    setSelected(nextSel);
    setSections(nextSec);
    setMeta({
      name: d.name || '', category: d.category || '', framework: d.framework || '',
      description: d.description || '', ownerName: d.ownerName || '',
    });
    setLoaded(true);
  }

  const bank = questionsQuery.data?.content || [];
  const themes = themesQuery.data || [];

  const grouped = useMemo(() => {
    const f = qFilter.trim().toLowerCase();
    const map = new Map();
    bank.forEach((q) => {
      if (themeFilter !== 'all' && String(q.themeId) !== themeFilter) return;
      if (f && !q.text.toLowerCase().includes(f) && !(q.code || '').toLowerCase().includes(f)) return;
      const name = q.themeName || 'Ungrouped';
      if (!map.has(name)) map.set(name, []);
      map.get(name).push(q);
    });
    return [...map.entries()];
  }, [bank, qFilter, themeFilter]);

  const toggle = (q) => {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(q.questionId)) next.delete(q.questionId);
      else {
        next.add(q.questionId);
        if (section.trim()) setSections((s) => ({ ...s, [q.questionId]: section.trim() }));
      }
      return next;
    });
  };

  const save = useMutation({
    mutationFn: () => {
      const payload = {
        ...meta,
        questions: [...selected].map((id, idx) => ({
          questionId: id, section: sections[id] || null, ordinal: idx,
        })),
      };
      return editing
        ? api.assessments.updateTemplate(template.templateId, payload)
        : api.assessments.createTemplate(payload);
    },
    onSuccess: () => onSaved(),
    onError: (e) => setError(e.message || 'Could not save the template.'),
  });

  const loading = editing && detailQuery.isPending;

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>{editing ? 'Edit template' : 'New template'}</DialogTitle>
      <DialogContent dividers>
        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
        {locked && <Alert severity="warning" sx={{ mb: 2 }}>This template is approved and cannot be edited. Copy it to make changes.</Alert>}
        {loading ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}><CircularProgress /></Box>
        ) : (
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
              <TextField label="Template name" required sx={{ flex: '1 1 260px' }} value={meta.name}
                onChange={(e) => setM('name', e.target.value)} />
              <TextField label="Category" sx={{ width: 200 }} value={meta.category}
                onChange={(e) => setM('category', e.target.value)} />
              <TextField label="Framework" sx={{ width: 200 }} value={meta.framework}
                onChange={(e) => setM('framework', e.target.value)} />
            </Box>
            <TextField label="Description" multiline minRows={2} value={meta.description}
              onChange={(e) => setM('description', e.target.value)} />
            <TextField label="Owner" sx={{ width: 260 }} value={meta.ownerName}
              onChange={(e) => setM('ownerName', e.target.value)} />

            <Divider />
            <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 2, flexWrap: 'wrap' }}>
              <Typography variant="subtitle2">Select questions ({selected.size} selected)</Typography>
              <Box sx={{ display: 'flex', gap: 1, alignItems: 'center', flexWrap: 'wrap' }}>
                <TextField size="small" placeholder="Filter questions…" value={qFilter}
                  onChange={(e) => setQFilter(e.target.value)}
                  slotProps={{ input: { startAdornment: <MagnifyingGlassIcon size={16} /> } }} />
                <TextField select size="small" sx={{ minWidth: 180 }} value={themeFilter}
                  onChange={(e) => setThemeFilter(e.target.value)}>
                  <MenuItem value="all">All themes</MenuItem>
                  {themes.map((t) => <MenuItem key={t.themeId} value={String(t.themeId)}>{t.name}</MenuItem>)}
                </TextField>
                <TextField size="small" placeholder="Section applied to new picks" value={section}
                  onChange={(e) => setSection(e.target.value)} sx={{ width: 220 }} />
              </Box>
            </Box>

            {questionsQuery.isPending ? (
              <Box sx={{ display: 'flex', justifyContent: 'center', py: 4 }}><CircularProgress size={24} /></Box>
            ) : grouped.length === 0 ? (
              <Typography variant="body2" color="text.secondary">No questions match the filter.</Typography>
            ) : grouped.map(([themeName, qs]) => (
              <Accordion key={themeName} disableGutters defaultExpanded variant="outlined">
                <AccordionSummary expandIcon={<ChevronDownIcon size={16} />}>
                  <Typography variant="body2" sx={{ fontWeight: 600 }}>{themeName} · {qs.length}</Typography>
                </AccordionSummary>
                <AccordionDetails sx={{ pt: 0 }}>
                  <Stack spacing={0.5}>
                    {qs.map((q) => (
                      <Box key={q.questionId} sx={{ display: 'flex', alignItems: 'flex-start', gap: 1 }}>
                        <Checkbox size="small" checked={selected.has(q.questionId)}
                          onChange={() => toggle(q)} disabled={locked} />
                        <Box sx={{ minWidth: 0 }}>
                          <Typography variant="body2">{q.text}</Typography>
                          <Box sx={{ display: 'flex', gap: 0.5, alignItems: 'center', mt: 0.25 }}>
                            <Chip size="small" label={responseTypeLabel(q.responseType)} />
                            {q.code && <Chip size="small" label={q.code} variant="outlined" />}
                            {sections[q.questionId] && <Chip size="small" color="primary" variant="outlined" label={sections[q.questionId]} />}
                          </Box>
                        </Box>
                      </Box>
                    ))}
                  </Stack>
                </AccordionDetails>
              </Accordion>
            ))}
          </Stack>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!writable || locked || !meta.name.trim() || save.isPending}
          onClick={() => save.mutate()}>
          {save.isPending ? 'Saving…' : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
