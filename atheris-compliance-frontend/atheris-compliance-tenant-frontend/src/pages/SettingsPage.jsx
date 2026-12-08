import { useState, useEffect, useCallback } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Box, Typography, Card, CardContent, TextField, Button, Alert,
  CircularProgress, Table, TableHead, TableBody, TableRow,
  TableCell, TableContainer, Chip, MenuItem, IconButton, Dialog,
  DialogTitle, DialogContent, DialogActions, Grid, Tooltip,
} from '@mui/material';
import {
  PageHeader, SectionTabs, DataCard, StateBadge, TL,
  PlusIcon, PencilSquareIcon, TrashIcon,
} from 'shared';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import OrganizationTab from '../components/org/OrganizationTab';
import StakeholdersPanel from '../components/org/StakeholdersPanel';
import PersonPicker from '../components/common/PersonPicker';
import SmtpSettingsForm from '../components/settings/SmtpSettingsForm';
import NotificationsTab from '../components/settings/NotificationsTab';
import TemplatesTab from '../components/settings/TemplatesTab';
import ThemesTab from '../components/settings/ThemesTab';
import ComplianceSettingsTab from '../components/settings/ComplianceSettingsTab';

const ROLE_OPTIONS = ['TENANT_ADMIN', 'CCO', 'ANALYST', 'AUDITOR', 'IT_OPS', 'USER_ADMIN', 'CONTRIBUTOR',
  'CONTROL_TEST_REVIEWER', 'FINDINGS_REVIEW', 'RETURNS_REVIEWER', 'RUNBOOK_APPROVER'];

export default function SettingsPage() {
  const [tab, setTab] = useState(0);
  const { user } = useAuth();
  const isAdmin = user?.role === 'TENANT_ADMIN';
  const canManageUsers = isAdmin || user?.role === 'CCO' || user?.role === 'USER_ADMIN' || user?.role === 'ANALYST';

  return (
    <Box>
      <PageHeader title="Settings" subtitle="Configure your compliance workspace" />

      <SectionTabs
        value={tab}
        onChange={setTab}
        sx={{ mb: 3 }}
        tabs={[
          { key: 0, label: 'General' },
          { key: 1, label: 'System Users' },
          { key: 2, label: 'Stakeholders' },
          { key: 3, label: 'Email & LDAP' },
          { key: 4, label: 'Polling' },
        ]}
      />

      {tab === 0 && <ComplianceSettingsTab />}
      {tab === 1 && <SystemUsersTab isAdmin={isAdmin} canManage={canManageUsers} />}
      {tab === 2 && <StakeholdersPanel />}
      {tab === 3 && <EmailLdapTab />}
      {tab === 4 && <PollingTab canEdit={isAdmin || user?.role === 'CCO'} />}
    </Box>
  );
}

/* ------------------------------------------------------------------ Email & LDAP */

