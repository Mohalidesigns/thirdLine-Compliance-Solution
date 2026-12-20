import { useState } from 'react';
import {
  Dialog, DialogTitle, DialogContent, DialogActions, Button, TextField, Box,
  Typography, Alert, Stack, CircularProgress, Divider,
} from '@mui/material';
import { PlusIcon } from 'shared';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import QuestionPicker from './QuestionPicker';
import LinkObligationsPicker from '../modals/LinkObligationsPicker';

export default function TemplateDialog({ template, writable, onClose, onSaved }) {
  const editing = !!template.templateId;
  const detailQuery = useQuery({
    queryKey: ['assessments', 'template', String(template.templateId)],
    queryFn: ({ signal }) => api.assessments.template(template.templateId, { signal }),
    enabled: editing,
  });

  const loading = editing && detailQuery.isPending;
  const data = editing ? detailQuery.data : template;

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>{editing ? 'Edit template' : 'New template'}</DialogTitle>
      {loading || !data ? (
        <DialogContent dividers>
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}><CircularProgress /></Box>
        </DialogContent>
      ) : (
        <TemplateForm key={editing ? detailQuery.dataUpdatedAt : 'new'} template={template} data={data}
          writable={writable} onClose={onClose} onSaved={onSaved} />
      )}
    </Dialog>
  );
}

function TemplateForm({ template, data, writable, onClose, onSaved }) {
  const qc = useQueryClient();
  const editing = !!template.templateId;
  const adopted = !!template.adopted;

  const [meta, setMeta] = useState({
    name: data.name || '',
    category: data.category || '',
    framework: data.framework || '',
    description: data.description || '',
  });
  const [questionIds, setQuestionIds] = useState(() => (data.questions || []).map((q) => String(q.questionId)));
  const [obligations, setObligations] = useState(() => (data.obligations || []).map((o) => ({ obligationId: o.obligationId, title: o.title, actName: o.actName, obligationNumber: o.obligationNumber, sectionReference: o.sectionReference })));
  const [picker, setPicker] = useState(false);
  const [obligationPicker, setObligationPicker] = useState(false);
  const [error, setError] = useState('');

  const setM = (k, v) => setMeta((m) => ({ ...m, [k]: v }));
  const orderedIds = questionIds;
  const detailQuestions = data.questions || [];

  const questionText = (id) => {
    const q = detailQuestions.find((x) => String(x.questionId) === String(id));
    return q ? q.text : `Question #${id}`;
  };

  const applyPick = (ids) => setQuestionIds(ids.map(String));

  const removeQuestion = (id) => setQuestionIds((prev) => prev.filter((x) => String(x) !== String(id)));

  const save = useMutation({
    mutationFn: () => {
      const payload = {
        ...meta,
        questions: orderedIds.map((id, idx) => ({ questionId: Number(id), section: null, ordinal: idx })),
        obligationIds: obligations.map((o) => o.obligationId),
      };
      return editing
        ? api.assessments.updateTemplate(template.templateId, payload)
        : api.assessments.createTemplate(payload);
    },
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); onSaved(); },
    onError: (e) => setError(e.message || 'Could not save the template.'),
  });

  return (
    <>
      <DialogContent dividers>
        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
        {adopted && <Alert severity="info" sx={{ mb: 2 }}>Saving changes to this active template submits it for CCO re-approval and pauses new campaigns until approved.</Alert>}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap' }}>
            <TextField label="Template name" required sx={{ flex: '1 1 260px' }} value={meta.name}
              onChange={(e) => setM('name', e.target.value)} />
            <TextField label="Category" sx={{ width: 200 }} value={meta.category}
              onChange={(e) => setM('category', e.target.value)} />
          </Box>
          <TextField label="Description" multiline minRows={2} value={meta.description}
            onChange={(e) => setM('description', e.target.value)} />

          <Divider />
          <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 2, flexWrap: 'wrap' }}>
            <Typography variant="subtitle2">Template questions ({orderedIds.length})</Typography>
            <Button size="small" variant="outlined" startIcon={<PlusIcon size={16} />} onClick={() => setPicker(true)}>
              Add questions
            </Button>
          </Box>

          {orderedIds.length === 0 ? (
            <Typography variant="body2" color="text.secondary">No questions added yet.</Typography>
          ) : orderedIds.map((id) => (
            <Box key={id} sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
              <Typography variant="body2" sx={{ flex: 1 }}>{questionText(id)}</Typography>
              <Button size="small" color="error" onClick={() => removeQuestion(id)}>Remove</Button>
            </Box>
          ))}

          <Divider />
          <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 2, flexWrap: 'wrap' }}>
            <Typography variant="subtitle2">
              Mapped obligations ({obligations.length})
              <Typography component="span" variant="caption" color="text.secondary" sx={{ ml: 1 }}>
                optional — answers can rate these obligations
              </Typography>
            </Typography>
            <Button size="small" variant="outlined" startIcon={<PlusIcon size={16} />} onClick={() => setObligationPicker(true)}>
              Map obligations
            </Button>
          </Box>
          {obligations.length === 0 ? (
            <Typography variant="body2" color="text.secondary">No obligations mapped — the assessment will run standalone.</Typography>
          ) : obligations.map((o) => (
            <Box key={o.obligationId} sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
              <Box sx={{ flex: 1 }}>
                <Typography variant="body2">{o.title || `Obligation #${o.obligationId}`}</Typography>
                <Typography variant="caption" color="text.secondary">
                  {[o.obligationNumber ? `#${o.obligationNumber}` : null, o.sectionReference, o.actName].filter(Boolean).join(' · ')}
                </Typography>
              </Box>
              <Button size="small" color="error"
                onClick={() => setObligations((prev) => prev.filter((x) => x.obligationId !== o.obligationId))}>Remove</Button>
            </Box>
          ))}
        </Stack>
      </DialogContent>

      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!writable || !meta.name.trim() || save.isPending}
          onClick={() => save.mutate()}>
          {save.isPending ? 'Saving…' : 'Save'}
        </Button>
      </DialogActions>

      {picker && (
        <QuestionPicker open initialIds={orderedIds.map(Number)} onClose={() => setPicker(false)} onSave={applyPick} />
      )}

      {obligationPicker && (
        <LinkObligationsPicker open initialIds={obligations.map((o) => o.obligationId)}
          onClose={() => setObligationPicker(false)}
          onSave={(ids, rows) => setObligations(
            ids.map((id) => {
              const r = rows.find((x) => x.obligationId === id) || {};
              return { obligationId: id, title: r.title || r.name, actName: r.actName, obligationNumber: r.obligationNumber, sectionReference: r.sectionReference };
            }))} />
      )}
    </>
  );
}
