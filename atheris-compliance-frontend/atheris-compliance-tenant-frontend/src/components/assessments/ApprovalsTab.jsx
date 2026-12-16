import { useState } from 'react';
import { Box, Button, Chip, Dialog, DialogTitle, DialogContent, DialogActions, TextField, Alert, Typography, Snackbar, Stack, Table, TableHead, TableRow, TableCell, TableBody, TableContainer, Paper } from '@mui/material';
import { SectionTable, DataCard, StateBadge, CheckCircleIcon, XMarkIcon } from 'shared';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';

const isCco = (user) => user?.role === 'CCO' || user?.role === 'TENANT_ADMIN';

const statusMeta = (status) => {
  if (status === 'CHANGES_REQUESTED') return { value: 'CHANGES_REQUESTED', label: 'Changes requested', tone: 'red' };
  return { value: 'PENDING_CCO_APPROVAL', label: 'Awaiting CCO', tone: 'orange' };
};

export default function ApprovalsTab() {
  const qc = useQueryClient();
  const { user } = useAuth();
  const reviewer = isCco(user);
  const [entity, setEntity] = useState(null);
  const [mode, setMode] = useState('adoption');
  const [toast, setToast] = useState('');

  const adoptionQuery = useQuery({
    queryKey: ['assessments', 'adoptions', 'queue'],
    queryFn: ({ signal }) => api.assessments.adoptionQueue({ signal }),
  });
  const campaignQuery = useQuery({
    queryKey: ['assessments', 'campaigns', 'pending'],
    queryFn: ({ signal }) => api.assessments.campaigns({ status: 'PENDING_CCO_APPROVAL', size: 100 }, { signal }),
  });

  const adoptions = adoptionQuery.data || [];
  const campaigns = campaignQuery.data?.content || [];
  const templateDetailQuery = useQuery({
    queryKey: ['assessments', 'approval-template', String(entity?.raw?.sourceTemplateId || entity?.raw?.templateId || '')],
    queryFn: ({ signal }) => api.assessments.template(entity.raw.sourceTemplateId || entity.raw.templateId, { signal }),
    enabled: mode === 'adoption' && !!entity,
  });

  const rows = [
    ...adoptions.map((a) => ({
      kind: 'adoption', id: a.requestId, type: 'Template adoption', subject: a.templateName,
      requester: a.requestedByName, status: a.status, created: a.createdAt, raw: a,
    })),
    ...campaigns.map((c) => ({
      kind: 'campaign', id: c.campaignId, type: 'Campaign scheduling', subject: c.name,
      requester: c.decidedByName || '—', status: 'PENDING_CCO_APPROVAL', created: c.createdAt, raw: c,
    })),
  ];

  const decideAdoption = useMutation({
    mutationFn: ({ id, decision, notes }) => api.assessments.decideAdoption(id, decision, notes),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setEntity(null); setToast('Decision recorded.'); },
    onError: (e) => setToast(e.message || 'Could not record the decision.'),
  });
  const decideCampaign = useMutation({
    mutationFn: ({ id, decision, notes }) => api.assessments.decideCampaign(id, decision, notes),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setEntity(null); setToast('Decision recorded.'); },
    onError: (e) => setToast(e.message || 'Could not record the decision.'),
  });

  const columns = [
    { id: 'type', label: 'Approval', render: (r) => <Chip size="small" label={r.type} /> },
    { id: 'subject', label: 'Subject', truncate: true, minWidth: 240 },
    { id: 'requester', label: 'Requester' },
    { id: 'created', label: 'Submitted', render: (r) => r.created ? new Date(r.created).toLocaleDateString() : '—' },
    { id: 'status', label: 'Status', render: (r) => <StateBadge {...statusMeta(r.status)} /> },
  ];

  const busy = decideAdoption.isPending || decideCampaign.isPending;

  return (
    <Box>
      <DataCard title="CCO Approval Queue" subtitle={`${rows.length} request${rows.length === 1 ? '' : 's'} awaiting decision`}>
        <SectionTable
          columns={columns}
          rows={rows}
          total={rows.length}
          page={0}
          size={rows.length || 20}
          loading={adoptionQuery.isPending || campaignQuery.isPending}
          rowKey={(r) => `${r.kind}-${r.id}`}
          onRowClick={(r) => { setEntity(r); setMode(r.kind); }}
          emptyMessage="Nothing is awaiting approval."
          actions={(r) => (
            <Button size="small" onClick={() => { setEntity(r); setMode(r.kind); }}>{reviewer ? 'Review' : 'View'}</Button>
          )}
        />
      </DataCard>

      {entity && (
        <DecisionDialog
          entity={entity}
          mode={mode}
          reviewer={reviewer}
          busy={busy}
          templateDetail={templateDetailQuery.data}
          onClose={() => setEntity(null)}
          onDecide={(decision, notes) => {
            if (mode === 'adoption') decideAdoption.mutate({ id: entity.id, decision, notes });
            else decideCampaign.mutate({ id: entity.id, decision, notes });
          }}
        />
      )}

      <Snackbar open={!!toast} autoHideDuration={3000} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}

