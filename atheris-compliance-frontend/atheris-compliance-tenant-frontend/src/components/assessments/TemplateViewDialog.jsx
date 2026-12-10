import { Box, Chip, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, Button, Stack, Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material';
import { StateBadge } from 'shared';
import { useQuery } from '@tanstack/react-query';
import { api } from '../../services/api';
import { responseTypeLabel } from './QuestionBankTab';
import { statusLabel } from './TemplatesTab';

export default function TemplateViewDialog({ templateId, template, onClose }) {
  const id = templateId ?? template?.templateId;
  const initial = template || null;
  const detailQuery = useQuery({
    queryKey: ['assessments', 'template', String(id)],
    queryFn: ({ signal }) => api.assessments.template(id, { signal }),
    enabled: id != null,
  });
  const t = detailQuery.data || initial;
  if (!t) return null;

  const rows = (t.questions || []).slice().sort((a, b) => (a.ordinal ?? 0) - (b.ordinal ?? 0));
  const sections = rows.reduce((acc, q) => {
    const key = q.section || 'General';
    acc[key] = (acc[key] || 0) + 1;
    return acc;
  }, {});

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>
        {t.name}
        {t.adopted && <Chip size="small" color="success" label="Active" sx={{ ml: 1 }} />}
        {t.version != null && <Chip size="small" variant="outlined" label={`v${t.version}`} sx={{ ml: 1 }} />}
      </DialogTitle>
      <DialogContent dividers>
        {detailQuery.isPending ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}><CircularProgress /></Box>
        ) : (
          <Stack spacing={1.5}>
            <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
              <Box><Typography variant="caption" color="text.secondary">Category</Typography><Typography variant="body2">{t.category || '—'}</Typography></Box>
              <Box><Typography variant="caption" color="text.secondary">Framework</Typography><Typography variant="body2">{t.framework || '—'}</Typography></Box>
              <Box><Typography variant="caption" color="text.secondary">Questions</Typography><Typography variant="body2">{rows.length}</Typography></Box>
              <Box><Typography variant="caption" color="text.secondary">Status</Typography><Box sx={{ mt: 0.5 }}><StateBadge value={t.status} label={statusLabel(t.status)} /></Box></Box>
            </Box>
            {t.description && <Typography variant="body2" color="text.secondary">{t.description}</Typography>}
            <Typography variant="subtitle2">Sections</Typography>
            <Box sx={{ display: 'flex', gap: 0.5, flexWrap: 'wrap' }}>
              {Object.entries(sections).map(([name, count]) => <Chip key={name} size="small" label={`${name} · ${count}`} />)}
            </Box>
            <Typography variant="subtitle2">Questions</Typography>
            <Box sx={{ maxHeight: 420, overflow: 'auto' }}>
              <Table size="small" stickyHeader>
                <TableHead>
                  <TableRow>
                    <TableCell>Question</TableCell>
                    <TableCell>Section</TableCell>
                    <TableCell>Theme</TableCell>
                    <TableCell>Type</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {rows.map((q) => (
                    <TableRow key={q.questionId} hover>
                      <TableCell>{q.text}</TableCell>
                      <TableCell>{q.section || '—'}</TableCell>
                      <TableCell>{q.themeName || '—'}</TableCell>
                      <TableCell>{responseTypeLabel(q.responseType)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </Box>
          </Stack>
        )}
      </DialogContent>
      <DialogActions><Button onClick={onClose}>Close</Button></DialogActions>
    </Dialog>
  );
}
