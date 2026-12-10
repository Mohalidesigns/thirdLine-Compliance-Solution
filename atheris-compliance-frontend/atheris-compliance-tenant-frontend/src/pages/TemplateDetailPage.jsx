import { useMemo } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Box, Button, Chip, CircularProgress, Typography } from '@mui/material';
import {
  DetailHeader, DataCard, SectionTable, ArrowLeftIcon,
} from 'shared';
import { api } from '../services/api';
import { Field, FieldGrid } from '../components/detailKit';
import { responseTypeLabel } from '../components/assessments/QuestionBankTab';
import { statusLabel } from '../components/assessments/TemplatesTab';

export default function TemplateDetailPage() {
  const navigate = useNavigate();
  const { id } = useParams();
  const templateId = Number(id);

  const query = useQuery({
    queryKey: ['assessments', 'template', String(templateId)],
    queryFn: ({ signal }) => api.assessments.template(templateId, { signal }),
    enabled: Number.isFinite(templateId),
  });
  const t = query.data;

  const rows = useMemo(
    () => (t?.questions || []).slice().sort((a, b) => (a.ordinal ?? 0) - (b.ordinal ?? 0)),
    [t]);
  const sections = useMemo(() => {
    const acc = {};
    rows.forEach((q) => { const k = q.section || 'General'; acc[k] = (acc[k] || 0) + 1; });
    return acc;
  }, [rows]);

  const columns = [
    { id: 'text', label: 'Question', minWidth: 320, render: (r) => r.text },
    { id: 'section', label: 'Section', render: (r) => r.section || '—' },
    { id: 'theme', label: 'Theme', render: (r) => r.themeName || '—' },
    { id: 'type', label: 'Type', render: (r) => responseTypeLabel(r.responseType) },
    { id: 'mandatory', label: 'Requirement', render: (r) => (
      <Box sx={{ display: 'flex', gap: 0.5, flexWrap: 'wrap' }}>
        {r.isMandatory && <Chip size="small" label="Mandatory" />}
        {r.evidenceRequired && <Chip size="small" color="warning" label="Evidence" />}
      </Box>
    ) },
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
        subtitle={`${t.category || 'Uncategorised'} · ${t.framework || 'No framework'}`}
        onBack={() => navigate('/assessments?tab=templates')}
        status={t.adopted ? 'Active' : 'Available'}
        statusTone={t.adopted ? 'green' : 'blue'}
        meta={
          <Box sx={{ display: 'flex', gap: 1, alignItems: 'center', flexWrap: 'wrap' }}>
            <Chip size="small" variant="outlined" label={`v${t.version ?? 1}`} />
            <Chip size="small" variant="outlined" label={`${rows.length} questions`} />
          </Box>
        }
      />

      <DataCard title="Template details">
        <Box sx={{ p: 2 }}>
          <FieldGrid>
            <Field label="Category" value={t.category} />
            <Field label="Framework" value={t.framework} />
            <Field label="Version" value={t.version} />
            <Field label="Questions" value={rows.length} />
            <Field label="Owner" value={t.ownerName} />
            <Field label="Status" value={t.adopted ? 'Active (adopted)' : statusLabel(t.status)} />
          </FieldGrid>
          {t.description && (
            <Box sx={{ mt: 2 }}>
              <Typography variant="caption" color="text.secondary">Description</Typography>
              <Typography variant="body2">{t.description}</Typography>
            </Box>
          )}
        </Box>
      </DataCard>

      <DataCard title="Sections" subtitle={`${Object.keys(sections).length} section(s)`}>
        <Box sx={{ p: 2, display: 'flex', gap: 0.5, flexWrap: 'wrap' }}>
          {Object.entries(sections).map(([name, count]) => <Chip key={name} size="small" label={`${name} · ${count}`} />)}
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
    </Box>
  );
}
