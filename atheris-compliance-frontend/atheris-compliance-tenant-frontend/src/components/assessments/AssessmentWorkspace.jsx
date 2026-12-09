import { useState, useEffect } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, Box, Typography, Stack,
  TextField, MenuItem, Checkbox, FormControlLabel, CircularProgress, Alert, Chip, Divider,
} from '@mui/material';
import { useQuery, useMutation } from '@tanstack/react-query';
import { api } from '../../services/api';
import { instanceStatusLabel } from './AssessmentInstancesTab';

const CHOICE_TYPES = ['MULTIPLE_CHOICE', 'SINGLE_CHOICE'];

export default function AssessmentWorkspace({ instanceId, writable, onClose, onDone }) {
  const detailQuery = useQuery({
    queryKey: ['assessments', 'instance', String(instanceId)],
    queryFn: ({ signal }) => api.assessments.instance(instanceId, { signal }),
  });
  const inst = detailQuery.data;
  const [answers, setAnswers] = useState(null);
  const [attest, setAttest] = useState(false);
  const [error, setError] = useState('');
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    if (inst && answers === null) {
      const map = {};
      (inst.responses || []).forEach((r) => {
        map[r.questionId] = {
          responseValue: r.responseValue || '', comment: r.comment || '',
          notApplicable: !!r.notApplicable, naJustification: r.naJustification || '',
        };
      });
      setAnswers(map);
    }
  }, [inst, answers]);

  const editable = writable && ['PENDING', 'IN_PROGRESS'].includes(inst?.status);

  const setAnswer = (qid, patch) => setAnswers((prev) => ({ ...prev, [qid]: { ...prev[qid], ...patch } }));

  const payload = () => Object.entries(answers || {}).map(([qid, a]) => ({
    questionId: Number(qid), responseValue: a.responseValue, comment: a.comment,
    notApplicable: a.notApplicable, naJustification: a.naJustification,
  }));

  const save = useMutation({
    mutationFn: () => api.assessments.saveInstanceResponses(instanceId, payload()),
    onSuccess: () => { setSaved(true); detailQuery.refetch(); },
    onError: (e) => setError(e.message || 'Could not save.'),
  });

  const submit = useMutation({
    mutationFn: () => api.assessments.submitInstance(instanceId, { attest, attestationStatement: attest ? ATTESTATION : null }),
    onSuccess: () => onDone(),
    onError: (e) => setError(e.message || 'Could not submit.'),
  });

  const renderInput = (r) => {
    const a = answers?.[r.questionId] || {};
    const disabled = !editable || a.notApplicable;
    if (CHOICE_TYPES.includes(r.responseType)) {
      return (
        <TextField select size="small" fullWidth value={a.responseValue || ''} disabled={disabled}
          onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })}>
          <MenuItem value="">Select…</MenuItem>
          {(r.options || []).map((o) => <MenuItem key={o} value={o}>{o}</MenuItem>)}
        </TextField>
      );
    }
    if (r.responseType === 'YES_NO') {
      return (
        <TextField select size="small" sx={{ width: 180 }} value={a.responseValue || ''} disabled={disabled}
          onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })}>
          <MenuItem value="">Select…</MenuItem>
          <MenuItem value="Yes">Yes</MenuItem>
          <MenuItem value="No">No</MenuItem>
        </TextField>
      );
    }
    if (r.responseType === 'YES_NO_PARTIAL') {
      return (
        <TextField select size="small" sx={{ width: 180 }} value={a.responseValue || ''} disabled={disabled}
          onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })}>
          <MenuItem value="">Select…</MenuItem>
          <MenuItem value="Yes">Yes</MenuItem>
          <MenuItem value="Partially">Partially</MenuItem>
          <MenuItem value="No">No</MenuItem>
        </TextField>
      );
    }
    if (r.responseType === 'DATE') {
      return <TextField type="date" size="small" sx={{ width: 200 }} InputLabelProps={{ shrink: true }}
        value={a.responseValue || ''} disabled={disabled} onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })} />;
    }
    return <TextField size="small" fullWidth type={r.responseType === 'NUMERIC' ? 'number' : 'text'}
      value={a.responseValue || ''} disabled={disabled} onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })} />;
  };

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>
        {inst?.reference || 'Assessment'}{inst?.campaignName ? ` · ${inst.campaignName}` : ''}
        {inst && <Chip size="small" label={instanceStatusLabel(inst.status)} sx={{ ml: 1 }} />}
      </DialogTitle>
      <DialogContent dividers>
        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
        {saved && !error && <Alert severity="success" sx={{ mb: 2 }}>Progress saved.</Alert>}
        {!editable && inst && <Alert severity="info" sx={{ mb: 2 }}>This assessment is read-only.</Alert>}
        {detailQuery.isPending || !answers ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}><CircularProgress /></Box>
        ) : (
          <Stack spacing={2} sx={{ mt: 1 }}>
            {(inst.responses || []).map((r) => {
              const a = answers[r.questionId] || {};
              return (
                <Box key={r.questionId}>
                  <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 0.5 }}>
                    {r.section && <Chip size="small" label={r.section} variant="outlined" />}
                    {r.isMandatory && <Chip size="small" color="default" label="Mandatory" />}
                    {r.evidenceRequired && <Chip size="small" color="warning" label="Evidence" />}
                  </Box>
                  <Typography variant="body2" sx={{ mb: 0.75 }}>{r.questionText}</Typography>
                  <Box sx={{ display: 'flex', gap: 2, alignItems: 'flex-start', flexWrap: 'wrap' }}>
                    <Box sx={{ minWidth: 180 }}>{renderInput(r)}</Box>
                    <TextField size="small" placeholder="Comment / explanation" sx={{ flex: '1 1 260px' }}
                      value={a.comment || ''} disabled={!editable} onChange={(e) => setAnswer(r.questionId, { comment: e.target.value })} />
                  </Box>
                  <FormControlLabel sx={{ mt: 0.5 }} disabled={!editable}
                    control={<Checkbox size="small" checked={!!a.notApplicable} onChange={(e) => setAnswer(r.questionId, { notApplicable: e.target.checked })} />}
                    label="Not applicable" />
                  {a.notApplicable && (
                    <TextField size="small" fullWidth placeholder="Justification (required)" value={a.naJustification || ''}
                      disabled={!editable} onChange={(e) => setAnswer(r.questionId, { naJustification: e.target.value })} />
                  )}
                  <Divider sx={{ mt: 1.5 }} />
                </Box>
              );
            })}
            {editable && (
              <Box>
                <FormControlLabel control={<Checkbox checked={attest} onChange={(e) => setAttest(e.target.checked)} />}
                  label="Attest to the accuracy and completeness of this assessment" />
                {attest && <Typography variant="caption" color="text.secondary">{ATTESTATION}</Typography>}
              </Box>
            )}
          </Stack>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
        {editable && (
          <>
            <Button variant="outlined" disabled={save.isPending} onClick={() => { setError(''); save.mutate(); }}>
              {save.isPending ? 'Saving…' : 'Save progress'}
            </Button>
            <Button variant="contained" disabled={submit.isPending} onClick={() => { setError(''); submit.mutate(); }}>
              {submit.isPending ? 'Submitting…' : 'Submit assessment'}
            </Button>
          </>
        )}
      </DialogActions>
    </Dialog>
  );
}

const ATTESTATION = 'I confirm that the information and supporting evidence provided in this assessment are accurate and complete to the best of my knowledge, and that material omissions have been disclosed.';
