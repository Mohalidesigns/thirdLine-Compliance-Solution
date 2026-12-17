import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Alert, Box, Button, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle,
  TextField, Typography,
} from '@mui/material';
import { api } from '../../services/api';

export default function SendFilingLinkDialog({ open, returnId, onClose, onSnackbar }) {
  const qc = useQueryClient();
  const [copied, setCopied] = useState(false);

  const previewQuery = useQuery({
    queryKey: ['returns', 'filing-link-preview', String(returnId)],
    queryFn: ({ signal }) => api.returns.filingLinkPreview(returnId, { signal }),
    enabled: open && returnId != null,
    staleTime: 0,
  });

  const send = useMutation({
    mutationFn: () => api.returns.sendFilingLink(returnId),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['returns'] });
      qc.invalidateQueries({ queryKey: ['tasks'] });
      onSnackbar?.('Filing link sent.');
    },
  });

  const copy = async () => {
    try { setCopied(false); await navigator.clipboard.writeText(link); setCopied(true); }
    catch { onSnackbar?.('Copy failed — select the link manually.'); }
  };

  const sent = send.data;
  const link = sent?.path ? `${window.location.origin}${sent.path}` : '';
  const preview = sent || previewQuery.data;
  const recipients = preview?.recipients || [];
  const cc = preview?.cc || [];

  const close = () => { send.reset(); setCopied(false); onClose(); };

  return (
    <Dialog open={open} onClose={close} maxWidth="sm" fullWidth>
      <DialogTitle>{sent ? 'Filing link sent' : 'Send the filing link'}</DialogTitle>
      <DialogContent>
        {previewQuery.isPending && !sent && (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 3 }}><CircularProgress /></Box>
        )}
        {previewQuery.isError && !sent && (
          <Alert severity="error">{previewQuery.error.message || 'Could not prepare the filing link.'}</Alert>
        )}
        {send.isError && <Alert severity="error" sx={{ mb: 2 }}>{send.error.message}</Alert>}
        {preview && (
          <>
            <Box sx={{ border: 1, borderColor: 'divider', borderRadius: 2, p: 2, bgcolor: 'action.hover' }}>
              <Typography variant="caption" color="text.secondary">To</Typography>
              <Typography variant="body2" sx={{ mb: 1 }}>{recipients.join(', ') || '—'}</Typography>
              {cc.length > 0 && (
                <>
                  <Typography variant="caption" color="text.secondary">Cc</Typography>
                  <Typography variant="body2" sx={{ mb: 1 }}>{cc.join(', ')}</Typography>
                </>
              )}
              <Typography variant="caption" color="text.secondary">Subject</Typography>
              <Typography variant="body2" sx={{ mb: 1 }}>{preview.subject}</Typography>
              <Typography variant="caption" color="text.secondary">Message</Typography>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>{preview.body}</Typography>
            </Box>
            {sent && (
              <TextField fullWidth size="small" label="Link" value={link} onFocus={(e) => e.target.select()}
                slotProps={{ input: { readOnly: true } }} sx={{ mt: 2 }} />
            )}
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={close}>Close</Button>
        {sent
          ? <Button variant="contained" onClick={copy}>{copied ? 'Copied' : 'Copy link'}</Button>
          : <Button variant="contained" onClick={() => send.mutate()}
              disabled={!preview || previewQuery.isPending || previewQuery.isError || send.isPending}>
              {send.isPending ? 'Sending…' : 'Send link'}
            </Button>}
      </DialogActions>
    </Dialog>
  );
}
