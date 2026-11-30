import { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery, useMutation } from '@tanstack/react-query';
import { Box, Typography, TextField, Button, Alert, CircularProgress } from '@mui/material';
import { TL } from 'shared';
import verityLogoLight from '../atheris-verity/verity-logo-on-white.svg';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { homeFor } from '../utils/rbac';

export default function AcceptInvitePage() {
  const { token } = useParams();
  const navigate = useNavigate();
  const { completeInvite } = useAuth();
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState('');

  const { data, isLoading, isError, error: queryError } = useQuery({
    queryKey: ['invite', token],
    queryFn: () => api.auth.validateInvite(token),
    retry: false,
  });

  const accept = useMutation({
    mutationFn: () => completeInvite({ token, password, confirmPassword: confirm, deviceName: 'web' }),
    onSuccess: (res) => navigate(homeFor(res?.user), { replace: true }),
    onError: (e) => setError(e.message || 'Could not activate your account.'),
  });

  const submit = (e) => {
    e.preventDefault();
    setError('');
    if (password.length < 8) { setError('Password must be at least 8 characters.'); return; }
    if (password !== confirm) { setError('Passwords do not match.'); return; }
    accept.mutate();
  };

  return (
    <Box sx={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', bgcolor: TL.bg, p: 2 }}>
      <Box sx={{ width: 440, maxWidth: '100%' }}>
        <Box component="img" src={verityLogoLight} alt="Verity Compliance" sx={{ height: 40, width: 'auto', mb: 3 }} />
        <Box sx={{ bgcolor: '#FFFFFF', border: `1px solid ${TL.gray100}`, borderRadius: '12px', boxShadow: TL.cardShadow, p: 4 }}>
          {isLoading && (
            <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}><CircularProgress /></Box>
          )}

          {isError && (
            <Alert severity="error">{queryError?.message || 'This invite link is invalid or has expired.'}</Alert>
          )}

          {data && (
            <>
              <Typography component="h1" sx={{ fontSize: '1.375rem', fontWeight: 700, color: TL.textPrimary }}>
                {data.requiresPassword ? 'Activate your account' : 'You have been invited'}
              </Typography>
              <Typography sx={{ fontSize: '0.875rem', color: TL.gray500, mt: 0.5, mb: 3 }}>
                {data.fullName} · {data.email} · {data.role}
              </Typography>

              {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

              {data.requiresPassword ? (
                <form onSubmit={submit}>
                  <TextField fullWidth type="password" label="Choose a password" value={password}
                    onChange={(e) => setPassword(e.target.value)} sx={{ mb: 2 }} />
                  <TextField fullWidth type="password" label="Confirm password" value={confirm}
                    onChange={(e) => setConfirm(e.target.value)} sx={{ mb: 2.5 }} />
                  <Typography sx={{ fontSize: '0.75rem', color: TL.gray500, mb: 2 }}>
                    At least 8 characters with an uppercase letter, a number and a special character.
                  </Typography>
                  <Button type="submit" fullWidth variant="contained" size="large" disabled={accept.isPending}>
                    {accept.isPending ? <CircularProgress size={22} sx={{ color: '#fff' }} /> : 'Activate account'}
                  </Button>
                </form>
              ) : (
                <>
                  <Alert severity="info" sx={{ mb: 2.5 }}>
                    Your organisation signs in with your directory password. Continue to sign in to activate your account.
                  </Alert>
                  <Button fullWidth variant="contained" size="large" onClick={() => navigate('/login')}>
                    Continue to sign in
                  </Button>
                </>
              )}
            </>
          )}
        </Box>
      </Box>
    </Box>
  );
}
