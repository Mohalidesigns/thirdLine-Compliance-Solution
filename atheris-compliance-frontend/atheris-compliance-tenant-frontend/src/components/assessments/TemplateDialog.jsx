import { useMemo, useState } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, TextField, Box, MenuItem,
  Checkbox, Chip, Typography, Alert, Stack, CircularProgress, Divider, InputAdornment, Table, TableHead, TableRow, TableCell, TableBody,
} from '@mui/material';
import { MagnifyingGlassIcon } from 'shared';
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
  const [questionTableOpen, setQuestionTableOpen] = useState(false);
  const [error, setError] = useState('');

  const setM = (k, v) => setMeta((m) => ({ ...m, [k]: v }));

  const detailQuery = useQuery({
    queryKey: ['assessments', 'template', String(template.templateId)],
    queryFn: ({ signal }) => api.assessments.template(template.templateId, { signal }),
    enabled: editing,
  });

  const questionsQuery = useQuery({
    queryKey: ['assessments', 'bank-all', qFilter, themeFilter],
    queryFn: async ({ signal }) => {
      const params = { size: 200, status: 'Active', q: qFilter || undefined,
        themeId: themeFilter === 'all' ? undefined : themeFilter };
      const first = await api.assessments.questions({ ...params, page: 0 }, { signal });
      const content = [...(first.content || [])];
      const total = first.totalElements ?? content.length;
      for (let page = 1; content.length < total; page++) {
        const next = await api.assessments.questions({ ...params, page }, { signal });
        if (!next.content?.length) break;
        content.push(...next.content);
      }
      return content;
    },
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

  const bank = questionsQuery.data || [];
  const themes = themesQuery.data || [];

  const filteredBank = useMemo(() => {
    const f = qFilter.trim().toLowerCase();
    return bank.filter((q) => (themeFilter === 'all' || String(q.themeId) === themeFilter)
      && (!f || q.text.toLowerCase().includes(f)));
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
              <Typography variant="subtitle2">Template questions ({selected.size} selected)</Typography>
              <Box sx={{ display: 'flex', gap: 1, alignItems: 'center', flexWrap: 'wrap' }}>
                <Button size="small" variant="outlined" startIcon={<MagnifyingGlassIcon size={16} />}
                  onClick={() => setQuestionTableOpen((v) => !v)}>{questionTableOpen ? 'Hide question bank' : 'Search and add questions'}</Button>
                <TextField size="small" placeholder="Section for new picks" value={section}
                  onChange={(e) => setSection(e.target.value)} sx={{ width: 220 }} />
              </Box>
            </Box>

            {[...selected].map((questionId) => {
              const q = bank.find((item) => item.questionId === questionId)
                || detailQuery.data?.questions?.find((item) => item.questionId === questionId);
              if (!q) return null;
              return <Box key={questionId} sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
                <Typography variant="body2" sx={{ flex: 1 }}>{q.text}</Typography>
                <TextField size="small" label="Section" value={sections[questionId] || ''}
                  onChange={(e) => setSections((prev) => ({ ...prev, [questionId]: e.target.value }))} sx={{ width: 180 }} />
                {!locked && <Button size="small" color="error" onClick={() => toggle(q)}>Remove</Button>}
              </Box>;
            })}

            {questionTableOpen && questionsQuery.isPending ? (
              <Box sx={{ display: 'flex', justifyContent: 'center', py: 4 }}><CircularProgress size={24} /></Box>
            ) : questionTableOpen && filteredBank.length === 0 ? (
              <Typography variant="body2" color="text.secondary">No questions match the filter.</Typography>
            ) : questionTableOpen && (
              <Box>
                <TextField size="small" select label="Theme" value={themeFilter} onChange={(e) => setThemeFilter(e.target.value)} sx={{ minWidth: 180, mb: 1 }}>
                  <MenuItem value="all">All themes</MenuItem>
                  {themes.map((t) => <MenuItem key={t.themeId} value={String(t.themeId)}>{t.name}</MenuItem>)}
                </TextField>
                <TextField size="small" fullWidth placeholder="Search question titles…" value={qFilter}
                  onChange={(e) => setQFilter(e.target.value)}
                  slotProps={{ input: { startAdornment: <InputAdornment position="start"><MagnifyingGlassIcon size={16} /></InputAdornment> } }} />
                <Box sx={{ maxHeight: 360, overflow: 'auto', mt: 1 }}>
                  <Table size="small">
                    <TableHead><TableRow><TableCell padding="checkbox" /><TableCell>Question</TableCell><TableCell>Theme</TableCell><TableCell>Type</TableCell></TableRow></TableHead>
                    <TableBody>{filteredBank.map((q) => <TableRow key={q.questionId} hover>
                      <TableCell padding="checkbox"><Checkbox size="small" checked={selected.has(q.questionId)} disabled={locked} onChange={() => toggle(q)} /></TableCell>
                      <TableCell>{q.text}</TableCell><TableCell>{q.themeName || '—'}</TableCell><TableCell>{responseTypeLabel(q.responseType)}</TableCell>
                    </TableRow>)}</TableBody>
                  </Table>
                </Box>
              </Box>
            )}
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
