import { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { Box, Typography, CircularProgress, Alert, Button, Stack } from '@mui/material';
import {
  PageHeader, DetailHeader, DataCard, CoverageStrip, SectionTabs, SectionTable, StateBadge, TL,
  PencilSquareIcon, LinkIcon,
} from 'shared';
import { api } from '../services/api';
import { Field, FieldGrid } from '../components/detailKit';
import { useAuth } from '../contexts/AuthContext';
import { canWrite } from '../utils/rbac';
import CreateSourceDialog from '../components/sources/CreateSourceDialog';
import LinkControlsPicker from '../components/modals/LinkControlsPicker';

const KIND_LABEL = {
  REGULATION: 'Act',
  STANDARD: 'Standard',
  INTERNAL_POLICY: 'Internal Policy',
  PROCESS: 'Process',
};

const KIND_NOUN = {
  REGULATION: 'regulation',
  STANDARD: 'standard',
  INTERNAL_POLICY: 'policy',
  PROCESS: 'process',
};

const DESCRIPTION_HEADINGS = new Set([
  'Purpose', 'Scope', 'Key requirements', 'Key steps', 'Review', 'Owner & cadence',
]);

function parseDescription(text) {
  if (!text) return [];
  const blocks = text.split(/\n\s*\n/).map((b) => b.trim()).filter(Boolean);
  return blocks.map((block) => {
    const lines = block.split('\n').map((l) => l.trim()).filter(Boolean);
    const heading = lines.length && DESCRIPTION_HEADINGS.has(lines[0]) ? lines[0] : null;
    const body = heading ? lines.slice(1) : lines;
    const bullets = body.length > 0 && body.every((l) => l.startsWith('-'));
    return { heading, bullets, body };
  });
}

function SourceDescription({ text }) {
  const blocks = parseDescription(text);
  if (!blocks.length) return null;
  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2.5 }}>
      {blocks.map((b, i) => (
        <Box key={i}>
          {b.heading && (
            <Typography sx={{ fontSize: '0.75rem', fontWeight: 700, letterSpacing: '0.04em',
              textTransform: 'uppercase', color: TL.gray500, mb: 0.75 }}>{b.heading}</Typography>
          )}
          {b.bullets ? (
            <Box component="ul" sx={{ m: 0, pl: 2.5, display: 'flex', flexDirection: 'column', gap: 0.5 }}>
              {b.body.map((line, j) => (
                <Typography key={j} component="li" variant="body2" sx={{ color: TL.gray700, lineHeight: 1.5 }}>
                  {line.replace(/^-\s*/, '')}
                </Typography>
              ))}
            </Box>
          ) : (
            <Typography variant="body2" sx={{ color: TL.gray700, lineHeight: 1.6, whiteSpace: 'pre-wrap' }}>
              {b.body.join('\n')}
            </Typography>
          )}
        </Box>
      ))}
    </Box>
  );
}

