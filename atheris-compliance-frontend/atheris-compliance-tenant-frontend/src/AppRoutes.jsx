import { lazy, Suspense } from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { CircularProgress, Box } from '@mui/material';
import MainLayout from './components/layout/MainLayout';
import { useAuth } from './contexts/AuthContext';
import { canView, homeFor } from './utils/rbac';

const LoginPage = lazy(() => import('./pages/LoginPage'));
const OnboardingPage = lazy(() => import('./pages/OnboardingPage'));
const AcceptInvitePage = lazy(() => import('./pages/AcceptInvitePage'));
const DashboardPage = lazy(() => import('./pages/CcoDashboardPage'));
const ReviewInboxPage = lazy(() => import('./pages/ReviewInboxPage'));
const ReviewEditPage = lazy(() => import('./pages/ReviewEditPage'));
const InstrumentsPage = lazy(() => import('./pages/InstrumentsPage'));
const UniversePage = lazy(() => import('./pages/UniversePage'));
const RegulatorsPage = lazy(() => import('./pages/RegulatorsPage'));
const RegulatorDetailPage = lazy(() => import('./pages/RegulatorDetailPage'));
const UploadPage = lazy(() => import('./pages/UploadPage'));
const UploadStatusPage = lazy(() => import('./pages/UploadStatusPage'));
const SettingsPage = lazy(() => import('./pages/SettingsPage'));
const ControlsPage = lazy(() => import('./pages/ControlsPage'));
const FindingsPage = lazy(() => import('./pages/FindingsPage'));
const ReturnsPage = lazy(() => import('./pages/ReturnsPage'));
const ReturnsDetailPage = lazy(() => import('./pages/ReturnsDetailPage'));
const ReturnInstanceReviewPage = lazy(() => import('./pages/ReturnInstanceReviewPage'));
const SanctionsPage = lazy(() => import('./pages/SanctionsPage'));
const SanctionsScreeningPage = lazy(() => import('./pages/SanctionsScreeningPage'));
const SanctionEntryDetailPage = lazy(() => import('./pages/SanctionEntryDetailPage'));
const AuditTrailPage = lazy(() => import('./pages/AuditTrailPage'));
const EvidenceVaultPage = lazy(() => import('./pages/EvidenceVaultPage'));
const ObligationsRegisterPage = lazy(() => import('./pages/ObligationsRegisterPage'));
const ObligationDetailPage = lazy(() => import('./pages/ObligationDetailPage'));
const RequirementDetailPage = lazy(() => import('./pages/RequirementDetailPage'));
const ActsPage = lazy(() => import('./pages/ActsPage'));
const ActDetailPage = lazy(() => import('./pages/ActDetailPage'));
const ComplianceSourcesPage = lazy(() => import('./pages/ComplianceSourcesPage'));
const ComplianceSourceDetailPage = lazy(() => import('./pages/ComplianceSourceDetailPage'));
const ReportsPage = lazy(() => import('./pages/ReportsPage'));
const TasksPage = lazy(() => import('./pages/TasksPage'));
const AssessmentsPage = lazy(() => import('./pages/AssessmentsPage'));
const TemplateDetailPage = lazy(() => import('./pages/TemplateDetailPage'));
const TaskCockpitPage = lazy(() => import('./pages/TaskCockpitPage'));
const TaskReviewRedirect = lazy(() => import('./pages/TaskReviewRedirect'));
const ControlTestReviewPage = lazy(() => import('./pages/ControlTestReviewPage'));
const PublicRemediatePage = lazy(() => import('./pages/PublicRemediatePage'));
const PublicReturnUploadPage = lazy(() => import('./pages/PublicReturnUploadPage'));
const PublicControlTestPage = lazy(() => import('./pages/PublicControlTestPage'));
const PublicStakeholderPortalPage = lazy(() => import('./pages/PublicStakeholderPortalPage'));
const PublicDepartmentPortalPage = lazy(() => import('./pages/PublicDepartmentPortalPage'));

function Loading() {
  return (
    <Box sx={{ display: 'flex', justifyContent: 'center', alignItems: 'center', height: '60vh' }}>
      <CircularProgress />
    </Box>
  );
}

function ProtectedRoute({ children }) {
  const { isAuthenticated, loading } = useAuth();
  if (loading) return <Loading />;
  if (!isAuthenticated) return <Navigate to="/login" />;
  return children;
}

function RequireScreen({ screen, children }) {
  const { user } = useAuth();
  if (!canView(user, screen)) return <Navigate to={homeFor(user)} replace />;
  return children;
}

function HomeRedirect() {
  const { user } = useAuth();
  return <Navigate to={homeFor(user)} replace />;
}

