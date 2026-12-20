import { useState, useEffect } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, Checkbox,
  Table, TableHead, TableBody, TableRow, TableCell, TableContainer,
  Paper, TextField, Box, Typography, CircularProgress, InputAdornment, Chip, Tooltip,
} from '@mui/material';
import { MagnifyingGlassIcon, PlusIcon } from 'shared';
import { api } from '../../services/api';
import CreateObligationDialog from './CreateObligationDialog';

const ellipsis = (maxWidth) => ({
  maxWidth, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap',
});

function ObligationTextCell({ r }) {
  const plain = r.plainEnglishStatement || r.description || r.title || r.name || '';
  return (
    <Tooltip placement="top-start" title={
      <Box sx={{ whiteSpace: 'pre-wrap', maxWidth: 560 }}>
        <strong>{r.title || r.name}</strong>
        {r.sectionReference ? `\n${r.sectionReference}` : ''}
        {r.description ? `\n\n${r.description}` : ''}
        {r.plainEnglishStatement ? `\n\n${r.plainEnglishStatement}` : ''}
      </Box>
    }>
      <Typography variant="body2" sx={ellipsis(520)}>{plain}</Typography>
    </Tooltip>
  );
}

export default function LinkObligationsPicker({ open, onClose, initialIds = [], onSave }) {
  const qc = useQueryClient();
  const [selected, setSelected] = useState([]);
  const [search, setSearch] = useState('');
  const [createOpen, setCreateOpen] = useState(false);

  const { data, isPending } = useQuery({
    queryKey: ['obligations', 'picker'],
    queryFn: () => api.obligations.register({ size: 1000 }),
    enabled: open,
  });
  const rows = Array.isArray(data) ? data : (data?.content || []);

  useEffect(() => {
    if (open) {
      setSelected([...(initialIds || [])]);
      setSearch('');
      setCreateOpen(false);
    }
  }, [open, initialIds]);

  const toggle = id => setSelected(prev => prev.includes(id) ? prev.filter(x => x !== id) : [...prev, id]);

  const filtered = rows.filter(r => {
    if (!search) return true;
    const q = search.toLowerCase();
    return (r.name || '').toLowerCase().includes(q)
      || (r.title || '').toLowerCase().includes(q)
      || (r.description || '').toLowerCase().includes(q)
      || (r.plainEnglishStatement || '').toLowerCase().includes(q)
      || (r.areaOfFocus || '').toLowerCase().includes(q)
      || String(r.obligationNumber || '').toLowerCase().includes(q)
      || (r.sectionReference || '').toLowerCase().includes(q)
      || (r.actName || '').toLowerCase().includes(q)
      || (r.regulatorName || '').toLowerCase().includes(q)
      || (r.regulatorAbbreviation || '').toLowerCase().includes(q)
      || (r.sourceTitle || '').toLowerCase().includes(q);
  });

  return (
    <>
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>Link Obligations</DialogTitle>
      <DialogContent dividers>
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 1.5 }}>
          <Box sx={{ flex: 1 }}>
            <TextField size="small" fullWidth placeholder="Search obligation, section or regulator..."
              value={search} onChange={e => setSearch(e.target.value)}
              slotProps={{ input: { startAdornment: <InputAdornment position="start"><MagnifyingGlassIcon size={18} /></InputAdornment> } }} />
          </Box>
          <Button size="small" variant="outlined" startIcon={<PlusIcon size={16} />} sx={{ width: 170, whiteSpace: 'nowrap' }}
            onClick={() => setCreateOpen(true)}>
            Add New Obligation
          </Button>
        </Box>
        {selected.length > 0 && (
          <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.5, mb: 1.5, alignItems: 'center' }}>
            <Typography variant="caption" color="text.secondary" sx={{ mr: 0.5 }}>Selected:</Typography>
            {selected.map(id => {
              const r = rows.find(x => x.obligationId === id);
              return (
                <Chip key={id} size="small" color="primary" variant="outlined"
                  label={r ? ((r.obligationNumber ? `#${r.obligationNumber} ` : '') + (r.title || r.name || '').slice(0, 40)) : `#${id}`}
                  onDelete={() => setSelected(prev => prev.filter(x => x !== id))} />
              );
            })}
          </Box>
        )}
        {isPending ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 5 }}><CircularProgress size={26} /></Box>
        ) : rows.length === 0 ? (
          <Typography color="text.secondary" sx={{ py: 3, textAlign: 'center' }}>No obligations available.</Typography>
        ) : (
          <TableContainer component={Paper} variant="outlined" sx={{ maxHeight: 340 }}>
            <Table size="small" stickyHeader>
              <TableHead>
                <TableRow>
                  <TableCell>Obligation text</TableCell>
                  <TableCell>Section</TableCell>
                  <TableCell>Act / Regulator</TableCell>
                  <TableCell padding="checkbox" sx={{ textAlign: 'right' }}>Select</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {filtered.map(r => (
                  <TableRow key={r.obligationId} hover selected={selected.includes(r.obligationId)}
                    onClick={() => toggle(r.obligationId)} sx={{ cursor: 'pointer' }}>
                    <TableCell><ObligationTextCell r={r} /></TableCell>
                    <TableCell>
                      <Typography variant="body2">
                        {[r.obligationNumber ? `#${r.obligationNumber}` : null, r.sectionReference].filter(Boolean).join(' · ') || '—'}
                      </Typography>
                    </TableCell>
                    <TableCell>{r.actName || r.regulatorAbbreviation || r.regulatorName || '—'}</TableCell>
                    <TableCell padding="checkbox" sx={{ textAlign: 'right' }}>
                      <Checkbox size="small" checked={selected.includes(r.obligationId)} onChange={() => {}} />
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={() => {
          const selectedRows = rows.filter(r => selected.includes(r.obligationId));
          onSave?.(selected, selectedRows);
          onClose();
        }}>
          Save ({selected.length})
        </Button>
      </DialogActions>
    </Dialog>

    {createOpen && <CreateObligationDialog open onClose={() => setCreateOpen(false)}
      onSaved={(created) => {
        setCreateOpen(false);
        const id = typeof created === 'object' ? created?.obligationId : created;
        if (id) setSelected(prev => prev.includes(id) ? prev : [...prev, id]);
        qc.invalidateQueries({ queryKey: ['obligations'] });
      }} />}
    </>
  );
}
