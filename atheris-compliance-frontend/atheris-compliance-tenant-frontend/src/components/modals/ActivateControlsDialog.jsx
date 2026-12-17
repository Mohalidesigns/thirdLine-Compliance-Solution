import { useEffect, useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Alert, Box, Button, Checkbox, CircularProgress, Dialog, DialogActions, DialogContent,
  DialogTitle, FormControlLabel, Typography,
} from '@mui/material';
import { api } from '../../services/api';

export default function ActivateControlsDialog({
  open, obligationIds = [], confirmLabel = 'Activate', busy = false, onClose, onConfirm,
}) {
  const [selected, setSelected] = useState(null);
  const query = useQuery({
    queryKey: ['obligation-linked-controls', [...obligationIds].sort()],
    queryFn: ({ signal }) => api.obligations.linkedControls(obligationIds, { signal }),
    enabled: open && obligationIds.length > 0,
    staleTime: 0,
  });

  useEffect(() => { if (open) setSelected(null); }, [open]);

  const inactive = useMemo(() => {
    const seen = new Map();
    (query.data || []).forEach((c) => {
      if (c.status !== 'Inactive') return;
      if (!seen.has(c.controlId)) seen.set(c.controlId, c);
    });
    return Array.from(seen.values());
  }, [query.data]);

  const allIds = inactive.map((c) => c.controlId);
  const chosen = selected === null ? allIds : allIds.filter((id) => selected.has(id));

  const toggle = (id) => {
    const next = new Set(chosen);
    if (next.has(id)) next.delete(id); else next.add(id);
    setSelected(next);
  };
  const toggleAll = () => setSelected(chosen.length === allIds.length ? new Set() : new Set(allIds));

  return (
    <Dialog open={open} onClose={busy ? undefined : onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Activate linked controls?</DialogTitle>
      <DialogContent>
        {query.isPending && (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 3 }}><CircularProgress /></Box>
        )}
        {query.isError && <Alert severity="error">{query.error.message || 'Could not load linked controls.'}</Alert>}
        {query.isSuccess && allIds.length === 0 && (
          <Typography variant="body2" color="text.secondary">
            No inactive controls are linked to this selection. The obligation{obligationIds.length > 1 ? 's' : ''} will be
            activated on its own.
          </Typography>
        )}
        {query.isSuccess && allIds.length > 0 && (
          <>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
              {allIds.length} inactive control{allIds.length !== 1 ? 's are' : ' is'} linked. Activating a control schedules
              its next test and notifies the tester. Choose which to activate alongside the obligation.
            </Typography>
            <FormControlLabel
              control={<Checkbox size="small" checked={chosen.length === allIds.length} indeterminate={chosen.length > 0 && chosen.length < allIds.length} onChange={toggleAll} />}
              label={<Typography variant="body2" sx={{ fontWeight: 600 }}>Select all</Typography>}
            />
            <Box sx={{ maxHeight: 280, overflowY: 'auto', border: '1px solid', borderColor: 'divider', borderRadius: 1, p: 1 }}>
              {inactive.map((c) => (
                <FormControlLabel key={c.controlId} sx={{ display: 'flex', alignItems: 'flex-start', mb: 0.5 }}
                  control={<Checkbox size="small" checked={chosen.includes(c.controlId)} onChange={() => toggle(c.controlId)} />}
                  label={(
                    <Box>
                      <Typography variant="body2">{c.name}</Typography>
                      {c.controlNumber && <Typography variant="caption" color="text.secondary">{c.controlNumber}</Typography>}
                    </Box>
                  )} />
              ))}
            </Box>
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={() => onConfirm([])} disabled={busy}>Skip</Button>
        <Button variant="contained" disabled={busy || query.isPending || query.isError}
          onClick={() => onConfirm(chosen)}>
          {busy ? <CircularProgress size={18} color="inherit" /> : `${confirmLabel}${chosen.length ? ` + ${chosen.length} control${chosen.length !== 1 ? 's' : ''}` : ''}`}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
