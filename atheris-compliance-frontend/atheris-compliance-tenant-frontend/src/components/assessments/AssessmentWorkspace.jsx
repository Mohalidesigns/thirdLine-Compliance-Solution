import { useMemo, useState } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, Box, Typography, Stack,
  TextField, MenuItem, Checkbox, FormControlLabel, CircularProgress, Alert, Chip, Divider, IconButton,
} from '@mui/material';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import { canWrite } from '../../utils/rbac';
import { instanceStatusLabel } from './AssessmentInstancesTab';
import { EvidenceFileList } from '../evidence/EvidenceFiles';

const CHOICE_TYPES = ['MULTIPLE_CHOICE', 'SINGLE_CHOICE'];

export default function AssessmentWorkspace({ instanceId, writable, mode = 'respond', onClose, onDone }) {
  const qc = useQueryClient();
  const { user } = useAuth();
  const userRole = user?.role;
  const canWriteAssessments = canWrite(user, 'ASSESSMENTS');
  const detailQuery = useQuery({
    queryKey: ['assessments', 'instance', String(instanceId)],
    queryFn: ({ signal }) => api.assessments.instance(instanceId, { signal }),
  });
  const inst = detailQuery.data;
  const initialAnswers = useMemo(() => {
    if (!inst) return {};
    return Object.fromEntries((inst.responses || []).map((r) => [r.questionId, {
      responseValue: r.responseValue || '', comment: r.comment || '',
      notApplicable: !!r.notApplicable, naJustification: r.naJustification || '',
    }]));
  }, [inst]);
  const [answers, setAnswers] = useState(null);
  const [attest, setAttest] = useState(false);
  const [roleDesignation, setRoleDesignation] = useState('');
  const [error, setError] = useState('');
  const [saved, setSaved] = useState(false);
  const [reviewNotes, setReviewNotes] = useState('');
  const [responseReviews, setResponseReviews] = useState({});

  const editable = mode === 'respond' && writable && canWriteAssessments && (inst?.respondentUserId === user?.userId)
    && ['PENDING', 'IN_PROGRESS', 'CHANGES_REQUESTED', 'RETURNED_FOR_REWORK', 'CLARIFICATION_REQUESTED'].includes(inst?.status);
  const canRecordAttestation = mode === 'respond' && writable && canWriteAssessments && inst?.attestorUserId === user?.userId && 'NEEDS_ATTESTATION' === inst?.status;
  const responseSubmitted = ['SUBMITTED', 'RESUBMITTED', 'UNDER_REVIEW', 'PENDING_FINAL_APPROVAL', 'FINALISED', 'CLOSED'].includes(inst?.status);
  const reviewing = mode === 'review';
  const finalReview = mode === 'final';
  const reviewingResponses = reviewing && inst?.status !== 'NEEDS_ATTESTATION';

  const currentAnswers = answers ?? initialAnswers;
  const setAnswer = (qid, patch) => setAnswers((prev) => {
    const source = prev ?? initialAnswers;
    return { ...source, [qid]: { ...source[qid], ...patch } };
  });

  const payload = () => Object.entries(currentAnswers).map(([qid, a]) => ({
    questionId: Number(qid), responseValue: a.responseValue, comment: a.comment,
    notApplicable: a.notApplicable, naJustification: a.naJustification,
  }));

  const save = useMutation({
    mutationFn: () => api.assessments.saveInstanceResponses(instanceId, payload()),
    onSuccess: () => { setSaved(true); detailQuery.refetch(); qc.invalidateQueries({ queryKey: ['assessments'] }); },
    onError: (e) => setError(e.message || 'Could not save.'),
  });

  const submit = useMutation({
    mutationFn: () => api.assessments.submitResponses(instanceId),
    onSuccess: () => onDone(),
    onError: (e) => setError(e.message || 'Could not submit.'),
  });

  const attestation = useMutation({
    mutationFn: () => api.assessments.attestInstance(instanceId, { statement: ATTESTATION, roleDesignation }),
    onSuccess: () => { setAttest(false); detailQuery.refetch(); qc.invalidateQueries({ queryKey: ['assessments'] }); },
    onError: (e) => setError(e.message || 'Could not record attestation.'),
  });

  const review = useMutation({
    mutationFn: (decision) => api.assessments.reviewInstance(instanceId, {
      decision, notes: reviewNotes,
      responses: Object.entries(responseReviews).filter(([, v]) => v.decision || v.comment).map(([rid, v]) => ({ responseId: Number(rid), ...v })),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); onDone(); },
    onError: (e) => setError(e.message || 'Could not record review decision.'),
  });

  const reviewAttestation = useMutation({
    mutationFn: (decision) => api.assessments.reviewAttestation(instanceId, { decision, notes: reviewNotes }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); onDone(); },
    onError: (e) => setError(e.message || 'Could not record attestation decision.'),
  });

  const finalDecision = useMutation({
    mutationFn: (decision) => api.assessments.decideInstance(instanceId, { decision, notes: reviewNotes }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); onDone(); },
    onError: (e) => setError(e.message || 'Could not record final decision.'),
  });

  const convertGap = useMutation({
    mutationFn: (responseId) => api.assessments.convertAssessmentGap(responseId),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); detailQuery.refetch(); },
    onError: (e) => setError(e.message || 'Could not create finding.'),
  });

  const renderInput = (r) => {
    const a = answers?.[r.questionId] || {};
    const disabled = !editable || a.notApplicable;
    if (CHOICE_TYPES.includes(r.responseType)) {
      return (
            <TextField select size="small" fullWidth value={a.responseValue || ''} disabled={disabled || responseSubmitted}
          onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })}>
          <MenuItem value="">Select…</MenuItem>
          {(r.options || ['Yes', 'Partially', 'No']).map((o) => <MenuItem key={o} value={o}>{o}</MenuItem>)}
        </TextField>
      );
    }
    if (r.responseType === 'YES_NO') {
      return (
        <TextField select size="small" sx={{ width: 180 }} value={a.responseValue || ''} disabled={disabled || responseSubmitted}
          onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })}>
          <MenuItem value="">Select…</MenuItem>
          <MenuItem value="Yes">Yes</MenuItem>
          <MenuItem value="No">No</MenuItem>
        </TextField>
      );
    }
    if (r.responseType === 'YES_NO_PARTIAL') {
      return (
        <TextField select size="small" sx={{ width: 180 }} value={a.responseValue || ''} disabled={disabled || responseSubmitted}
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
        value={a.responseValue || ''} disabled={disabled || responseSubmitted} onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })} />;
    }
    return <TextField size="small" fullWidth type={r.responseType === 'NUMERIC' ? 'number' : 'text'}
      value={a.responseValue || ''} disabled={disabled || responseSubmitted} onChange={(e) => setAnswer(r.questionId, { responseValue: e.target.value })} />;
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
        {!editable && inst && !reviewing && !finalReview && <Alert severity="info" sx={{ mb: 2 }}>This assessment is read-only.</Alert>}
        {detailQuery.isPending || !inst ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}><CircularProgress /></Box>
        ) : (
          <Stack spacing={2} sx={{ mt: 1 }}>
            {(inst.responses || []).map((r) => {
              const a = currentAnswers[r.questionId] || {};
              return (
                <Box key={r.questionId}>
                  <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 0.5 }}>
                    {r.section && <Chip size="small" label={r.section} variant="outlined" />}
                    {r.isMandatory && <Chip size="small" color="default" label="Mandatory" />}
                    {(r.evidenceRequired || inst.settingsSnapshot?.evidenceRequired) && <Chip size="small" color="warning" label="Evidence" />}
                  </Box>
                  <Typography variant="body2" sx={{ mb: 0.75 }}>{r.questionText}</Typography>
                  {(reviewingResponses || finalReview) ? (
                    <Stack spacing={1}>
                      {r.reviewerComment && <Alert severity="warning">Reviewer requested: {r.reviewerComment}</Alert>}
                      <Typography variant="body2"><strong>Response:</strong> {r.notApplicable ? `Not applicable — ${r.naJustification || ''}` : r.responseValue || 'No response'}</Typography>
                      {r.comment && <Typography variant="body2" color="text.secondary">{r.comment}</Typography>}
                      {(r.history || []).length > 0 && <Box sx={{ borderLeft: '2px solid', borderColor: 'divider', pl: 1 }}>
                        {(r.history || []).map((h, index) => <Typography key={`${r.responseId}-history-${index}`} variant="caption" display="block" color="text.secondary">
                          Previous response: {h.responseValue || '—'} · {h.comment || h.reviewerComment || 'No comment'} · {h.changedByName || 'User'}
                        </Typography>)}
                      </Box>}
                      {r.obligationId && <Chip size="small" label={`Obligation #${r.obligationId}`} />}
                      {r.controlId && <Chip size="small" label={`Control #${r.controlId}`} />}
                      {(r.controlId || r.obligationId) && <LinkedControlContext controlId={r.controlId} obligationId={r.obligationId} />}
                      <EvidenceFileList sourceType="assessment_response" sourceId={r.responseId} />
                      {editable && <EvidenceUpload sourceType="assessment_response" sourceId={r.responseId} />}
                      {reviewingResponses && (
                        <Stack direction="row" spacing={1} alignItems="center">
                          <TextField select size="small" label="Review" sx={{ minWidth: 180 }} value={responseReviews[r.responseId]?.decision || ''}
                            onChange={(e) => setResponseReviews((prev) => ({ ...prev, [r.responseId]: { ...prev[r.responseId], decision: e.target.value } }))}>
                            <MenuItem value="ACCEPTED">Accept response</MenuItem>
                            <MenuItem value="CHALLENGE">Challenge response</MenuItem>
                          </TextField>
                          <TextField size="small" fullWidth label="Reviewer comment" value={responseReviews[r.responseId]?.comment || ''}
                            onChange={(e) => setResponseReviews((prev) => ({ ...prev, [r.responseId]: { ...prev[r.responseId], comment: e.target.value } }))} />
                        </Stack>
                      )}
                      {finalReview && ['No', 'Partially', 'Partial'].includes(r.responseValue) && (
                        <Button size="small" variant="outlined" disabled={!!r.gapConverted || convertGap.isPending}
                          onClick={() => convertGap.mutate(r.responseId)}>
                          {r.gapConverted ? `Finding #${r.findingId || ''} created` : 'Create remediation finding'}
                        </Button>
                      )}
                      <Divider sx={{ mt: 1.5 }} />
                    </Stack>
                  ) : (
                  <>
                  <Box sx={{ display: 'flex', gap: 2, alignItems: 'flex-start', flexWrap: 'wrap' }}>
                    <Box sx={{ minWidth: 180 }}>{renderInput(r)}</Box>
                    <TextField size="small" placeholder="Comment / explanation" sx={{ flex: '1 1 260px' }}
                      value={a.comment || ''} disabled={!editable} onChange={(e) => setAnswer(r.questionId, { comment: e.target.value })} />
                  </Box>
                  {inst.settingsSnapshot?.notApplicableAllowed !== false && <FormControlLabel sx={{ mt: 0.5 }} disabled={!editable || responseSubmitted}
                    control={<Checkbox size="small" checked={!!a.notApplicable} onChange={(e) => setAnswer(r.questionId, { notApplicable: e.target.checked })} />}
                    label="Not applicable" />}
                  {a.notApplicable && (
                    <TextField size="small" fullWidth placeholder="Justification (required)" value={a.naJustification || ''}
                      disabled={!editable || responseSubmitted} onChange={(e) => setAnswer(r.questionId, { naJustification: e.target.value })} />
                  )}
                  <EvidenceFileList sourceType="assessment_response" sourceId={r.responseId} />
                  {editable && <EvidenceUpload sourceType="assessment_response" sourceId={r.responseId} onUploaded={detailQuery.refetch} />}
                  <Divider sx={{ mt: 1.5 }} />
                  </>
                  )}
                </Box>
              );
            })}
            {canRecordAttestation && (
              <Box>
                <Button variant="outlined" onClick={() => setAttest((v) => !v)}>{attest ? 'Hide attestation' : 'Provide formal attestation'}</Button>
                {attest && <Stack spacing={1} sx={{ mt: 1 }}>
                  <Typography variant="body2" color="text.secondary">{ATTESTATION}</Typography>
                  <FormControlLabel control={<Checkbox checked={attest} onChange={(e) => setAttest(e.target.checked)} />}
                    label="I confirm this attestation" />
                  <TextField size="small" label="Role / designation" value={roleDesignation} onChange={(e) => setRoleDesignation(e.target.value)} />
                      <Button size="small" disabled={!attest || !roleDesignation.trim() || attestation.isPending} onClick={() => attestation.mutate()}>
                    Record attestation
                  </Button>
                </Stack>}
              </Box>
            )}
            {(reviewing || finalReview) && (
              <TextField label={reviewing ? 'Compliance review notes' : 'Final approval comments'} multiline minRows={3}
                value={reviewNotes} onChange={(e) => setReviewNotes(e.target.value)} />
            )}
            <Box>
              <Typography variant="subtitle2" sx={{ mb: 1 }}>Assessment evidence</Typography>
              <EvidenceFileList sourceType="assessment_instance" sourceId={inst.instanceId} />
              {editable && <EvidenceUpload sourceType="assessment_instance" sourceId={inst.instanceId} onUploaded={detailQuery.refetch} />}
            </Box>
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
              <Button variant="contained" disabled={submit.isPending || (inst.status === 'NEEDS_ATTESTATION' && !inst.attested)} onClick={() => { setError(''); submit.mutate(); }}>
              {submit.isPending ? 'Submitting…' : 'Submit assessment'}
            </Button>
          </>
        )}
        {reviewing && inst?.status === 'NEEDS_ATTESTATION' && canWriteAssessments && (
          <>
            <Button color="error" disabled={reviewAttestation.isPending} onClick={() => reviewAttestation.mutate('REJECTED')}>Reject attestation</Button>
            <Button color="warning" disabled={reviewAttestation.isPending} onClick={() => reviewAttestation.mutate('RETURNED_FOR_REWORK')}>Request new attestation</Button>
            <Button variant="contained" disabled={reviewAttestation.isPending} onClick={() => reviewAttestation.mutate('ACCEPTED')}>Accept attestation</Button>
          </>
        )}
        {reviewingResponses && canWriteAssessments && (
          <>
            <Button color="warning" disabled={review.isPending} onClick={() => review.mutate('CHALLENGE')}>Challenge</Button>
            <Button color="error" disabled={review.isPending} onClick={() => review.mutate('RETURNED_FOR_REWORK')}>Return for rework</Button>
            <Button variant="contained" disabled={review.isPending} onClick={() => review.mutate('RECOMMENDED')}>Recommend outcome</Button>
          </>
        )}
        {finalReview && (userRole === 'CCO' || userRole === 'TENANT_ADMIN') && (
          <>
            <Button color="error" disabled={finalDecision.isPending} onClick={() => finalDecision.mutate('REJECTED')}>Reject</Button>
            <Button variant="outlined" disabled={finalDecision.isPending} onClick={() => finalDecision.mutate('REQUEST_REVIEW')}>Request further review</Button>
            <Button color="warning" disabled={finalDecision.isPending} onClick={() => finalDecision.mutate('RETURNED_FOR_REWORK')}>Return for rework</Button>
            <Button variant="contained" disabled={finalDecision.isPending} onClick={() => finalDecision.mutate('APPROVED')}>Approve and finalise</Button>
          </>
        )}
      </DialogActions>
    </Dialog>
  );
}

