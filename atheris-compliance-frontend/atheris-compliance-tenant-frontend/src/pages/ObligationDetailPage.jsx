import { useMemo, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useQuery, useQueryClient, useMutation } from '@tanstack/react-query';
import {
  Box, Typography, Button, CircularProgress, Alert, IconButton, Snackbar,
} from '@mui/material';
import {
  DetailHeader, SectionTabs, SectionTable, DataCard, StatusBadge,
  controlRegisterColumns, returnColumns,  PencilSquareIcon, ArrowUpTrayIcon, ArrowDownTrayIcon, LinkIcon, ArrowLeftIcon,
} from 'shared';
import { api } from '../services/api';
import ViewTaskButton from '../components/tasks/ViewTaskButton';
import CreateObligationDialog from '../components/modals/CreateObligationDialog';
import LinkControlsModal from '../components/modals/LinkControlsModal';
import LinkSanctionsModal from '../components/modals/LinkSanctionsModal';
import MapReturnModal from '../components/modals/MapReturnModal';
import EvidenceUploadModal from '../components/modals/EvidenceUploadModal';
import OwnerModal from '../components/modals/OwnerModal';
import AddRequirementDialog from '../components/modals/AddRequirementDialog';
import ActivateControlsDialog from '../components/modals/ActivateControlsDialog';
import RequirementsList from '../components/requirements/RequirementsList';
import RequirementDrawer from '../components/requirements/RequirementDrawer';
import { Field, FieldGrid, Section, RiskChip } from '../components/detailKit';

function formatDate(d) {
  if (!d) return '—';
  return new Date(d).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
}

const TABS = [
  { key: 'requirements', label: 'Requirements' },
  { key: 'controls', label: 'Controls' },
  { key: 'returns', label: 'Returns' },
  { key: 'sanctions', label: 'Sanctions' },
  { key: 'evidence', label: 'Evidence' },
];