export default function AppRoutes() {
  const { isAuthenticated } = useAuth();

  return (
    <Suspense fallback={<Loading />}>
      <Routes>
        <Route path="/login" element={isAuthenticated ? <HomeRedirect /> : <LoginPage />} />
        <Route path="/onboarding" element={<OnboardingPage />} />
        <Route path="/accept-invite/:token" element={<AcceptInvitePage />} />
        <Route path="/remediate/:token" element={<PublicRemediatePage />} />
        <Route path="/return-upload/:token" element={<PublicReturnUploadPage />} />
        <Route path="/control-test/:token" element={<PublicControlTestPage />} />
          <Route path="/stakeholder/:id/:token" element={<PublicStakeholderPortalPage />} />
          <Route path="/department/:id/:token" element={<PublicDepartmentPortalPage />} />
          <Route path="/unit/:id/:token" element={<PublicDepartmentPortalPage />} />
        <Route path="/" element={<ProtectedRoute><MainLayout /></ProtectedRoute>}>
          <Route index element={<HomeRedirect />} />
          <Route path="dashboard" element={<RequireScreen screen="DASHBOARD"><DashboardPage /></RequireScreen>} />
          <Route path="tasks" element={<RequireScreen screen="TASKS"><TasksPage /></RequireScreen>} />
          <Route path="tasks/view" element={<RequireScreen screen="TASKS"><TaskCockpitPage /></RequireScreen>} />
          <Route path="reports" element={<RequireScreen screen="REPORTS"><ReportsPage /></RequireScreen>} />
          <Route path="review" element={<RequireScreen screen="REVIEW_INBOX"><ReviewInboxPage /></RequireScreen>} />
          <Route path="review/:reviewId" element={<RequireScreen screen="REVIEW_INBOX"><ReviewEditPage /></RequireScreen>} />
          <Route path="assessments" element={<RequireScreen screen="ASSESSMENTS"><AssessmentsPage /></RequireScreen>} />
          <Route path="assessments/templates/:id" element={<RequireScreen screen="ASSESSMENTS"><TemplateDetailPage /></RequireScreen>} />
          <Route path="universe" element={<RequireScreen screen="UNIVERSE"><UniversePage /></RequireScreen>} />
          <Route path="instruments" element={<RequireScreen screen="INSTRUMENTS"><InstrumentsPage /></RequireScreen>} />
          <Route path="obligations" element={<RequireScreen screen="OBLIGATIONS"><ObligationsRegisterPage /></RequireScreen>} />
          <Route path="obligations/:id" element={<RequireScreen screen="OBLIGATIONS"><ObligationDetailPage /></RequireScreen>} />
          <Route path="requirements/:id" element={<RequireScreen screen="OBLIGATIONS"><RequirementDetailPage /></RequireScreen>} />
          <Route path="acts" element={<RequireScreen screen="ACTS"><ActsPage /></RequireScreen>} />
          <Route path="acts/:id" element={<RequireScreen screen="ACTS"><ActDetailPage /></RequireScreen>} />
          <Route path="sources" element={<RequireScreen screen="SOURCES"><ComplianceSourcesPage /></RequireScreen>} />
          <Route path="sources/:id" element={<RequireScreen screen="SOURCES"><ComplianceSourceDetailPage /></RequireScreen>} />
          <Route path="regulators" element={<RequireScreen screen="REGULATORS"><RegulatorsPage /></RequireScreen>} />
          <Route path="regulators/:id" element={<RequireScreen screen="REGULATORS"><RegulatorDetailPage /></RequireScreen>} />
          <Route path="uploads" element={<UploadPage />} />
          <Route path="upload-history" element={<UploadStatusPage />} />
          <Route path="controls" element={<RequireScreen screen="CONTROLS"><ControlsPage /></RequireScreen>} />
          <Route path="controls/tests/:testId/review" element={<RequireScreen screen="CONTROLS"><ControlTestReviewPage /></RequireScreen>} />
          <Route path="findings" element={<RequireScreen screen="FINDINGS"><FindingsPage /></RequireScreen>} />
          <Route path="findings/:id/review" element={<RequireScreen screen="FINDINGS"><TaskReviewRedirect kind="finding" /></RequireScreen>} />
          <Route path="returns" element={<RequireScreen screen="RETURNS"><ReturnsPage /></RequireScreen>} />
          <Route path="returns/:returnId" element={<RequireScreen screen="RETURNS"><ReturnsDetailPage /></RequireScreen>} />
          <Route path="returns/:returnId/instances/:instanceId/review" element={<RequireScreen screen="RETURNS"><ReturnInstanceReviewPage /></RequireScreen>} />
          <Route path="sanctions" element={<RequireScreen screen="SANCTIONS"><SanctionsPage /></RequireScreen>} />
          <Route path="screening" element={<RequireScreen screen="SCREENING"><SanctionsScreeningPage /></RequireScreen>} />
          <Route path="screening/:entryId" element={<RequireScreen screen="SCREENING"><SanctionEntryDetailPage /></RequireScreen>} />
          <Route path="audit" element={<RequireScreen screen="AUDIT_TRAIL"><AuditTrailPage /></RequireScreen>} />
          <Route path="evidence" element={<RequireScreen screen="EVIDENCE"><EvidenceVaultPage /></RequireScreen>} />
          <Route path="settings" element={<RequireScreen screen="SETTINGS"><SettingsPage /></RequireScreen>} />
          <Route path="overview" element={<Navigate to="/dashboard" />} />
          <Route path="upload" element={<Navigate to="/uploads" />} />
        </Route>
        <Route path="*" element={<HomeRedirect />} />
      </Routes>
    </Suspense>
  );
}