function EmailLdapTab() {
  const query = useQuery({
    queryKey: ['settings', 'smtp'],
    queryFn: ({ signal }) => api.settings.smtp({ signal }),
    staleTime: 5 * 60 * 1000,
  });
  const ldapQuery = useQuery({
    queryKey: ['settings', 'ldap'],
    queryFn: ({ signal }) => api.settings.ldap({ signal }),
    staleTime: 5 * 60 * 1000,
  });

  const saveMutation = useMutation({
    mutationFn: (data) => api.settings.saveSmtp(data),
  });

  const ldap = ldapQuery.data;

  return (
    <Box>
      <Card sx={{ maxWidth: 720, mb: 3 }}>
        <CardContent sx={{ p: 3 }}>
          <Typography variant="h6" sx={{ mb: 0.5 }}>Email / SMTP</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            Outbound email for notifications and remediation links, sent from your own domain.
          </Typography>
          {query.isPending ? <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}><CircularProgress /></Box>
            : query.isError ? <Alert severity="error">{query.error.message}</Alert>
            : (
              <SmtpSettingsForm
                load={() => query.data}
                passwordSet={!!query.data?.passwordSet}
                onSave={saveMutation.mutateAsync}
                onTest={api.settings.testSmtp}
              />
            )}
        </CardContent>
      </Card>

      <Card sx={{ maxWidth: 720 }}>
        <CardContent sx={{ p: 3 }}>
          <Typography variant="h6" sx={{ mb: 0.5 }}>LDAP directory</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            How users sign in and how the directory is searched. Set during onboarding.
          </Typography>
          {ldapQuery.isPending ? <CircularProgress size={22} />
            : ldapQuery.isError ? <Alert severity="error">{ldapQuery.error.message}</Alert>
            : !ldap?.enabled ? (
              <Alert severity="info">This workspace authenticates with local accounts (no LDAP configured).</Alert>
            ) : (
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField fullWidth size="small" label="Server URL" value={ldap.url || ''} InputProps={{ readOnly: true }} />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField fullWidth size="small" label="Search base" value={ldap.userSearchBase || ''} InputProps={{ readOnly: true }} />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField fullWidth size="small" label="Bind DN" value={ldap.bindDn || ''} InputProps={{ readOnly: true }} />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField fullWidth size="small" label="Login attribute" value={ldap.userSearchFilterAttribute || ''} InputProps={{ readOnly: true }} />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField fullWidth size="small" label="Name attribute" value={ldap.fullNameAttribute || ''} InputProps={{ readOnly: true }} />
                </Grid>
              </Grid>
            )}
        </CardContent>
      </Card>
    </Box>
  );
}

/* ------------------------------------------------------------------ Polling */

function PollingTab({ canEdit }) {
  const [interval, setInterval] = useState(5);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    api.settings.polling()
      .then(data => setInterval(data.pollingIntervalMinutes || 5))
      .catch(err => setError(err.message))
      .finally(() => setLoading(false));
  }, []);

  async function handleSave() {
    if (interval < 1) { setError('Interval must be at least 1 minute'); return; }
    setSaving(true);
    setError('');
    setSuccess('');
    try {
      await api.settings.updatePolling({ pollingIntervalMinutes: Number(interval) });
      setSuccess('Polling interval updated');
    } catch (err) { setError(err.message); }
    finally { setSaving(false); }
  }

  if (loading) return <Box sx={{ display: 'flex', justifyContent: 'center', mt: 8 }}><CircularProgress /></Box>;

  return (
    <Box>
      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess('')}>{success}</Alert>}

      <DataCard
        title="Polling Configuration"
        subtitle="How often to check the central platform for newly classified instruments"
        sx={{ maxWidth: 600 }}
      >
        <TextField
          fullWidth size="small" type="number"
          label="Polling Interval (minutes)"
          value={interval}
          onChange={e => setInterval(e.target.value)}
          inputProps={{ min: 1, max: 1440 }}
          sx={{ mb: 2 }}
          helperText="Minimum: 1 minute, Maximum: 1440 minutes (24 hours)"
        />
        {canEdit && (
          <Button variant="contained" onClick={handleSave} disabled={saving}>
            {saving ? <CircularProgress size={18} sx={{ color: '#fff' }} /> : 'Save Interval'}
          </Button>
        )}
      </DataCard>
    </Box>
  );
}