const SANCTION_TAB_COLUMNS = [
  { id: 'penaltyDetails', label: 'Penalty', minWidth: 340, truncate: true, maxWidth: 520,
    render: (r) => <Typography variant="body2" sx={{ maxWidth: 520, overflow: 'hidden',
      textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{r.penaltyDetails || r.sanctionType || '—'}</Typography> },
];

const EVIDENCE_CATEGORY_LABEL = {
  control_tests: 'Control tests', findings: 'Findings', returns: 'Returns',
  obligations: 'Obligations', controls: 'Controls', other: 'Other',
};
const EVIDENCE_CATEGORY_TONE = {
  control_tests: 'blue', findings: 'red', returns: 'green',
  obligations: 'amber', controls: 'orange',
};

const EVIDENCE_COLUMNS = [
  { id: 'originalName', label: 'File', minWidth: 240, truncate: true, maxWidth: 300 },
  { id: 'category', label: 'Category', minWidth: 130,
    render: (r) => <StatusBadge tone={EVIDENCE_CATEGORY_TONE[r.category] || 'gray'}
      label={EVIDENCE_CATEGORY_LABEL[r.category] || r.category || '—'} /> },
  { id: 'linkedLabel', label: 'Via', minWidth: 220, truncate: true, maxWidth: 300,
    render: (r) => <Typography variant="body2" color="text.secondary">{r.linkedLabel || '—'}</Typography> },
  { id: 'uploadedByName', label: 'Uploaded By', minWidth: 150,
    render: (r) => <Typography variant="body2">{r.uploadedByName || '—'}</Typography> },
  { id: 'createdAt', label: 'Date', minWidth: 120,
    render: (r) => <Typography variant="body2" color="text.secondary">{formatDate(r.createdAt)}</Typography> },
];

export default function ObligationDetailPage() {
  const navigate = useNavigate();
  const { id } = useParams();
  const [searchParams] = useSearchParams();
  const fromTasks = searchParams.get('from') === 'tasks';
  const obligationId = Number(id);
  const queryClient = useQueryClient();

  const [tab, setTab] = useState('requirements');
  const [addRequirementOpen, setAddRequirementOpen] = useState(false);
  const [requirementOpen, setRequirementOpen] = useState(null);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [activeModal, setActiveModal] = useState(null);
  const [editOpen, setEditOpen] = useState(false);
  const [activatePrompt, setActivatePrompt] = useState(false);
  const [snack, setSnack] = useState(null);
  const size = 10;

  const { data: selected, isLoading, error } = useQuery({
    queryKey: ['obligations', 'detail', String(id)],
    queryFn: ({ signal }) => api.obligations.obligationDetail(obligationId, signal),
    enabled: !!obligationId,
  });

  const { data: requirements = [] } = useQuery({
    queryKey: ['requirements', 'obligation', String(id)],
    queryFn: ({ signal }) => api.requirements.forObligation(obligationId, { signal }),
    enabled: !!obligationId,
  });

  const { data: evidenceRollup = [] } = useQuery({
    queryKey: ['evidence', 'forObligation', String(id)],
    queryFn: ({ signal }) => api.evidence.forObligation(obligationId, { signal }),
    enabled: !!obligationId,
  });

  const notify = (severity, message) => setSnack({ severity, message });
  const onSaved = (message) => async () => {
    await queryClient.invalidateQueries({ queryKey: ['obligations'] });
    await queryClient.invalidateQueries({ queryKey: ['evidence', 'forObligation', String(id)] });
    notify('success', message);
  };

  const toggleActive = useMutation({
    mutationFn: (activateControlIds = []) => api.obligations.setActive(obligationId, !selected?.active, activateControlIds),
    onSuccess: (_r, activateControlIds) => {
      queryClient.invalidateQueries({ queryKey: ['obligations'] });
      queryClient.invalidateQueries({ queryKey: ['controls'] });
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      const extra = activateControlIds?.length ? ` ${activateControlIds.length} linked control(s) activated.` : '';
      notify('success', (selected?.active ? 'Obligation deactivated.' : 'Obligation activated.') + extra);
    },
    onError: (e) => notify('error', e.message || 'Failed to change status.'),
  });

  const inactiveLinked = useMemo(
    () => (selected?.linkedControls || []).filter((c) => c.status === 'Inactive'), [selected]);

  const onToggleActive = () => {
    if (!selected?.active && inactiveLinked.length > 0) { setActivatePrompt(true); return; }
    toggleActive.mutate([]);
  };

  const controls = useMemo(() => selected?.linkedControls || [], [selected]);
  const returns = useMemo(() => selected?.linkedReturns || [], [selected]);
  const sanctions = useMemo(() => selected?.sanctions || [], [selected]);
  const evidence = useMemo(() => evidenceRollup, [evidenceRollup]);

  const editInitial = useMemo(() => selected ? {
    obligationId: selected.obligationId,
    instrumentId: selected.instrumentId,
    name: selected.title || selected.name || '',
    tenantRegulatorId: selected.tenantRegulatorId ?? '',
    areaOfFocus: selected.areaOfFocus || '',
    sectionReference: selected.sectionReference || '',
    effectiveDate: selected.effectiveDate || '',
    impactRating: selected.impactRating || '',
    likelihoodRating: selected.likelihoodRating || '',
    assignedOwnerId: selected.assignedOwnerId ?? null,
    linkedControlIds: selected.linkedControlIds || [],
    linkedReturnIds: selected.linkedReturnIds || [],
  } : null, [selected]);

  const requirementsWithId = useMemo(
    () => requirements.map((r) => ({ ...r, id: r.requirementId })), [requirements]);
  const gapCount = requirements.filter((r) => r.gap).length;

  const counts = {
    requirements: requirements.length,
    controls: controls.length, returns: returns.length, sanctions: sanctions.length,
    evidence: evidence.length,
  };

  const switchTab = (k) => { setTab(k); setPage(0); setSearch(''); };

  const rowsByTab = { requirements: requirementsWithId, controls, returns, sanctions, evidence };
  const rawRows = rowsByTab[tab] || [];
  const filtered = search
    ? rawRows.filter((r) => JSON.stringify(r).toLowerCase().includes(search.toLowerCase()))
    : rawRows;
  const pageRows = filtered.slice(page * size, (page + 1) * size);

  const actionFor = {
    requirements: <Button size="small" variant="contained" startIcon={<PencilSquareIcon size={16} />}
      onClick={() => setAddRequirementOpen(true)}>Add requirement</Button>,
    controls: <Button size="small" variant="contained" startIcon={<PencilSquareIcon size={16} />}
      onClick={() => setActiveModal('controls')}>Link controls</Button>,
    returns: <Button size="small" variant="contained" startIcon={<PencilSquareIcon size={16} />}
      onClick={() => setActiveModal('returns')}>Map return</Button>,
    sanctions: <Button size="small" variant="contained" startIcon={<PencilSquareIcon size={16} />}
      onClick={() => setActiveModal('sanctions')}>Link sanctions</Button>,
    evidence: <Button size="small" variant="contained" startIcon={<ArrowUpTrayIcon size={16} />}
      onClick={() => setActiveModal('evidence')}>Upload</Button>,
  };

  const columnsByTab = {
    controls: controlRegisterColumns(),
    returns: returnColumns(),
    sanctions: SANCTION_TAB_COLUMNS,
    evidence: EVIDENCE_COLUMNS,
  };

  const rowNavigate = {
    controls: (r) => navigate(`/controls?controlId=${r.controlId}`),
    returns: (r) => navigate(`/returns/${r.returnId}`),
    sanctions: () => navigate('/sanctions'),
    evidence: () => navigate('/evidence'),
  };
  const rowId = { controls: (r) => r.controlId, returns: (r) => r.returnId, sanctions: (r) => r.sanctionId };

  async function handleDownloadEvidence(ev) {
    try {
      const { blob, name } = await api.evidence.download(ev.fileId);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url; a.download = name; document.body.appendChild(a); a.click(); a.remove();
      URL.revokeObjectURL(url);
    } catch { notify('error', 'Failed to download evidence.'); }
  }

  if (isLoading) {
    return <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}><CircularProgress /></Box>;
  }
  if (error || !selected) {
    return (
      <Box>
        <Button variant="outlined" startIcon={<ArrowLeftIcon size={16} />} onClick={() => navigate('/obligations')} sx={{ mb: 2 }}>
          Back to Obligations
        </Button>
        <Alert severity="error">{error?.message || 'Failed to load obligation detail.'}</Alert>
      </Box>
    );
  }

  const complianceTone = {
    COMPLIANT: 'green', PARTIAL: 'amber', NON_COMPLIANT: 'red',
    NO_CONTROL: 'red', GAP: 'red', NO_REQUIREMENTS: 'gray',
  }[selected.complianceState] || 'gray';

  const complianceLabel = {
    COMPLIANT: 'Compliant', PARTIAL: 'Partial', NON_COMPLIANT: 'Non-compliant',
    NO_CONTROL: 'No control', GAP: 'Coverage gap', NO_REQUIREMENTS: 'No requirements',
  }[selected.complianceState] || selected.complianceState;

  return (
    <Box>
      <DetailHeader
        band
        onBack={() => navigate(fromTasks ? '/tasks' : '/obligations')}
        backLabel={fromTasks ? 'Back to Tasks' : 'Back to Obligations'}
        title={selected.title || selected.name || 'Untitled obligation'}
        status={complianceLabel}
        statusTone={complianceTone}
        meta={(
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.75, flexWrap: 'wrap' }}>
            <StatusBadge label={selected.active ? 'Active' : 'Inactive'} tone={selected.active ? 'green' : 'gray'} />
            {selected.actName && (
              <Typography variant="body2" sx={{ color: 'primary.main', fontWeight: 500, mr: 0.5, display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
                <LinkIcon size={14} />
                {selected.actName}
              </Typography>
            )}
          </Box>
        )}
        right={(
          <Box sx={{ display: 'flex', gap: 1 }}>
            <ViewTaskButton subjectType="OBLIGATION" subjectId={obligationId} category="OBLIGATIONS" />
            <Button size="small" variant="outlined" color={selected.active ? 'inherit' : 'success'}
              onClick={onToggleActive} disabled={toggleActive.isPending}>
              {selected.active ? 'Deactivate' : 'Activate'}
            </Button>
            <Button size="small" variant="outlined" startIcon={<PencilSquareIcon size={16} />}
              onClick={() => setEditOpen(true)}>Edit</Button>
          </Box>
        )}
      />

      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: '1fr 1fr' }, gap: 2, mb: 2 }}>
        <Section title="Details" sx={{ mb: 0 }} contentSx={{ pt: 2, pb: 1.5, px: 2 }}>
          <FieldGrid min={150} gap={1.5} sx={{ gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' } }}>
            <Field label="Regulator" value={selected.regulatorAbbreviation || selected.regulatorName} />
            <Field label="Area of focus" value={selected.areaOfFocus} />
            <Field label="Section reference" value={selected.sectionReference} mono />
            <Field label="Effective date" value={selected.effectiveDate ? formatDate(selected.effectiveDate) : '—'} />
          </FieldGrid>
        </Section>

        <Section title="Risk assessment" sx={{ mb: 0 }} contentSx={{ pt: 2, pb: 1.5, px: 2 }}>
          <FieldGrid min={150} gap={1.5} sx={{ gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' } }}>
            <Field label="Impact" value={selected.impactRating} />
            <Field label="Likelihood" value={selected.likelihoodRating} />
            <Field label="Inherent risk">
              <RiskChip rating={selected.inherentRiskRating} likelihood={selected.likelihoodRating} impact={selected.impactRating} />
            </Field>
            <Field label="Residual risk">
              <RiskChip rating={selected.residualRiskRating} likelihood={selected.residualLikelihood} impact={selected.residualImpact} />
            </Field>
          </FieldGrid>
        </Section>
      </Box>

      <SectionTabs
        tabs={TABS.map((t) => ({ ...t, count: counts[t.key] }))}
        value={tab}
        onChange={switchTab}
        sx={{ mb: 2 }}
      />

      {tab === 'requirements' ? (
        <DataCard>
          <RequirementsList
            requirements={requirements}
            onOpen={(r) => setRequirementOpen(r)}
          />
          <Box sx={{ display: 'flex', justifyContent: 'flex-end', mt: 2 }}>
            <Button size="small" variant="contained" startIcon={<PencilSquareIcon size={16} />}
              onClick={() => setAddRequirementOpen(true)}>Add requirement</Button>
          </Box>
        </DataCard>
      ) : (
        <SectionTable
          rows={pageRows}
          total={filtered.length}
          page={page}
          size={size}
          dense
          onPage={setPage}
          rowKey={(r) => rowId[tab] ? rowId[tab](r) : `${tab}-${pageRows.indexOf(r)}`}
          onRowClick={rowNavigate[tab]}
          search={{ value: search, onChange: (v) => { setSearch(v); setPage(0); }, placeholder: `Search ${tab}…`, action: actionFor[tab] }}
          emptyMessage={tab === 'evidence'
            ? 'No evidence yet. Files attached to this obligation\u2019s control tests, findings and returns appear here.'
            : `No ${tab} recorded for this obligation.`}
          columns={columnsByTab[tab]}
          actions={tab === 'evidence' ? (ev) => (
            <IconButton size="small" title="Download" onClick={() => handleDownloadEvidence(ev)}><ArrowDownTrayIcon size={16} /></IconButton>
          ) : undefined}
        />
      )}

      <RequirementDrawer
        open={!!requirementOpen}
        onClose={() => setRequirementOpen(null)}
        requirement={requirementOpen}
        onSaved={() => notify('success', 'Controls updated')}
        onError={(m) => notify('error', m)}
      />
      <AddRequirementDialog
        open={addRequirementOpen}
        onClose={() => setAddRequirementOpen(false)}
        obligationId={obligationId}
        onSaved={() => { queryClient.invalidateQueries({ queryKey: ['requirements'] }); notify('success', 'Requirement added'); }}
        onError={(m) => notify('error', m)}
      />
      <OwnerModal open={activeModal === 'owner'} onClose={() => setActiveModal(null)}
        obligationId={obligationId}
        initial={{ assignedOwnerId: selected.assignedOwnerId }}
        onSaved={onSaved('Accountable owner updated')} onError={notify} />
      <CreateObligationDialog
        open={editOpen}
        editing
        initial={editInitial}
        onClose={() => setEditOpen(false)}
        onSaved={onSaved('Obligation updated')}
        onSnackbar={(m) => notify('error', m)}
      />
      <LinkControlsModal open={activeModal === 'controls'} onClose={() => setActiveModal(null)}
        obligationId={obligationId} initialIds={controls.map((c) => c.controlId) || []}
        onSaved={onSaved('Controls linked')} onError={notify} />
      <LinkSanctionsModal open={activeModal === 'sanctions'} onClose={() => setActiveModal(null)}
        obligationId={obligationId} initialIds={sanctions.map((s) => s.sanctionId) || []}
        onSaved={onSaved('Sanctions linked')} onError={notify} />
      <MapReturnModal open={activeModal === 'returns'} onClose={() => setActiveModal(null)}
        obligationId={obligationId} initialIds={returns.map((r) => r.returnId) || []}
        onSaved={onSaved('Return mapped')} onError={notify} />
      <EvidenceUploadModal open={activeModal === 'evidence'} onClose={() => setActiveModal(null)}
        obligationId={obligationId} evidence={evidence}
        onSaved={onSaved('Evidence uploaded')} onError={notify} />

      <ActivateControlsDialog
        open={activatePrompt}
        obligationIds={selected?.obligationId ? [selected.obligationId] : []}
        confirmLabel="Activate obligation"
        busy={toggleActive.isPending}
        onClose={() => setActivatePrompt(false)}
        onConfirm={(controlIds) => {
          setActivatePrompt(false);
          toggleActive.mutate(controlIds);
        }}
      />

      <Snackbar open={!!snack} autoHideDuration={4000} onClose={() => setSnack(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}>
        {snack ? <Alert severity={snack.severity} onClose={() => setSnack(null)}>{snack.message}</Alert> : undefined}
      </Snackbar>
    </Box>
  );
}