function DecisionDialog({ entity, mode, reviewer, busy, onClose, onDecide, templateDetail }) {
  const [notes, setNotes] = useState('');
  const raw = entity.raw || {};
  const decided = entity.status === 'CHANGES_REQUESTED';
  const questions = templateDetail?.questions || [];

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>{mode === 'adoption' ? 'Template adoption request' : 'Campaign approval request'}</DialogTitle>
      <DialogContent dividers>
        {!reviewer && <Alert severity="info" sx={{ mb: 2 }}>Only the CCO or Tenant Admin can approve or reject.</Alert>}
        {decided && <Alert severity="warning" sx={{ mb: 2 }}>Changes were requested. Update the template and re-submit for approval.</Alert>}
        <Stack spacing={1}>
          <Typography variant="subtitle1">{entity.subject}</Typography>
          {mode === 'adoption' ? (
            <>
              <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 3 }}>
                <Typography variant="body2" color="text.secondary">Category: {raw.templateCategory || '—'}</Typography>
                <Typography variant="body2" color="text.secondary">Framework: {raw.templateFramework || '—'}</Typography>
                <Typography variant="body2" color="text.secondary">Version: {raw.templateVersion}</Typography>
                <Typography variant="body2" color="text.secondary">Questions: {questions.length || raw.questionCount || 0}</Typography>
              </Box>
              <Typography variant="body2" color="text.secondary">Requested by: {raw.requestedByName || '—'}</Typography>
              <Typography variant="body2" color="text.secondary">Purpose: {raw.purpose || '—'}</Typography>
              {raw.templateDescription && <Typography variant="body2" color="text.secondary">{raw.templateDescription}</Typography>}
              {raw.decisionNotes && decided && <Alert severity="info">Previous CCO feedback: {raw.decisionNotes}</Alert>}

              <Typography variant="subtitle2" sx={{ mt: 1 }}>Template questions</Typography>
              {questions.length === 0 ? (
                <Typography variant="body2" color="text.secondary">No questions in this template.</Typography>
              ) : (
                <TableContainer component={Paper} variant="outlined" sx={{ maxHeight: 320 }}>
                  <Table size="small" stickyHeader>
                    <TableHead>
                      <TableRow>
                        <TableCell>Question</TableCell>
                        <TableCell>Theme</TableCell>
                        <TableCell>Type</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {questions.map((q) => (
                        <TableRow key={q.questionId} hover>
                          <TableCell>{q.text}</TableCell>
                          <TableCell>{q.themeName || '—'}</TableCell>
                          <TableCell>{q.responseType || '—'}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
              )}
            </>
          ) : (
            <>
              <Typography variant="body2" color="text.secondary">Template: {raw.templateName || '—'}</Typography>
              <Typography variant="body2" color="text.secondary">Period: {raw.assessmentPeriod || '—'}</Typography>
              <Typography variant="body2" color="text.secondary">Starts: {raw.plannedStartDate || '—'} · Deadline: {raw.responseDeadline || '—'}</Typography>
            </>
          )}
          {!decided && (
            <TextField label="Decision notes" multiline minRows={2} value={notes} onChange={(e) => setNotes(e.target.value)} />
          )}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
        {!decided && (
          <>
            <Button color="error" startIcon={<XMarkIcon size={16} />} disabled={!reviewer || busy}
              onClick={() => onDecide('REJECTED', notes)}>
              Reject
            </Button>
            <Button variant="outlined" disabled={!reviewer || busy}
              onClick={() => onDecide('CHANGES_REQUESTED', notes)}>
              Request changes
            </Button>
            <Button variant="contained" startIcon={<CheckCircleIcon size={16} />} disabled={!reviewer || busy}
              onClick={() => onDecide('APPROVED', notes)}>
              Approve
            </Button>
          </>
        )}
      </DialogActions>
    </Dialog>
  );
}
