import { useMemo, useState } from 'react';
import { Alert, Box, Button, Checkbox, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from '@mui/material';

export default function TemplateAdoptionDialog({ template, loading, purpose, setPurpose, error, busy, onClose, onSubmit }) {
  const initial = useMemo(() => template?.questions || [], [template]);
  const [selectedIds, setSelectedIds] = useState(() => new Set(initial.map((q) => q.questionId)));
  const [query, setQuery] = useState('');
  const [adoptionError, setAdoptionError] = useState('');
  const filtered = initial.filter((q) => !query || q.text.toLowerCase().includes(query.toLowerCase())
    || (q.section || '').toLowerCase().includes(query.toLowerCase()));
  const toggle = (id) => setSelectedIds((previous) => {
    const next = new Set(previous);
    if (next.has(id)) next.delete(id); else next.add(id);
    return next;
  });
  const submit = () => {
    if (!purpose.trim()) return setAdoptionError('Enter the assessment purpose.');
    if (!selectedIds.size) return setAdoptionError('Select at least one question.');
    const questions = initial.filter((q) => selectedIds.has(q.questionId)).map((q, ordinal) => ({
      questionId: q.questionId, section: q.section || null, ordinal,
      mandatoryOverride: q.isMandatory, evidenceOverride: q.evidenceRequired, weightOverride: q.weight,
    }));
    onSubmit({ templateId: template.templateId, purpose: purpose.trim(), questions, scoring: template.scoring,
      configuration: { sourceVersion: template.version, questionIds: questions.map((q) => q.questionId) } });
  };

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="lg">
      <DialogTitle>Configure template adoption</DialogTitle>
      <DialogContent dividers>
        {(error || adoptionError) && <Alert severity="error" sx={{ mb: 2 }}>{error || adoptionError}</Alert>}
        {loading || !template ? <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}><CircularProgress /></Box> : (
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Box><Typography variant="h6">{template.name}</Typography><Typography variant="body2" color="text.secondary">{template.framework} · v{template.version} · {template.questions?.length || 0} source questions</Typography></Box>
            <TextField label="Adoption purpose" required multiline minRows={2} value={purpose} onChange={(e) => { setPurpose(e.target.value); setAdoptionError(''); }} />
            <TextField size="small" label="Filter questions" value={query} onChange={(e) => setQuery(e.target.value)} />
            <Typography variant="body2">Select questions and review the sections. {selectedIds.size} selected.</Typography>
            <Box sx={{ maxHeight: 420, overflow: 'auto' }}>
              <Table size="small"><TableHead><TableRow><TableCell padding="checkbox" /><TableCell>Question</TableCell><TableCell>Section</TableCell><TableCell>Evidence</TableCell></TableRow></TableHead>
                <TableBody>{filtered.map((q) => <TableRow key={q.questionId} hover>
                  <TableCell padding="checkbox"><Checkbox checked={selectedIds.has(q.questionId)} onChange={() => toggle(q.questionId)} /></TableCell>
                  <TableCell>{q.text}</TableCell>
                  <TableCell>{q.section || 'General'}</TableCell>
                  <TableCell>{q.evidenceRequired ? 'Required' : 'Optional'}</TableCell>
                </TableRow>)}</TableBody>
              </Table>
            </Box>
          </Stack>
        )}
      </DialogContent>
      <DialogActions><Button onClick={onClose}>Cancel</Button><Button variant="contained" disabled={loading || !template || busy} onClick={submit}>Submit for CCO approval</Button></DialogActions>
    </Dialog>
  );
}
