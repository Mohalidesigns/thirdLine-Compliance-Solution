import { useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Box, Button, Chip, CircularProgress, Typography, Alert } from '@mui/material';
import {
  DetailHeader, DataCard, SectionTable, ArrowLeftIcon, PencilSquareIcon,
} from 'shared';
import { api } from '../services/api';
import { Field, FieldGrid } from '../components/detailKit';
import TemplateDialog from '../components/assessments/TemplateDialog';
import { useAuth } from '../contexts/AuthContext';
import { canWrite } from '../utils/rbac';

export default function TemplateDetailPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const { id } = useParams();
  const templateId = Number(id);
  const { user } = useAuth();
  const canEditTemplate = canWrite(user, 'ASSESSMENTS');
  const [editing, setEditing] = useState(false);

  const query = useQuery({
    queryKey: ['assessments', 'template', String(templateId)],
    queryFn: ({ signal }) => api.assessments.template(templateId, { signal }),
    enabled: Number.isFinite(templateId),
  });
  const t = query.data;

  const rows = useMemo(
    () => (t?.questions || []).slice().sort((a, b) => (a.ordinal ?? 0) - (b.ordinal ?? 0)),
    [t]);

  const columns = [
    { id: 'text', label: 'Question', minWidth: 300, render: (r) => r.text },
    { id: 'section', label: 'Section', render: (r) => r.section || '—' },
    { id: 'criticality', label: 'Criticality', render: (r) => (
      r.criticality === 'Critical'
        ? <Chip size="small" color="error" label="Critical" />
        : r.criticality === 'Info'
          ? <Chip size="small" label="Info" />
          : <Chip size="small" variant="outlined" label="Standard" />
    ) },
    { id: 'evidence', label: 'Evidence to attach', minWidth: 200, render: (r) => r.evidenceToAttach || '—' },
  ];

  if (query.isPending) {
    return <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}><CircularProgress /></Box>;
  }
  if (query.isError || !t) {
    return (
      <Box sx={{ p: 3 }}>
        <Typography color="error.main">Template not found.</Typography>
        <Button sx={{ mt: 2 }} startIcon={<ArrowLeftIcon size={16} />} onClick={() => navigate('/assessments?tab=templates')}>Back to templates</Button>
      </Box>
    );
  }

  return (
    <Box>
      <DetailHeader
        band
        title={t.name}
        subtitle={`${t.category || 'Uncategorised'}`}
        onBack={() => navigate('/assessments?tab=templates')}
        status={t.adopted ? (t.pendingApproval ? 'Pending approval' : 'Active') : 'Available'}
        statusTone={t.adopted ? (t.pendingApproval ? 'orange' : 'green') : 'blue'}
        meta={
          <Box sx={{ display: 'flex', gap: 1, alignItems: 'center', flexWrap: 'wrap' }}>
            <Chip size="small" variant="outlined" label={`v${t.version ?? 1}`} />
            <Chip size="small" variant="outlined" label={`${rows.length} questions`} />
          </Box>
        }
        right={canEditTemplate ? (
          <Button variant="contained" startIcon={<PencilSquareIcon size={16} />} onClick={() => setEditing(true)}>Edit template</Button>
        ) : null}
      />

      {t.adopted && t.pendingApproval && (
        <Alert severity="warning" sx={{ mb: 2 }}>
          This template has changes awaiting CCO re-approval and cannot be used for new campaigns until approved.
        </Alert>
      )}

      <DataCard title="Template details">
        <Box sx={{ p: 2 }}>
          <FieldGrid>
            <Field label="Category" value={t.category} />
            <Field label="Version" value={t.version} />
            <Field label="Approval" value={t.adopted
              ? (t.pendingApproval ? `Pending re-approval (last approved v${t.approvedVersion ?? '—'})` : `Approved v${t.approvedVersion ?? t.version}`)
              : 'Not adopted'} />
            <Field label="Questions" value={rows.length} />
            <Field label="Status" value={t.adopted ? (t.pendingApproval ? 'Pending approval' : 'Active (adopted)') : 'Available'} />
          </FieldGrid>
          {t.appliesTo && (
            <Box sx={{ mt: 2 }}>
              <Typography variant="caption" color="text.secondary">Applies to</Typography>
              <Typography variant="body2">{t.appliesTo}</Typography>
            </Box>
          )}
          {t.versionNote && (
            <Box sx={{ mt: 2 }}>
              <Typography variant="caption" color="text.secondary">Version / status note</Typography>
              <Typography variant="body2">{t.versionNote}</Typography>
            </Box>
          )}
          {t.description && (
            <Box sx={{ mt: 2 }}>
              <Typography variant="caption" color="text.secondary">Description</Typography>
              <Typography variant="body2">{t.description}</Typography>
            </Box>
          )}
        </Box>
      </DataCard>

      <DataCard title="Questions" subtitle={`${rows.length} question(s)`}>
        <SectionTable
          columns={columns}
          rows={rows}
          total={rows.length}
          page={0}
          size={rows.length || 20}
          rowKey={(r) => r.questionId}
          emptyMessage="No questions in this template."
        />
      </DataCard>

      <DataCard title="Mapped obligations" subtitle={`${(t.obligations || []).length} obligation(s)`}>
        {(t.obligations || []).length === 0 ? (
          <Box sx={{ p: 2 }}>
            <Typography variant="body2" color="text.secondary">
              No obligations mapped — this template runs standalone without affecting obligation compliance.
            </Typography>
          </Box>
        ) : (
          <SectionTable
            columns={[
              { id: 'title', label: 'Obligation', minWidth: 280, render: (r) => r.title || `Obligation #${r.obligationId}` },
              { id: 'actName', label: 'Act / Regulation', render: (r) => r.actName || '—' },
            ]}
            rows={t.obligations}
            total={t.obligations.length}
            page={0}
            size={t.obligations.length || 20}
            rowKey={(r) => r.obligationId}
          />
        )}
      </DataCard>

      {editing && (
        <TemplateDialog
          key={templateId}
          template={t}
          writable={canEditTemplate}
          onClose={() => setEditing(false)}
          onSaved={() => { setEditing(false); qc.invalidateQueries({ queryKey: ['assessments'] }); query.refetch(); }}
        />
      )}
    </Box>
  );
}