function FederalHolidaysTab() {
  const queryClient = useQueryClient();
  const currentYear = new Date().getFullYear();
  const [year, setYear] = useState('All');
  const [dialog, setDialog] = useState(null);
  const [form, setForm] = useState({ holidayDate: '', observedDate: '', name: '' });
  const [error, setError] = useState('');
  const query = useQuery({
    queryKey: ['federal-public-holidays', year],
    queryFn: ({ signal }) => api.federalPublicHolidays.list(year, { signal }),
  });
  const saveMutation = useMutation({
    mutationFn: () => dialog?.holidayId
      ? api.federalPublicHolidays.update(dialog.holidayId, form)
      : api.federalPublicHolidays.create(form),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['federal-public-holidays'] });
      setDialog(null);
    },
    onError: (e) => setError(e.message),
  });
  const deleteMutation = useMutation({
    mutationFn: (id) => api.federalPublicHolidays.remove(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['federal-public-holidays'] }),
    onError: (e) => setError(e.message),
  });

  function openHoliday(holiday = null) {
    setError('');
    setForm({
      holidayDate: holiday?.holidayDate || '',
      observedDate: holiday?.observedDate || '',
      name: holiday?.name || '',
    });
    setDialog(holiday || {});
  }

  function save() {
    setError('');
    if (!form.holidayDate || !form.name.trim()) {
      setError('Holiday date and name are required.');
      return;
    }
    if (form.observedDate && form.observedDate < form.holidayDate) {
      setError('Observed date must be on or after the official holiday date.');
      return;
    }
    if (form.observedDate && form.observedDate === form.holidayDate) {
      setError('Leave the observed date blank when the holiday is observed on its official date.');
      return;
    }
    saveMutation.mutate();
  }

  const holidays = query.data || [];
  return (
    <Box>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 2, mb: 2, flexWrap: 'wrap' }}>
        <Box>
          <Typography sx={{ fontSize: '1rem', fontWeight: 600, color: TL.gray800 }}>Federal Public Holidays</Typography>
          <Typography sx={{ fontSize: '0.875rem', color: TL.gray500 }}>
            Maintain officially announced Nigerian federal holidays. Dates are used for working-day deadline calculations.
          </Typography>
        </Box>
        <Box sx={{ display: 'flex', gap: 1, alignItems: 'center' }}>
          <TextField select size="small" label="Year" value={year} onChange={e => setYear(e.target.value)} sx={{ width: 130 }}>
          <MenuItem value="All">All years</MenuItem>
          {Array.from({ length: 9 }, (_, i) => currentYear - 2 + i).map(y => <MenuItem key={y} value={String(y)}>{y}</MenuItem>)}
          </TextField>
          <Button variant="contained" startIcon={<PlusIcon size={16} />} onClick={() => openHoliday()}>Add Holiday</Button>
        </Box>
      </Box>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
      {query.isError && <Alert severity="error" sx={{ mb: 2 }}>{query.error.message || 'Failed to load holidays.'}</Alert>}
      <Card>
        <TableContainer>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Holiday</TableCell>
                <TableCell>Official date</TableCell>
                <TableCell>Observed date</TableCell>
                <TableCell>Jurisdiction</TableCell>
                <TableCell align="right">Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {query.isPending ? (
                <TableRow><TableCell colSpan={5} align="center"><CircularProgress size={24} sx={{ my: 2 }} /></TableCell></TableRow>
              ) : holidays.length === 0 ? (
              <TableRow><TableCell colSpan={5} align="center">No holidays recorded {year === 'All' ? '' : `for ${year}`}.</TableCell></TableRow>
              ) : holidays.map(h => (
                <TableRow key={h.holidayId} hover>
                  <TableCell>
                    <Typography sx={{ fontSize: '0.875rem', fontWeight: 500, color: 'primary.main' }}>{h.name}</Typography>
                  </TableCell>
                  <TableCell>{h.holidayDate}</TableCell>
                  <TableCell>{h.observedDate || '—'}</TableCell>
                  <TableCell><StateBadge value="Federal" label="Federal" /></TableCell>
                  <TableCell align="right">
                    <IconButton aria-label={`Edit ${h.name}`} size="small" onClick={() => openHoliday(h)}><PencilSquareIcon size={16} /></IconButton>
                    <IconButton aria-label={`Delete ${h.name}`} size="small" color="error"
                      onClick={() => { if (window.confirm(`Delete ${h.name} (${h.holidayDate})?`)) deleteMutation.mutate(h.holidayId); }}>
                      <TrashIcon size={16} />
                    </IconButton>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </Card>

      <Dialog open={dialog != null} onClose={() => !saveMutation.isPending && setDialog(null)} maxWidth="sm" fullWidth>
        <DialogTitle>{dialog?.holidayId ? 'Edit Federal Public Holiday' : 'Add Federal Public Holiday'}</DialogTitle>
        <DialogContent dividers>
          <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: 1 }}>
            {error && <Alert severity="error">{error}</Alert>}
            <TextField label="Holiday name" required size="small" fullWidth value={form.name}
              onChange={e => setForm(f => ({ ...f, name: e.target.value }))} inputProps={{ maxLength: 200 }} />
            <TextField label="Official holiday date" required type="date" size="small" fullWidth
              value={form.holidayDate} onChange={e => setForm(f => ({ ...f, holidayDate: e.target.value }))}
              InputLabelProps={{ shrink: true }} />
            <TextField label="Observed date (if officially announced)" type="date" size="small" fullWidth
              value={form.observedDate} onChange={e => setForm(f => ({ ...f, observedDate: e.target.value }))}
              InputLabelProps={{ shrink: true }} helperText="Leave blank if the holiday is observed on its official date." />
          </Box>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDialog(null)} disabled={saveMutation.isPending}>Cancel</Button>
          <Button variant="contained" onClick={save} disabled={saveMutation.isPending}>
            {saveMutation.isPending ? <CircularProgress size={18} /> : 'Save holiday'}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}