const ellipsis = (w) => ({ maxWidth: w, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' });
const primarySx = { color: 'primary.main', fontWeight: 500 };
const monoMd = { fontFamily: TL.mono, fontSize: '0.75rem', color: TL.gray500 };

const STATE_TONE = { COMPLIANT: 'green', PARTIAL: 'amber', NON_COMPLIANT: 'red', NO_CONTROL: 'red', NOT_ASSESSED: 'gray', NO_REQUIREMENTS: 'gray', GAP: 'red' };
const STATE_LABEL = { COMPLIANT: 'Compliant', PARTIAL: 'Partial', NON_COMPLIANT: 'Non-compliant', NO_CONTROL: 'No control', NOT_ASSESSED: 'Not assessed', NO_REQUIREMENTS: 'No requirements', GAP: 'Gap' };

export default function ComplianceSourceDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const { user } = useAuth();
  const [tab, setTab] = useState('obligations');
  const [editing, setEditing] = useState(false);
  const [mapping, setMapping] = useState(false);

  const { data: source, isLoading, error } = useQuery({
    queryKey: ['sources', String(id)],
    queryFn: ({ signal }) => api.sources.detail(id, { signal }),
    enabled: !!id,
  });

  const writable = canWrite(user, 'SOURCES') && source?.kind !== 'REGULATION';

  const linkControls = useMutation({
    mutationFn: (controlIds) => api.sources.update(id, { controlIds }),
    onSuccess: () => { setMapping(false); qc.invalidateQueries({ queryKey: ['sources'] }); },
  });

  if (isLoading) {
    return <Box sx={{ display: 'flex', justifyContent: 'center', p: 4 }}><CircularProgress /></Box>;
  }
  if (error || !source) {
    return (
      <Box>
        <PageHeader title="Source" onBack={() => navigate('/sources')} backLabel="Back to Sources" />
        <Alert severity="error">{error?.message || 'Source not found'}</Alert>
      </Box>
    );
  }

  const controls = [...(source.directControls || []), ...(source.obligationControls || [])];
  const directCount = (source.directControls || []).length;
  const viaCount = (source.obligationControls || []).length;

  const showsObligations = source.kind === 'REGULATION' || source.kind === 'STANDARD';
  const activeTab = (!showsObligations && tab === 'obligations') ? 'controls' : tab;

  const tabs = [
    ...(showsObligations ? [{ key: 'obligations', label: 'Obligations', count: source.obligationCount }] : []),
    { key: 'controls', label: 'Controls', count: source.controlCount },
  ];

  const coverage = [
    ...(showsObligations ? [{ key: 'obligations', label: 'Obligations', value: source.obligationCount, tone: 'blue', active: activeTab === 'obligations' }] : []),
    { key: 'controls', label: 'Controls', value: source.controlCount, tone: 'teal', active: activeTab === 'controls' },
  ];

  const obligationColumns = [
    { id: 'title', label: 'Obligation', minWidth: 340, truncate: true, render: (r) => (
      <Typography variant="body2" sx={{ ...primarySx, ...ellipsis(400) }}>{r.title || '—'}</Typography>
    ) },
    { id: 'section', label: 'Section', minWidth: 130, render: (r) => (
      <Typography variant="body2" sx={monoMd}>{[r.obligationNumber ? `#${r.obligationNumber}` : null, r.sectionReference].filter(Boolean).join(' · ') || '—'}</Typography>
    ) },
    { id: 'state', label: 'Compliance', minWidth: 140, render: (r) => (r.complianceState
      ? <StateBadge value={r.complianceState} label={STATE_LABEL[r.complianceState] || r.complianceState} tone={STATE_TONE[r.complianceState] || 'gray'} />
      : <Typography variant="body2" color="text.secondary">—</Typography>) },
  ];

  const controlColumns = [
    { id: 'name', label: 'Control', minWidth: 320, truncate: true, render: (r) => (
      <Box sx={{ minWidth: 0 }}>
        <Typography variant="body2" sx={{ ...primarySx, ...ellipsis(420) }}>{r.name || '—'}</Typography>
        {r.controlNumber && <Typography sx={{ display: 'block', fontSize: '0.75rem', color: TL.gray500 }}>{r.controlNumber}</Typography>}
      </Box>
    ) },
    { id: 'status', label: 'Status', minWidth: 120, render: (r) => (r.status ? <StateBadge value={r.status} /> : <Typography variant="body2">—</Typography>) },
  ];

  return (
    <Box>
      <DetailHeader
        band
        onBack={() => navigate('/sources')}
        backLabel="Back to Regulations"
        title={source.name}
        status={KIND_LABEL[source.kind] || source.kind}
        meta={
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, flexWrap: 'wrap' }}>
            {source.issuer && <Typography variant="body2" sx={{ color: TL.gray500 }}>{source.issuer}</Typography>}
            {source.versionLabel && <Typography variant="body2" sx={{ color: TL.gray500 }}>v{source.versionLabel}</Typography>}
            {source.jurisdiction && <Typography variant="body2" sx={{ color: TL.gray500 }}>{source.jurisdiction}</Typography>}
          </Box>
        }
        right={writable ? (
          <Stack direction="row" spacing={1}>
            <Button variant="outlined" startIcon={<LinkIcon size={16} />} onClick={() => setMapping(true)}>Map controls</Button>
            <Button variant="contained" startIcon={<PencilSquareIcon size={16} />} onClick={() => setEditing(true)}>
              Edit {KIND_NOUN[source.kind] || 'source'}
            </Button>
          </Stack>
        ) : null}
      />

      <DataCard title="Details">
        <Box sx={{ p: 2 }}>
          <FieldGrid>
            <Field label="Kind" value={KIND_LABEL[source.kind] || source.kind} />
            <Field label="Code" value={source.code} />
            {!source.isInternal && <Field label="Issuer" value={source.issuer} />}
            {!source.isInternal && <Field label="Jurisdiction" value={source.jurisdiction} />}
            {!source.isInternal && <Field label="Version" value={source.versionLabel} />}
            <Field label="Status" value={source.status} />
          </FieldGrid>
          {source.sourceUrl && (
            <Box sx={{ mt: 2 }}>
              <Typography variant="caption" color="text.secondary">Source URL</Typography>
              <Typography variant="body2" component="a" href={source.sourceUrl} target="_blank" rel="noreferrer"
                sx={{ display: 'block', color: 'primary.main', wordBreak: 'break-all' }}>{source.sourceUrl}</Typography>
            </Box>
          )}
        </Box>
      </DataCard>

      {source.description && (
        <DataCard title="Overview" sx={{ mt: 2 }}>
          <SourceDescription text={source.description} />
        </DataCard>
      )}

      <CoverageStrip title="Coverage" items={coverage} onTileClick={(k) => setTab(k)} />

      <SectionTabs tabs={tabs} value={activeTab} onChange={setTab} sx={{ mb: 2 }} />

      {activeTab === 'obligations' && (
        <SectionTable
          columns={obligationColumns}
          rows={source.obligations || []}
          total={(source.obligations || []).length}
          page={0}
          size={Math.max((source.obligations || []).length, 1)}
          rowKey={(r) => r.obligationId}
          onRowClick={(r) => navigate(`/obligations/${r.obligationId}`)}
          emptyMessage="No obligations attached to this source."
        />
      )}

      {activeTab === 'controls' && (
        <SectionTable
          columns={controlColumns}
          rows={controls}
          total={controls.length}
          page={0}
          size={Math.max(controls.length, 1)}
          rowKey={(r) => r.controlId}
          onRowClick={(r) => navigate(`/controls?controlId=${r.controlId}`)}
          emptyMessage="No controls linked to this source."
        />
      )}

      {activeTab === 'controls' && controls.length > 0 && (
        <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 1 }}>
          {directCount} linked directly · {viaCount} via obligations
        </Typography>
      )}

      {editing && (
        <CreateSourceDialog
          source={source}
          onClose={() => setEditing(false)}
          onSaved={() => { setEditing(false); qc.invalidateQueries({ queryKey: ['sources'] }); }}
        />
      )}

      {mapping && (
        <LinkControlsPicker
          open
          initialIds={(source.directControls || []).map((c) => c.controlId)}
          onClose={() => setMapping(false)}
          onSave={(ids) => linkControls.mutate(ids)}
        />
      )}
    </Box>
  );
}
