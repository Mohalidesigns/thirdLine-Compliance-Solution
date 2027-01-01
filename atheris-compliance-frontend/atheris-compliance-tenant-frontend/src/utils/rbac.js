export const SCREEN_META = [
  { key: 'DASHBOARD', label: 'Dashboard', group: 'Overview', route: '/dashboard' },
  { key: 'REPORTS', label: 'Reports', group: 'Overview', route: '/reports' },
  { key: 'TASKS', label: 'Tasks', group: 'Actionables', route: '/tasks' },
  { key: 'REVIEW_INBOX', label: 'Compliance Intelligence', group: 'Actionables', route: '/review' },
  { key: 'ASSESSMENTS', label: 'Assessments', group: 'Actionables', route: '/assessments' },
  { key: 'FINDINGS', label: 'Findings', group: 'Actionables', route: '/findings' },
  { key: 'OBLIGATIONS', label: 'Obligations', group: 'Compendium', route: '/obligations' },
  { key: 'CONTROLS', label: 'Controls', group: 'Compendium', route: '/controls' },
  { key: 'RETURNS', label: 'Returns', group: 'Compendium', route: '/returns' },
  { key: 'ACTS', label: 'Acts', group: 'Compendium', route: '/acts' },
  { key: 'SOURCES', label: 'Compliance Sources', group: 'Compendium', route: '/sources' },
  { key: 'INSTRUMENTS', label: 'Instruments', group: 'Compendium', route: '/instruments' },
  { key: 'REGULATORS', label: 'Regulators', group: 'Compendium', route: '/regulators' },
  { key: 'SANCTIONS', label: 'Regulatory Sanctions', group: 'Compendium', route: '/sanctions' },
  { key: 'SCREENING', label: 'Sanctions Screening', group: 'Compendium', route: '/screening' },
  { key: 'EVIDENCE', label: 'Evidence', group: 'Compendium', route: '/evidence' },
  { key: 'UNIVERSE', label: 'Compliance Universe', group: 'Compendium', route: '/universe' },
  { key: 'AUDIT_TRAIL', label: 'Audit Trail', group: 'Administration', route: '/audit' },
  { key: 'USERS', label: 'Users', group: 'Administration', route: '/settings' },
  { key: 'ORGANIZATION', label: 'Organization', group: 'Administration', route: '/settings' },
  { key: 'SETTINGS', label: 'Settings', group: 'Administration', route: '/settings' },
];

export const SCREEN_KEYS = SCREEN_META.map((s) => s.key);

export const HIDDEN_SCREENS = [];

export const ACCESS_LEVELS = ['NONE', 'READ', 'WRITE'];

const LANDING = ['DASHBOARD', 'TASKS', 'REVIEW_INBOX', 'OBLIGATIONS', 'CONTROLS', 'RETURNS', 'FINDINGS', 'ASSESSMENTS', 'EVIDENCE'];

export const isAdmin = (user) => user?.role === 'TENANT_ADMIN';

export const accessOf = (user, screen) => user?.screenAccess?.[screen] || 'NONE';

export const canView = (user, screen) => !HIDDEN_SCREENS.includes(screen) && (isAdmin(user) || ['READ', 'WRITE'].includes(accessOf(user, screen)));

export const canWrite = (user, screen) => isAdmin(user) || accessOf(user, screen) === 'WRITE';

export const readOnlyScreen = (user, screen) => !isAdmin(user) && accessOf(user, screen) === 'READ';

export function homeFor(user) {
  const key = LANDING.find((s) => canView(user, s));
  const meta = SCREEN_META.find((s) => s.key === key);
  return meta ? meta.route : '/dashboard';
}
