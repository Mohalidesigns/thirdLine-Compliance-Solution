import { useMemo, useState } from 'react';
import { Box, Button, Snackbar, Stack, Typography } from '@mui/material';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { DataCard, FilterBar, FilterField, KpiCards, SectionTable, StateBadge, PlusIcon } from 'shared';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import { canWrite } from '../../utils/rbac';
import CampaignDialog from './CampaignDialog';
import AssessmentWorkspace from './AssessmentWorkspace';
import { useNavigate } from 'react-router-dom';
import { complianceTone, instanceStatusLabel } from './AssessmentInstancesTab';

export default function AssessmentsTab() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const { user } = useAuth();
  const writable = canWrite(user, 'ASSESSMENTS');
  const [history, setHistory] = useState(false);
  const [campaignDialog, setCampaignDialog] = useState(null);
  const [instanceId, setInstanceId] = useState(null);
  const [toast, setToast] = useState('');
  const campaignsQuery = useQuery({
    queryKey: ['assessments', 'campaigns', 'all'],
    queryFn: ({ signal }) => api.assessments.campaigns({ size: 200 }, { signal }),
  });
  const activeTemplatesQuery = useQuery({
    queryKey: ['assessments', 'templates', 'active'],
    queryFn: ({ signal }) => api.assessments.adoptedTemplates({ size: 200 }, { signal }),
    enabled: writable && !history,
  });
  const instancesQuery = useQuery({
    queryKey: ['assessments', 'instances', history ? 'history' : 'active'],
    queryFn: ({ signal }) => history ? api.assessments.instanceHistory({ size: 200 }, { signal })
      : api.assessments.instances({ size: 200 }, { signal }),
  });
  const launch = useMutation({
    mutationFn: (campaignId) => api.assessments.launchCampaign(campaignId),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Assessment launched. Respondents can now complete their self-assessments.'); },
    onError: (e) => {
      if (e.status === 409 || e.code === 'not_approved') {
        navigate('/assessments?tab=approvals');
        setToast('This assessment needs CCO approval before launch. It is now in the Approvals tab.');
      } else setToast(e.message || 'Could not launch the assessment.');
    },
  });
  const submitCampaign = useMutation({
    mutationFn: (campaignId) => api.assessments.submitCampaign(campaignId),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Assessment submitted for CCO approval.'); },
    onError: (e) => setToast(e.message || 'Could not submit the campaign for approval.'),
  });
  const allInstances = instancesQuery.data?.content || [];
  const campaigns = campaignsQuery.data?.content || [];
  const visibleCampaigns = history ? [] : campaigns.filter((campaign) => !['COMPLETED', 'CANCELLED', 'REJECTED'].includes(campaign.status));
  const historicalCampaigns = history ? [] : [];
  const historyRows = allInstances;
  const activeAssignments = allInstances.filter((instance) => !['FINALISED', 'CLOSED', 'REJECTED'].includes(instance.status));
  const stats = useMemo(() => [
    { key: 'campaigns', label: history ? 'Historical assessments' : 'Assessment campaigns', value: history ? historicalCampaigns.length : visibleCampaigns.length, tone: 'blue' },
    { key: 'selfAssessments', label: history ? 'Completed self-assessments' : 'Respondent self-assessments', value: history ? historyRows.length : activeAssignments.length, tone: 'purple' },
    { key: 'inProgress', label: 'In progress', value: activeAssignments.filter((r) => ['PENDING', 'IN_PROGRESS', 'NEEDS_ATTESTATION'].includes(r.status)).length, tone: 'amber' },
    { key: 'review', label: 'Under review', value: activeAssignments.filter((r) => ['SUBMITTED', 'RESUBMITTED', 'UNDER_REVIEW'].includes(r.status)).length, tone: 'orange' },
  ], [visibleCampaigns.length, history, historyRows, activeAssignments]);
  const campaignColumns = [
    { id: 'name', label: 'Assessment', minWidth: 240, render: (r) => <Box>{r.name}{r.reference && <Typography component="span" variant="caption" color="text.secondary"> · {r.reference}</Typography>}</Box> },
    { id: 'templateName', label: 'Template', render: (r) => r.templateName || '—' },
    { id: 'assessmentPeriod', label: 'Period', render: (r) => r.assessmentPeriod || '—' },
    { id: 'instanceCount', label: 'Self-assessments', render: (r) => r.instanceCount || 0 },
    { id: 'status', label: 'Status', render: (r) => <StateBadge value={r.status} label={r.status === 'LAUNCHED' ? 'Active' : r.status} /> },
  ];
  const instanceColumns = [
    { id: 'reference', label: 'Self-assessment', minWidth: 200, render: (r) => <Box>{r.reference || `Self-assessment ${r.instanceId}`}{r.campaignName && <Typography component="span" variant="caption" color="text.secondary"> · {r.campaignName}</Typography>}</Box> },
    { id: 'respondentName', label: 'Respondent', render: (r) => r.respondentName || 'Unassigned' },
    { id: 'completionPct', label: 'Progress', render: (r) => `${Math.round(r.completionPct || 0)}%` },
    { id: 'complianceStatus', label: 'Result', render: (r) => r.complianceStatus ? <StateBadge value={r.complianceStatus} tone={complianceTone(r.complianceStatus)} label={r.complianceStatus.replaceAll('_', ' ')} /> : 'Not submitted' },
    { id: 'status', label: 'Stage', render: (r) => <StateBadge value={r.status} label={instanceStatusLabel(r.status)} /> },
  ];
  return (
    <Box>
      <KpiCards items={stats} columns={4} />
      <FilterBar showClear={history} onClear={() => setHistory(false)}>
        <Stack direction="row" spacing={1} alignItems="center">
          <Button variant={history ? 'outlined' : 'contained'} onClick={() => setHistory(false)}>Active</Button>
          <Button variant={history ? 'contained' : 'outlined'} onClick={() => setHistory(true)}>History</Button>
          {writable && !history && <FilterField label=" "><Button variant="contained" startIcon={<PlusIcon size={16} />} onClick={() => setCampaignDialog({})}>Start assessment</Button></FilterField>}
        </Stack>
      </FilterBar>
      {!history && <DataCard title="Assessment campaigns" subtitle="Prepare and launch assessment campaigns; each launched campaign contains respondent self-assessments.">
        <SectionTable columns={campaignColumns} rows={visibleCampaigns} total={visibleCampaigns.length} page={0} size={200}
          loading={campaignsQuery.isPending} error={campaignsQuery.error} rowKey={(r) => r.campaignId}
          emptyMessage="No assessment campaigns yet. Use Start assessment to begin."
          actions={!history && writable ? (r) => <Stack direction="row" spacing={0.5}>
            {['DRAFT', 'CHANGES_REQUESTED'].includes(r.status) && <Button size="small" onClick={() => submitCampaign.mutate(r.campaignId)}>Request approval</Button>}
            {r.status === 'APPROVED' && <Button size="small" variant="contained" disabled={launch.isPending} onClick={() => launch.mutate(r.campaignId)}>Launch</Button>}
          </Stack> : undefined}
          onRowClick={undefined} />
      </DataCard>}
      {!history && <DataCard title="Respondent self-assessments" subtitle="Each active row is one respondent's self-assessment within a launched campaign.">
        <SectionTable columns={instanceColumns} rows={activeAssignments} total={activeAssignments.length} page={0} size={200}
          loading={instancesQuery.isPending} error={instancesQuery.error} rowKey={(r) => r.instanceId}
          onRowClick={(r) => setInstanceId(r.instanceId)} emptyMessage="Launched campaigns generate respondent self-assessments here." />
      </DataCard>}
      {history && <DataCard title="Completed self-assessments" subtitle="Finalised respondent assessment instances.">
        <SectionTable columns={instanceColumns} rows={historyRows} total={historyRows.length} page={0} size={200}
          loading={instancesQuery.isPending} error={instancesQuery.error} rowKey={(r) => r.instanceId}
          onRowClick={(r) => setInstanceId(r.instanceId)} emptyMessage="No completed respondent assessments yet." />
      </DataCard>}
      {campaignDialog && <CampaignDialog key={campaignDialog.campaignId || 'new'} campaign={campaignDialog}
        activeTemplates={activeTemplatesQuery.data?.content || []} onClose={() => setCampaignDialog(null)}
        onSaved={() => { setCampaignDialog(null); qc.invalidateQueries({ queryKey: ['assessments'] }); setToast('Assessment created. Submit it for CCO approval from the Assessments list.'); }} />}
      {instanceId && <AssessmentWorkspace instanceId={instanceId} writable={writable} onClose={() => setInstanceId(null)}
        onDone={() => { setInstanceId(null); qc.invalidateQueries({ queryKey: ['assessments'] }); }} />}
      <Snackbar open={!!toast} autoHideDuration={3500} onClose={() => setToast('')} message={toast} />
    </Box>
  );
}