/* ------------------------------------------------------------- System Users */

function SystemUsersTab({ isAdmin, canManage }) {
  const { user: me } = useAuth();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [inviteOpen, setInviteOpen] = useState(false);
  const [accessUser, setAccessUser] = useState(null);
  const [rolesOpen, setRolesOpen] = useState(false);
  const { data: roleList = [] } = useQuery({ queryKey: ['rbac', 'roles'], queryFn: () => api.rbac.roles() });

  const load = useCallback(() => {
    setLoading(true);
    // deactivated users and pending invites are listed too, so an admin can see and reactivate them
    api.users.list(undefined, { includeInactive: true })
      .then(setUsers)
      .catch(e => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleRole = async (u, role) => {
    try { await api.users.updateRole(u.userId, role); load(); }
    catch (e) { setError(e.message); }
  };

  const handleManager = async (u, managerUserId) => {
    try { await api.users.updateManager(u.userId, managerUserId || null); load(); }
    catch (e) { setError(e.message); }
  };

  const handleToggleActive = async (u) => {
    try {
      if (u.isActive) await api.users.deactivate(u.userId);
      else await api.users.reactivate(u.userId);
      load();
    } catch (e) { setError(e.message); }
  };

  if (loading) return <Box sx={{ display: 'flex', justifyContent: 'center', mt: 8 }}><CircularProgress /></Box>;
  if (error) return <Alert severity="error" onClose={() => setError('')} sx={{ maxWidth: 600 }}>{error}</Alert>;

  return (
    <Box>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 2 }}>
        <Box>
          <Typography sx={{ fontSize: '1rem', fontWeight: 600, color: TL.gray800 }}>System Users</Typography>
          <Typography sx={{ fontSize: '0.875rem', color: TL.gray500 }}>
            Operators with access to this tenant workspace
          </Typography>
        </Box>
        {canManage && (
          <Box sx={{ display: 'flex', gap: 1 }}>
            <Button variant="outlined" onClick={() => setRolesOpen(true)}>Manage roles</Button>
            <Button variant="contained" startIcon={<PlusIcon size={16} />} onClick={() => setInviteOpen(true)}>
              Invite User
            </Button>
          </Box>
        )}
      </Box>

      <Card>
        <TableContainer>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Name</TableCell>
                <TableCell>Role</TableCell>
                <TableCell>Manager</TableCell>
                <TableCell>Status</TableCell>
                <TableCell align="right">Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {users.map(u => (
                <TableRow key={u.userId} hover>
                  <TableCell>
                    <Typography sx={{ fontSize: '0.875rem', fontWeight: 500, color: 'primary.main' }}>{u.fullName}</Typography>
                    <Typography sx={{ display: 'block', fontSize: '0.75rem', color: TL.gray500 }}>
                      {[u.email, u.jobTitle].filter(Boolean).join(' · ')}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    {isAdmin ? (
                      <TextField select size="small" value={u.role}
                        onChange={e => handleRole(u, e.target.value)}
                        sx={{ minWidth: 140 }}>
                        {roleList.map(r => <MenuItem key={r.code} value={r.code}>{r.name}</MenuItem>)}
                      </TextField>
                    ) : <Chip size="small" label={u.role} />}
                  </TableCell>
                  <TableCell>
                    {isAdmin ? (
                      <TextField select size="small" value={u.managerUserId ?? ''}
                        onChange={e => handleManager(u, e.target.value)}
                        sx={{ minWidth: 160 }}>
                        <MenuItem value="">— None —</MenuItem>
                        {users.filter(m => m.userId !== u.userId).map(m => (
                          <MenuItem key={m.userId} value={m.userId}>{m.fullName}</MenuItem>
                        ))}
                      </TextField>
                    ) : (u.managerName || '—')}
                  </TableCell>
                  <TableCell>
                    <StateBadge value={u.isActive ? (u.inviteStatus === 'pending' ? 'Pending' : 'Active') : 'Inactive'} />
                  </TableCell>
                  <TableCell align="right">
                    {canManage && (
                      <Button size="small" onClick={() => setAccessUser(u)}>Manage access</Button>
                    )}
                    {canManage && u.userId !== me?.userId && (
                      <Tooltip title={u.isActive ? 'Deactivate' : 'Reactivate'}>
                        <Button size="small" color={u.isActive ? 'error' : 'primary'} onClick={() => handleToggleActive(u)}>
                          {u.isActive ? 'Deactivate' : 'Reactivate'}
                        </Button>
                      </Tooltip>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </Card>

      <InviteUserDialog open={inviteOpen} roles={roleList} canManageRoles={canManage} onClose={() => setInviteOpen(false)}
        onSaved={() => { setInviteOpen(false); load(); }} onError={setError} />
      {accessUser && (
        <ManageAccessDialog user={accessUser} onClose={() => setAccessUser(null)} onError={setError} />
      )}
      {rolesOpen && (
        <RolesDialog onClose={() => setRolesOpen(false)} onError={setError} />
      )}
    </Box>
  );
}

function ScreenMatrix({ catalog, groups, access, onSet }) {
  return (
    <>
      {groups.map((g) => (
        <Box key={g} sx={{ mb: 2 }}>
          <Typography sx={{ fontSize: '0.6875rem', fontWeight: 600, textTransform: 'uppercase', letterSpacing: '0.05em', color: TL.gray500, mb: 1 }}>{g}</Typography>
          {catalog.filter((c) => c.group === g).map((c) => (
            <Box key={c.resource} sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', py: 0.5 }}>
              <Typography sx={{ fontSize: '0.875rem' }}>{c.label}</Typography>
              <Box>
                {['NONE', 'READ', 'WRITE'].map((level) => (
                  <Button key={level} size="small"
                    variant={(access[c.resource] || 'NONE') === level ? 'contained' : 'text'}
                    onClick={() => onSet(c.resource, level)}
                    sx={{ minWidth: 68 }}>
                    {level === 'NONE' ? 'None' : level === 'READ' ? 'Read' : 'Write'}
                  </Button>
                ))}
              </Box>
            </Box>
          ))}
        </Box>
      ))}
    </>
  );
}

function RolesDialog({ onClose, onError }) {
  const queryClient = useQueryClient();
  const { data: roleList = [], isLoading } = useQuery({ queryKey: ['rbac', 'roles'], queryFn: () => api.rbac.roles() });
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState(null);

  const remove = useMutation({
    mutationFn: (id) => api.rbac.deleteRole(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['rbac', 'roles'] }),
    onError: (e) => onError?.(e.message),
  });

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>Roles</DialogTitle>
      <DialogContent dividers>
        <Box sx={{ display: 'flex', justifyContent: 'flex-end', mb: 2 }}>
          <Button variant="contained" size="small" startIcon={<PlusIcon size={16} />} onClick={() => setCreating(true)}>New role</Button>
        </Box>
        {isLoading ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 3 }}><CircularProgress /></Box>
        ) : (
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Name</TableCell>
                <TableCell>Scope</TableCell>
                <TableCell>Type</TableCell>
                <TableCell align="right">Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {roleList.map((r) => (
                <TableRow key={r.roleId} hover>
                  <TableCell>{r.name}</TableCell>
                  <TableCell>{r.scope}</TableCell>
                  <TableCell>{r.isSystem ? 'System' : 'Custom'}</TableCell>
                  <TableCell align="right">
                    {!r.isSystem && <Button size="small" onClick={() => setEditing(r)}>Edit</Button>}
                    {!r.isSystem && <Button size="small" color="error" onClick={() => remove.mutate(r.roleId)}>Delete</Button>}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
      {(creating || editing) && (
        <RoleFormDialog role={editing} onClose={() => { setCreating(false); setEditing(null); }}
          onSaved={() => { setCreating(false); setEditing(null); queryClient.invalidateQueries({ queryKey: ['rbac', 'roles'] }); }}
          onError={onError} />
      )}
    </Dialog>
  );
}

function RoleFormDialog({ role, onClose, onSaved, onError }) {
  const { data: catalog = [] } = useQuery({ queryKey: ['rbac', 'catalog'], queryFn: () => api.rbac.catalog() });
  const [name, setName] = useState(role?.name || '');
  const [scope, setScope] = useState(role?.scope || 'ORGANISATION');
  const [perms, setPerms] = useState(role?.permissions || {});
  const [error, setError] = useState('');

  const save = useMutation({
    mutationFn: () => {
      const body = {
        name,
        scope,
        permissions: catalog.map((c) => ({ resource: c.resource, access: perms[c.resource] || 'NONE' })),
      };
      return role ? api.rbac.updateRole(role.roleId, body) : api.rbac.createRole(body);
    },
    onSuccess: (saved) => onSaved?.(saved),
    onError: (e) => { setError(e.message); onError?.(e.message); },
  });

  const groups = [...new Set(catalog.map((c) => c.group))];

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>{role ? 'Edit role' : 'New role'}</DialogTitle>
      <DialogContent dividers>
        <TextField label="Role name" fullWidth size="small" value={name}
          onChange={(e) => setName(e.target.value)} sx={{ mb: 2 }} />
        <TextField select label="Scope" size="small" value={scope}
          onChange={(e) => setScope(e.target.value)} sx={{ minWidth: 220, mb: 2 }}>
          {['ORGANISATION', 'DEPARTMENT', 'UNIT', 'SELF'].map((s) => <MenuItem key={s} value={s}>{s}</MenuItem>)}
        </TextField>
        <ScreenMatrix catalog={catalog} groups={groups} access={perms}
          onSet={(res, lvl) => setPerms((p) => ({ ...p, [res]: lvl }))} />
        {error && <Alert severity="error">{error}</Alert>}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending || !name.trim()}>Save</Button>
      </DialogActions>
    </Dialog>
  );
}

function ManageAccessDialog({ user, onClose, onError }) {
  const queryClient = useQueryClient();
  const [scope, setScope] = useState(null);
  const [access, setAccess] = useState(null);
  const [error, setError] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['user-permissions', user.userId],
    queryFn: ({ signal }) => api.users.permissions(user.userId, { signal }),
  });

  const catalog = data?.catalog || [];
  const effective = data?.effective || {};
  const currentScope = scope ?? data?.scope ?? 'ORGANISATION';
  const currentAccess = access ?? effective;

  const setOne = (key, level) => setAccess((a) => ({ ...(a ?? effective), [key]: level }));

  const applyPreset = (preset) => {
    if (!data) return;
    const m = {};
    if (preset === 'default') { catalog.forEach((c) => { m[c.resource] = data.defaults[c.resource] || 'NONE'; }); }
    else if (preset === 'full') { catalog.forEach((c) => { m[c.resource] = 'WRITE'; }); }
    else if (preset === 'readonly') { catalog.forEach((c) => { m[c.resource] = 'READ'; }); }
    else { catalog.forEach((c) => { m[c.resource] = 'NONE'; }); }
    setAccess(m);
  };

  const save = useMutation({
    mutationFn: () => api.users.updatePermissions(user.userId, {
      scope: currentScope,
      permissions: catalog.map((c) => ({ resource: c.resource, access: currentAccess[c.resource] || 'NONE' })),
    }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['users'] });
      onClose();
    },
    onError: (e) => { setError(e.message); onError?.(e.message); },
  });

  const groups = [...new Set(catalog.map((c) => c.group))];

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Access — {user.fullName}</DialogTitle>
      <DialogContent dividers>
        {isLoading ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 4 }}><CircularProgress /></Box>
        ) : (
          <>
            <Typography sx={{ fontSize: '0.8125rem', color: TL.gray500, mb: 1 }}>Role: {data.role}</Typography>
            <TextField select size="small" label="Scope" value={currentScope}
              onChange={(e) => setScope(e.target.value)} sx={{ minWidth: 220, mb: 2 }}>
              {['ORGANISATION', 'DEPARTMENT', 'UNIT', 'SELF'].map((s) => <MenuItem key={s} value={s}>{s}</MenuItem>)}
            </TextField>

            <Box sx={{ display: 'flex', gap: 1, mb: 2, flexWrap: 'wrap' }}>
              <Button size="small" variant="outlined" onClick={() => applyPreset('default')}>Role default</Button>
              <Button size="small" variant="outlined" onClick={() => applyPreset('readonly')}>Read-only</Button>
              <Button size="small" variant="outlined" onClick={() => applyPreset('full')}>Full access</Button>
              <Button size="small" variant="outlined" onClick={() => applyPreset('clear')}>Clear</Button>
            </Box>

            {groups.map((g) => (
              <Box key={g} sx={{ mb: 2 }}>
                <Typography sx={{ fontSize: '0.6875rem', fontWeight: 600, textTransform: 'uppercase', letterSpacing: '0.05em', color: TL.gray500, mb: 1 }}>{g}</Typography>
                {catalog.filter((c) => c.group === g).map((c) => (
                  <Box key={c.resource} sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', py: 0.5 }}>
                    <Typography sx={{ fontSize: '0.875rem' }}>{c.label}</Typography>
                    <Box>
                      {['NONE', 'READ', 'WRITE'].map((level) => (
                        <Button key={level} size="small"
                          variant={(currentAccess[c.resource] || 'NONE') === level ? 'contained' : 'text'}
                          onClick={() => setOne(c.resource, level)}
                          sx={{ minWidth: 68 }}>
                          {level === 'NONE' ? 'None' : level === 'READ' ? 'Read' : 'Write'}
                        </Button>
                      ))}
                    </Box>
                  </Box>
                ))}
              </Box>
            ))}

            {error && <Alert severity="error">{error}</Alert>}
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending || isLoading}>Save</Button>
      </DialogActions>
    </Dialog>
  );
}

