import { useSearchParams } from 'react-router-dom';
import { Box, Typography, CircularProgress } from '@mui/material';
import {
  PageHeader, SectionTabs, DataCard, KpiCards,
  PencilSquareIcon, DocumentTextIcon,
  Squares2x2Icon, InboxArrowDownIcon, ClipboardDocumentListIcon, ShieldCheckIcon,
} from 'shared';
import { useQuery } from '@tanstack/react-query';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { canWrite } from '../utils/rbac';
import QuestionBankTab from '../components/assessments/QuestionBankTab';
import TemplatesTab from '../components/assessments/TemplatesTab';
import ApprovalsTab from '../components/assessments/ApprovalsTab';
import CampaignsTab from '../components/assessments/CampaignsTab';
import AssessmentInstancesTab from '../components/assessments/AssessmentInstancesTab';

const TAB_KEYS = ['dashboard', 'questions', 'templates', 'approvals', 'campaigns', 'assessments', 'reviews', 'reports'];

export default function AssessmentsPage() {
  const [params, setParams] = useSearchParams();
  const tab = TAB_KEYS.includes(params.get('tab')) ? params.get('tab') : 'dashboard';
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
    { key: 'dashboard', label: 'Dashboard' },
    { key: 'questions', label: 'Question Bank', count: stats.questionCount },
    { key: 'templates', label: 'Templates', count: stats.templateCount },
    { key: 'approvals', label: 'Approvals', count: stats.pendingApproval },
    { key: 'campaigns', label: 'Campaigns' },
    { key: 'assessments', label: 'Assessments' },
    { key: 'reviews', label: 'Reviews' },
    { key: 'reports', label: 'Reports' },
  ];

  return (
    <Box>
      <PageHeader
        title="Assessments"
        subtitle="Question bank, assessment templates, campaigns and attestation"
      />
      <SectionTabs tabs={tabs} value={tab} onChange={setTab} sx={{ mb: 3 }} />
      {tab === 'dashboard' && <DashboardTab stats={stats} loading={statsQuery.isPending} />}
      {tab === 'questions' && <QuestionBankTab writable={writable} />}
      {tab === 'templates' && <TemplatesTab writable={writable} />}
      {tab === 'approvals' && <ApprovalsTab />}
      {tab === 'campaigns' && <CampaignsTab />}
      {tab === 'assessments' && <AssessmentInstancesTab />}
      {!['dashboard', 'questions', 'templates', 'approvals', 'campaigns', 'assessments'].includes(tab) && (
        <ComingSoon label={tabs.find((t) => t.key === tab)?.label} />
      )}
    </Box>
  );
}

function DashboardTab({ stats, loading }) {
  if (loading) return <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}><CircularProgress /></Box>;
  const items = [
    { key: 'questions', label: 'Questions', value: stats.questionCount ?? 0, tone: 'blue', icon: <DocumentTextIcon size={16} /> },
    { key: 'themes', label: 'Themes', value: stats.themeCount ?? 0, tone: 'teal', icon: <Squares2x2Icon size={16} /> },
    { key: 'templates', label: 'Templates', value: stats.templateCount ?? 0, tone: 'purple', icon: <ClipboardDocumentListIcon size={16} /> },
    { key: 'draft', label: 'Draft templates', value: stats.draftTemplates ?? 0, tone: 'amber', icon: <PencilSquareIcon size={16} /> },
    { key: 'approved', label: 'Approved templates', value: stats.approvedTemplates ?? 0, tone: 'green', icon: <ShieldCheckIcon size={16} /> },
    { key: 'pending', label: 'Pending approval', value: stats.pendingApproval ?? 0, tone: 'orange', icon: <InboxArrowDownIcon size={16} /> },
  ];
  return <KpiCards items={items} columns={3} />;
}

function ComingSoon({ label }) {
  return (
    <DataCard title={`${label} — coming soon`}>
      <Typography variant="body2" color="text.secondary">
        This section is being delivered in a later phase.
      </Typography>
    </DataCard>
  );
}