function EvidenceUpload({ sourceType, sourceId, onUploaded }) {
  const qc = useQueryClient();
  const [name, setName] = useState('');
  const [file, setFile] = useState(null);
  const [error, setError] = useState('');
  const upload = useMutation({
    mutationFn: () => {
      const form = new FormData();
      form.append('file', file);
      form.append('sourceType', sourceType);
      form.append('sourceId', String(sourceId));
      form.append('description', name.trim());
      return api.evidence.upload(form);
    },
    onSuccess: () => {
      setName('');
      setFile(null);
      qc.invalidateQueries({ queryKey: ['evidence', 'source', sourceType, String(sourceId)] });
      onUploaded?.();
    },
    onError: (e) => setError(e.message || 'Evidence upload failed.'),
  });
  return (
    <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap">
      <TextField size="small" label="Evidence name" value={name} onChange={(e) => setName(e.target.value)} sx={{ minWidth: 190 }} />
      <Button component="label" size="small" variant="outlined">{file?.name || 'Choose file'}<input hidden type="file" onChange={(e) => setFile(e.target.files?.[0] || null)} /></Button>
      <Button size="small" disabled={!name.trim() || !file || upload.isPending} onClick={() => upload.mutate()}>{upload.isPending ? 'Uploading…' : 'Upload evidence'}</Button>
      {error && <Typography variant="caption" color="error.main">{error}</Typography>}
    </Stack>
  );
}

function LinkedControlContext({ controlId, obligationId }) {
  const controlQuery = useQuery({
    queryKey: ['assessments', 'control-context', String(controlId)],
    queryFn: () => api.controls.detail(controlId),
    enabled: !!controlId,
  });
  const control = controlQuery.data;
  return (
    <Stack spacing={0.25}>
      {control?.name && <Typography variant="caption" color="text.secondary">Control: {control.name} · Status: {control.status || '—'} · Latest accepted test: {control.lastTestResult || 'Not tested'}{control.lastTestDate ? ` (${control.lastTestDate})` : ''}</Typography>}
      {obligationId && <Typography variant="caption" color="text.secondary">Related obligation #{obligationId}</Typography>}
    </Stack>
  );
}

const ATTESTATION = 'I confirm that the information and supporting evidence provided in this assessment are accurate and complete to the best of my knowledge, and that material omissions have been disclosed.';