function InviteUserDialog({ open, roles = [], canManageRoles = false, onClose, onSaved, onError }) {
  const queryClient = useQueryClient();
  const [person, setPerson] = useState(null);
  const [form, setForm] = useState({ jobTitle: '', departmentId: '', teamId: '', role: 'ANALYST' });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const [newRoleOpen, setNewRoleOpen] = useState(false);

  const roleQuery = useQuery({ queryKey: ['rbac', 'roles'], queryFn: () => api.rbac.roles(), enabled: open });
  const roleList = roleQuery.data || roles;

  const deptsQuery = useQuery({ queryKey: ['org', 'departments', false], queryFn: () => api.org.departments(false), enabled: open });
  const teamsQuery = useQuery({ queryKey: ['org', 'teams'], queryFn: () => api.org.teams(), enabled: open });
  const departments = deptsQuery.data || [];
  const teams = (teamsQuery.data || []).filter((t) => !form.departmentId || t.departmentId === Number(form.departmentId));

  useEffect(() => {
    if (open) { setPerson(null); setForm({ jobTitle: '', departmentId: '', teamId: '', role: 'ANALYST' }); setError(''); setNewRoleOpen(false); }
  }, [open]);

  const email = person?.email || '';
  const fullName = person?.fullName || '';
  const canSave = !!email.trim() && !!fullName.trim();

  const handleSave = async () => {
    if (!canSave) { setError('Pick a directory user or enter an email and name.'); return; }
    setSaving(true);
    setError('');
    try {
      const body = { email: email.trim(), fullName: fullName.trim(), role: form.role };
      if (form.jobTitle.trim()) body.jobTitle = form.jobTitle.trim();
      if (form.departmentId) body.departmentId = Number(form.departmentId);
      if (form.teamId) body.teamId = Number(form.teamId);
      await api.users.invite(body);
      onSaved();
    } catch (e) { setError(e.message); onError(e.message); }
    finally { setSaving(false); }
  };

  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Invite User</DialogTitle>
      <DialogContent dividers>
        <Grid container spacing={2}>
          <Grid size={{ xs: 12 }}>
            <PersonPicker mode="user" label="User" value={person} onChange={setPerson} />
          </Grid>
          <Grid size={{ xs: 12 }}>
            <TextField label="Job title" fullWidth size="small" value={form.jobTitle}
              onChange={e => setForm(f => ({ ...f, jobTitle: e.target.value }))} />
          </Grid>
          <Grid size={{ xs: 6 }}>
            <TextField select label="Department" fullWidth size="small" value={form.departmentId}
              onChange={e => setForm(f => ({ ...f, departmentId: e.target.value, teamId: '' }))}>
              <MenuItem value="">— None —</MenuItem>
              {departments.map(d => <MenuItem key={d.departmentId} value={String(d.departmentId)}>{d.name}</MenuItem>)}
            </TextField>
          </Grid>
          <Grid size={{ xs: 6 }}>
            <TextField select label="Unit" fullWidth size="small" value={form.teamId}
              disabled={!form.departmentId}
              onChange={e => setForm(f => ({ ...f, teamId: e.target.value }))}>
              <MenuItem value="">— None —</MenuItem>
              {teams.map(t => <MenuItem key={t.teamId} value={String(t.teamId)}>{t.name}</MenuItem>)}
            </TextField>
          </Grid>
          <Grid size={{ xs: 12 }}>
            <Box sx={{ display: 'flex', gap: 1, alignItems: 'flex-start' }}>
              <TextField select label="Role" fullWidth size="small" required value={form.role}
                onChange={e => setForm(f => ({ ...f, role: e.target.value }))}>
                {roleList.map(r => <MenuItem key={r.code} value={r.code}>{r.name}</MenuItem>)}
              </TextField>
              {canManageRoles && (
                <Button variant="outlined" size="small" sx={{ height: 40, whiteSpace: 'nowrap' }}
                  startIcon={<PlusIcon size={16} />} onClick={() => setNewRoleOpen(true)}>
                  Add role
                </Button>
              )}
            </Box>
          </Grid>
          {error && <Grid size={{ xs: 12 }}><Alert severity="error">{error}</Alert></Grid>}
        </Grid>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={handleSave} disabled={saving || !canSave}>
          {saving ? 'Inviting...' : 'Send Invite'}
        </Button>
      </DialogActions>
      {newRoleOpen && (
        <RoleFormDialog onClose={() => setNewRoleOpen(false)}
          onSaved={(created) => {
            setNewRoleOpen(false);
            queryClient.invalidateQueries({ queryKey: ['rbac', 'roles'] });
            if (created?.code) setForm(f => ({ ...f, role: created.code }));
          }}
          onError={onError} />
      )}
    </Dialog>
  );
}
