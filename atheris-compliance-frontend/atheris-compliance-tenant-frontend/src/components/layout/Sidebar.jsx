import { useState, useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  AppSidebar, Squares2x2Icon, InboxArrowDownIcon, DocumentTextIcon,
  ScaleIcon, BuildingLibraryIcon, ShieldCheckIcon, ExclamationTriangleIcon, CalendarIcon,
  BanknotesIcon, FolderOpenIcon, Cog6ToothIcon, BookOpenIcon, ChartBarIcon,
  FingerPrintIcon,
  QueueListIcon,
  ClipboardDocumentCheckIcon,
  ClipboardDocumentListIcon,
} from 'shared';
import verityLogoDark from '../../Verity/Verity-white.svg';
import verityMark from '../../Verity/Verity-app-icon.svg';
import { api } from '../../services/api';
import { useAuth } from '../../contexts/AuthContext';
import { canView } from '../../utils/rbac';

const BRAND = { name: 'Verity Compliance', tagline: 'Compliance Portal', logo: verityLogoDark, mark: verityMark };

export default function Sidebar(props) {
  const navigate = useNavigate();
  const location = useLocation();
  const [pendingCount, setPendingCount] = useState(0);
  const { user } = useAuth();
  const canTasks = canView(user, 'TASKS');
  const canReview = canView(user, 'REVIEW_INBOX');

  const { data: taskStats } = useQuery({
    queryKey: ['tasks', 'centerStats'],
    queryFn: ({ signal }) => api.tasks.centerStats({}, { signal }),
    refetchInterval: 60000,
    enabled: canTasks,
  });
  const openTasks = taskStats?.backlog ?? taskStats?.total ?? 0;

  useEffect(() => {
    if (!canReview) return undefined;
    let cancelled = false;
    const load = () => api.review.stats()
      .then(s => { if (!cancelled) setPendingCount(s?.total || 0); })
      .catch(() => {});
    load();
    const t = setInterval(load, 60000);
    return () => { cancelled = true; clearInterval(t); };
  }, [canReview]);

  const sections = [
    { key: 'overview', items: [
      { text: 'Dashboard', path: '/dashboard', icon: <Squares2x2Icon />, exact: true, screen: 'DASHBOARD' },
      { text: 'Reports', path: '/reports', icon: <ChartBarIcon />, screen: 'REPORTS' },
      { text: 'Settings', path: '/settings', icon: <Cog6ToothIcon />, screen: 'SETTINGS' },
    ] },
    { key: 'actionables', items: [
      { text: 'Compliance Intelligence', path: '/review', icon: <InboxArrowDownIcon />, badge: pendingCount, screen: 'REVIEW_INBOX' },
      { text: 'Assessments', path: '/assessments', icon: <ClipboardDocumentCheckIcon />, screen: 'ASSESSMENTS' },
      { text: 'Tasks', path: '/tasks', icon: <QueueListIcon />, badge: openTasks, screen: 'TASKS' },
      { text: 'Findings', path: '/findings', icon: <ExclamationTriangleIcon />, screen: 'FINDINGS' },
    ] },
    { key: 'compendium', items: [
      { text: 'Acts', path: '/acts', icon: <BookOpenIcon />, screen: 'ACTS' },
      { text: 'Compliance Sources', path: '/sources', icon: <ClipboardDocumentListIcon />, screen: 'SOURCES' },
      { text: 'Obligations', path: '/obligations', icon: <ScaleIcon />, screen: 'OBLIGATIONS' },
      { text: 'Instruments', path: '/instruments', icon: <DocumentTextIcon />, screen: 'INSTRUMENTS' },
      { text: 'Regulators', path: '/regulators', icon: <BuildingLibraryIcon />, screen: 'REGULATORS' },
      { text: 'Returns', path: '/returns', icon: <CalendarIcon />, screen: 'RETURNS' },
      { text: 'Controls', path: '/controls', icon: <ShieldCheckIcon />, screen: 'CONTROLS' },
      { text: 'Regulatory Sanctions', path: '/sanctions', icon: <BanknotesIcon />, screen: 'SANCTIONS' },
      { text: 'Sanctions Screening', path: '/screening', icon: <FingerPrintIcon />, screen: 'SCREENING' },
      { text: 'Evidence', path: '/evidence', icon: <FolderOpenIcon />, screen: 'EVIDENCE' },
    ] },
  ];

  const visibleSections = sections
    .map((s) => ({
      ...s,
      items: s.items
        .filter((i) => canView(user, i.screen))
        .map(({ screen, ...rest }) => rest),
    }))
    .filter((s) => s.items.length > 0);

  return (
    <AppSidebar
      brand={BRAND}
      sections={visibleSections}
      footerItems={[]}
      activePath={location.pathname}
      onNavigate={(path) => { navigate(path); props.onClose?.(); }}
      {...props}
    />
  );
}
