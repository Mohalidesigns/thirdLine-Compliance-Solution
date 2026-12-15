import { useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, Checkbox, TextField, MenuItem,
  Table, TableHead, TableBody, TableRow, TableCell, TableContainer, Paper, Box, Typography,
  CircularProgress, InputAdornment, Chip,
} from '@mui/material';
import { MagnifyingGlassIcon, PlusIcon } from 'shared';
import { api } from '../../services/api';
import { responseTypeLabel } from './QuestionBankTab';
import QuestionDialog from './QuestionDialog';

export default function QuestionPicker({ open, onClose, initialIds = [], onSave }) {
  const qc = useQueryClient();
  const [selected, setSelected] = useState([]);
  const [search, setSearch] = useState('');
  const [themeFilter, setThemeFilter] = useState('all');
  const [createOpen, setCreateOpen] = useState(false);

  const { data, isPending } = useQuery({
    queryKey: ['assessments', 'question-picker'],
    queryFn: async ({ signal }) => {
      const first = await api.assessments.questions({ size: 200, status: 'Active', page: 0 }, { signal });
      const content = [...(first.content || [])];
      const total = first.totalElements ?? content.length;
      for (let page = 1; content.length < total; page++) {
        const next = await api.assessments.questions({ size: 200, status: 'Active', page }, { signal });
        if (!next.content?.length) break;
        content.push(...next.content);
      }
      return content;
    },
    enabled: open,
  });
  const themesQuery = useQuery({
    queryKey: ['assessments', 'themes'],
    queryFn: ({ signal }) => api.assessments.themes(true, { signal }),
    enabled: open,
  });

  const rows = data || [];
  const themes = themesQuery.data || [];

  const filtered = rows.filter((q) => {
    if (themeFilter !== 'all' && String(q.themeId) !== themeFilter) return false;
    if (!search) return true;
    const s = search.toLowerCase();
    return (q.text || '').toLowerCase().includes(s) || (q.code || '').toLowerCase().includes(s);
  });

  const current = open ? (selected.length ? selected : [...(initialIds || [])]) : selected;
  const toggle = (id) => setSelected((prev) => {
    const base = prev.length ? prev : [...(initialIds || [])];
    return base.includes(id) ? base.filter((x) => x !== id) : [...base, id];
  });

  const handleCreated = (created) => {
    setCreateOpen(false);
    const id = typeof created === 'object' ? created?.questionId : created;
    if (id) setSelected((prev) => {
      const base = prev.length ? prev : [...(initialIds || [])];
      return base.includes(id) ? base : [...base, id];
    });
    qc.invalidateQueries({ queryKey: ['assessments', 'question-picker'] });
  };

  return (
    <>
      <Dialog open={open} onClose={onClose} fullWidth maxWidth="md">
        <DialogTitle>Add questions</DialogTitle>
        <DialogContent dividers>
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 1.5, flexWrap: 'wrap' }}>
            <TextField size="small" sx={{ flex: 1, minWidth: 220 }} placeholder="Search question text or code..."
              value={search} onChange={(e) => setSearch(e.target.value)}
              slotProps={{ input: { startAdornment: <InputAdornment position="start"><MagnifyingGlassIcon size={18} /></InputAdornment> } }} />
            <TextField size="small" select label="Theme" value={themeFilter} onChange={(e) => setThemeFilter(e.target.value)} sx={{ minWidth: 180 }}>
              <MenuItem value="all">All themes</MenuItem>
              {themes.map((t) => <MenuItem key={t.themeId} value={String(t.themeId)}>{t.name}</MenuItem>)}
            </TextField>
            <Button size="small" variant="outlined" startIcon={<PlusIcon size={16} />} sx={{ whiteSpace: 'nowrap' }}
              onClick={() => setCreateOpen(true)}>
              Add New Question
            </Button>
          </Box>
          {current.length > 0 && (
            <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.5, mb: 1.5, alignItems: 'center' }}>
              <Typography variant="caption" color="text.secondary" sx={{ mr: 0.5 }}>Selected:</Typography>
              {current.map((id) => {
                const q = rows.find((x) => x.questionId === id);
                return (
                  <Chip key={id} size="small" color="primary" variant="outlined"
                    label={q ? (q.code ? `${q.code} · ${q.text}` : q.text) : `#${id}`}
                    onDelete={() => toggle(id)} />
                );
              })}
            </Box>
          )}
          {isPending ? (
            <Box sx={{ display: 'flex', justifyContent: 'center', py: 5 }}><CircularProgress size={26} /></Box>
          ) : filtered.length === 0 ? (
            <Typography color="text.secondary" sx={{ py: 3, textAlign: 'center' }}>No questions match the filter.</Typography>
          ) : (
            <TableContainer component={Paper} variant="outlined" sx={{ maxHeight: 380 }}>
              <Table size="small" stickyHeader>
                <TableHead>
                  <TableRow>
                    <TableCell padding="checkbox" />
                    <TableCell>Question</TableCell>
                    <TableCell>Theme</TableCell>
                    <TableCell>Type</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {filtered.map((q) => (
                    <TableRow key={q.questionId} hover selected={current.includes(q.questionId)}
                      onClick={() => toggle(q.questionId)} sx={{ cursor: 'pointer' }}>
                      <TableCell padding="checkbox">
                        <Checkbox size="small" checked={current.includes(q.questionId)} onChange={() => {}} />
                      </TableCell>
                      <TableCell>{q.text}</TableCell>
                      <TableCell>{q.themeName || '—'}</TableCell>
                      <TableCell>{responseTypeLabel(q.responseType)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button variant="contained" onClick={() => { onSave?.(current); onClose(); }}>
            Add ({current.length})
          </Button>
        </DialogActions>
      </Dialog>

      {createOpen && (
        <QuestionDialog question={{}} themes={themes} writable onClose={() => setCreateOpen(false)} onSaved={handleCreated} />
      )}
    </>
  );
}
