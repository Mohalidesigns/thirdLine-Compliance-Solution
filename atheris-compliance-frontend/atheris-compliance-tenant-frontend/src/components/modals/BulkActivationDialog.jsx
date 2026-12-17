import { useState } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, Typography,
  FormControlLabel, Radio, RadioGroup, Alert, CircularProgress, Checkbox,
} from '@mui/material';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import ActivateControlsDialog from './ActivateControlsDialog';

export default function BulkActivationDialog({
  open, onClose, entityLabel, active,
  selectedIds = [], filterParams = {}, registerFn, idKey,
  bulkFn, invalidateKeys = [], onDone, allowControlCascade = false,
}) {
  const queryClient = useQueryClient();
  const [scope, setScope] = useState(selectedIds.length ? 'selected' : 'all');
  const [error, setError] = useState('');
  const [cascade, setCascade] = useState(false);
  const [promptIds, setPromptIds] = useState(null);

  const resolveQuery = useQuery({
    queryKey: ['bulk-resolve', entityLabel, filterParams],
    queryFn: async () => {
      const size = 1000;
      const ids = [];
      let page = 0;
      let total = Infinity;
      while (ids.length < total && page < 100) {
        const res = await registerFn({ ...filterParams, page, size });
        const content = res?.content || [];
        total = res?.totalElements ?? content.length;
        content.forEach((r) => { const v = r[idKey]; if (v != null) ids.push(v); });
        if (content.length < size) break;
        page += 1;
      }
      return ids;
    },
    enabled: open,
    staleTime: 0,
  });

  const allIds = resolveQuery.data || [];

  const mutation = useMutation({
    mutationFn: ({ ids, controlIds }) => bulkFn(active, ids, controlIds),
    onSuccess: (res) => {
      invalidateKeys.forEach((k) => queryClient.invalidateQueries({ queryKey: k }));
      onDone?.(res?.changed ?? 0, active);
      setPromptIds(null);
      onClose();
    },
    onError: (e) => setError(e.message || 'Bulk update failed.'),
  });

  const chosen = scope === 'selected' ? selectedIds : allIds;
  const verb = active ? 'Activate' : 'Deactivate';
  const count = chosen.length;
  const showCascade = allowControlCascade && active;

  function confirm() {
    setError('');
    if (count === 0) return;
    if (showCascade && cascade) { setPromptIds(chosen); return; }
    mutation.mutate({ ids: chosen, controlIds: [] });
  }

  return (
    <>
      <Dialog open={open} onClose={mutation.isPending ? undefined : onClose} maxWidth="xs" fullWidth>
        <DialogTitle>{verb} {entityLabel}</DialogTitle>
        <DialogContent>
          {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
          <RadioGroup value={scope} onChange={(e) => setScope(e.target.value)}>
            <FormControlLabel
              value="selected"
              disabled={selectedIds.length === 0}
              control={<Radio size="small" />}
              label={`Selected rows (${selectedIds.length})`}
            />
            <FormControlLabel
              value="all"
              disabled={resolveQuery.isLoading}
              control={<Radio size="small" />}
              label={resolveQuery.isLoading
                ? 'All matching current filters (loading…)'
                : `All matching current filters (${allIds.length})`}
            />
          </RadioGroup>
          <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 1 }}>
            {active
              ? `Activated ${entityLabel} are included in coverage and metrics.`
              : `Deactivated ${entityLabel} stay linked but are excluded from coverage and metrics.`}
          </Typography>
          {showCascade && (
            <FormControlLabel sx={{ mt: 1 }}
              control={<Checkbox size="small" checked={cascade} onChange={(e) => setCascade(e.target.checked)} />}
              label={<Typography variant="body2">Also activate linked controls (choose which next)</Typography>} />
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>Cancel</Button>
          <Button
            variant="contained"
            color={active ? 'primary' : 'error'}
            onClick={confirm}
            disabled={mutation.isPending || count === 0}
          >
            {mutation.isPending ? <CircularProgress size={18} /> : `${verb} ${count}`}
          </Button>
        </DialogActions>
      </Dialog>

      {promptIds && (
        <ActivateControlsDialog
          open
          obligationIds={promptIds}
          confirmLabel="Activate"
          busy={mutation.isPending}
          onClose={() => setPromptIds(null)}
          onConfirm={(controlIds) => mutation.mutate({ ids: promptIds, controlIds })}
        />
      )}
    </>
  );
}
