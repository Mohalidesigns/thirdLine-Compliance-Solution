import { useSearchParams } from 'react-router-dom';
import { Box, CircularProgress, Typography } from '@mui/material';
import {
  PageHeader, SectionTabs, KpiCards, DataCard,
  PencilSquareIcon, DocumentTextIcon,
  Squares2x2Icon, InboxArrowDownIcon, ClipboardDocumentListIcon, ShieldCheckIcon,
} from 'shared';
import { useQuery } from '@tanstack/react-query';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { canWrite } from '../utils/rbac';
import { useNavigate } from 'react-router-dom';
import QuestionBankTab from '../components/assessments/QuestionBankTab';
import TemplatesTab from '../components/assessments/TemplatesTab';
import ApprovalsTab from '../components/assessments/ApprovalsTab';
import AssessmentsTab from '../components/assessments/AssessmentsTab';
import ReviewsTab from '../components/assessments/ReviewsTab';
import ReportsTab from '../components/assessments/ReportsTab';
import FinalApprovalsTab from '../components/assessments/FinalApprovalsTab';

const TAB_KEYS = ['questions', 'templates', 'assessments', 'approvals', 'reviews', 'final-approvals', 'reports', 'dashboard'];

export default function AssessmentsPage() {
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const tab = TAB_KEYS.includes(params.get('tab')) ? params.get('tab') : 'questions';
  const { user } = useAuth();
  const writable = canWrite(user, 'ASSESSMENTS');

  const statsQuery = useQuery({
    queryKey: ['assessments', 'stats'],
    queryFn: ({ signal }) => api.assessments.stats({ signal }),
  });
  const stats = statsQuery.data || {};

  const setTab = (key) => {
    const next = new URLSearchParams(params);
    next.set('tab', key);
    setParams(next, { replace: true });
  };

  const tabs = [
    { key: 'questions', label: 'Questionnaire', count: stats.questionCount },
    { key: 'templates', label: 'Templates', count: stats.templateCount },
    { key: 'assessments', label: 'Assessments', count: stats.instanceCount },
    { key: 'approvals', label: 'Approvals', count: stats.pendingApproval },
    { key: 'reviews', label: 'Reviews', count: stats.reviewQueue },
    { key: 'final-approvals', label: 'Final approvals', count: stats.awaitingFinalApproval },
    { key: 'reports', label: 'Reports', count: stats.complianceGaps },
    { key: 'dashboard', label: 'Dashboard' },
  ];

  return (
    <Box>
      <PageHeader
        title="Assessments"
        subtitle="Question bank, assessment templates, campaigns and attestation"
      />
      <SectionTabs tabs={tabs} value={tab} onChange={setTab} sx={{ mb: 3 }} />
      {tab === 'questions' && <QuestionBankTab writable={writable} />}
      {tab === 'templates' && <TemplatesTab writable={writable} />}
      {tab === 'dashboard' && <DashboardTab stats={stats} loading={statsQuery.isPending} />}
      {tab === 'approvals' && <ApprovalsTab />}
      {tab === 'assessments' && <AssessmentsTab />}
      {tab === 'reviews' && <ReviewsTab />}
      {tab === 'final-approvals' && <FinalApprovalsTab />}
      {tab === 'reports' && <ReportsTab />}
    </Box>
  );
}

function DashboardTab({ stats, loading }) {
  if (loading) return <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}><CircularProgress /></Box>;
  const items = [
    { key: 'questions', label: 'Questions', value: stats.questionCount ?? 0, tone: 'blue', icon: <DocumentTextIcon size={16} /> },
    { key: 'themes', label: 'Themes', value: stats.themeCount ?? 0, tone: 'teal', icon: <Squares2x2Icon size={16} /> },
    { key: 'templates', label: 'Templates', value: stats.templateCount ?? 0, tone: 'purple', icon: <ClipboardDocumentListIcon size={16} /> },
    { key: 'availableTemplates', label: 'Available templates', value: stats.availableTemplates ?? 0, tone: 'blue', icon: <PencilSquareIcon size={16} /> },
    { key: 'adoptedTemplates', label: 'Adopted templates', value: stats.adoptedTemplates ?? 0, tone: 'green', icon: <ShieldCheckIcon size={16} /> },
    { key: 'pending', label: 'Pending CCO approvals', value: stats.pendingApproval ?? 0, tone: 'orange', icon: <InboxArrowDownIcon size={16} /> },
    { key: 'activeCampaigns', label: 'Active campaigns', value: stats.activeCampaigns ?? 0, tone: 'blue' },
    { key: 'inProgress', label: 'In progress', value: stats.pendingInstances ?? 0, tone: 'amber' },
    { key: 'reviews', label: 'Awaiting review', value: stats.reviewQueue ?? 0, tone: 'orange', onSelect: () => navigate('/assessments?tab=reviews') },
    { key: 'attestation', label: 'Awaiting attestation', value: stats.awaitingAttestationReview ?? 0, tone: 'purple', onSelect: () => navigate('/assessments?tab=reviews') },
    { key: 'overdue', label: 'Overdue', value: stats.overdueInstances ?? 0, tone: 'red' },
    { key: 'completed', label: 'Finalised', value: stats.completedInstances ?? 0, tone: 'green' },
    { key: 'gaps', label: 'Compliance gaps', value: stats.complianceGaps ?? 0, tone: 'red', onSelect: () => navigate('/assessments?tab=reports') },
    { key: 'remediation', label: 'Outstanding remediation', value: stats.outstandingRemediation ?? 0, tone: 'amber', onSelect: () => navigate('/findings') },
  ];
  return (
    <Box>
      <KpiCards items={items} columns={4} />
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', lg: '1fr 1fr' }, gap: 2, mt: 2 }}>
        <DataCard title="Compliance status distribution">
          <Box sx={{ p: 2 }}>
            {Object.entries(stats.byComplianceStatus || {}).map(([label, value]) => <Typography key={label} variant="body2" sx={{ mb: 0.75 }}>{label.replaceAll('_', ' ')} <strong>{value}</strong></Typography>)}
            {!Object.keys(stats.byComplianceStatus || {}).length && <Typography color="text.secondary">Finalised assessments will appear here.</Typography>}
          </Box>
        </DataCard>
        <DataCard title="Assessment completion by department">
          <Box sx={{ p: 2 }}>
            {Object.entries(stats.byDepartment || {}).map(([label, value]) => <Typography key={label} variant="body2" sx={{ mb: 0.75 }}>{label} <strong>{value}</strong></Typography>)}
            {!Object.keys(stats.byDepartment || {}).length && <Typography color="text.secondary">No assessments have been assigned yet.</Typography>}
          </Box>
        </DataCard>
        <DataCard title="Recent assessment activity">
          <Box sx={{ p: 2 }}>
            {(stats.recentActivity || []).map((row) => <Typography key={row.instanceId} variant="body2" sx={{ mb: 0.75 }}>
              {row.reference || `Assessment ${row.instanceId}`} · {row.status?.replaceAll('_', ' ')} · {row.updatedAt ? new Date(row.updatedAt).toLocaleDateString() : '—'}
            </Typography>)}
            {!stats.recentActivity?.length && <Typography color="text.secondary">No assessment activity yet.</Typography>}
          </Box>
        </DataCard>
      </Box>
    </Box>
  );
}
