import { useNavigate, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Box, Typography, Chip, Button, CircularProgress, Alert } from '@mui/material';
import { TL, FingerPrintIcon, GlobeAltIcon, DocumentTextIcon, UserCircleIcon, ScaleIcon, InformationCircleIcon, ArrowLeftIcon } from 'shared';
import { api } from '../services/api';
import { Section, Field, FieldGrid, CARD_SX } from '../components/detailKit';

const COUNTRY_NAMES = { ng: 'Nigeria', un: 'UN', kw: 'Kuwait', qa: 'Qatar', cd: 'DR Congo', af: 'Afghanistan', ye: 'Yemen', sa: 'Saudi Arabia', ly: 'Libya', kp: 'North Korea', ru: 'Russia', ir: 'Iran', iq: 'Iraq', sy: 'Syria', sd: 'Sudan', so: 'Somalia', lb: 'Lebanon', ml: 'Mali', ht: 'Haiti' };
const countryName = (c) => COUNTRY_NAMES[c] || c;

const PROGRAM_NAMES = { 'UN-SCISIL': 'ISIL / Al-Qaida', 'UN-SC1718': 'North Korea', 'UN-SC1533': 'DR Congo', 'UN-SC1988': 'Taliban', 'UN-SC1970': 'Libya', 'UN-SC1737': 'Iran', 'UN-SC1518': 'Iraq', 'UN-SC2127': 'Central African Republic', 'UN-SC2140': 'Yemen', 'UN-SC2206': 'South Sudan', 'UN-SC2653': 'Haiti', 'UN-SC2713': 'Al-Shabaab', 'UN-SC1591': 'Sudan' };
const programName = (p) => PROGRAM_NAMES[p] || p;

const NG = 'ng_nigsac_sanctions';
const listKind = (code) => (code === NG ? 'NG' : 'UN');
const isIndividual = (t) => t === 'Person';

const fmtDate = (d) => (d ? new Date(d).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' }) : '');
const joinList = (arr) => (Array.isArray(arr) ? arr.filter(Boolean).join(', ') : '');
const countryList = (arr) => (Array.isArray(arr) ? arr.map(countryName).filter(Boolean).join(', ') : '');

function F({ label, value, mono }) {
  const v = typeof value === 'string' ? value.trim() : value;
  if (!v) return null;
  return <Field label={label} value={v} mono={mono} />;
}

function LongText({ title, text, icon }) {
  if (!text) return null;
  return (
    <Section icon={icon} title={title}>
      <Typography sx={{ whiteSpace: 'pre-wrap', lineHeight: 1.7, fontSize: '0.875rem', color: TL.gray700 }}>{text}</Typography>
    </Section>
  );
}

export default function SanctionEntryDetailPage() {
  const navigate = useNavigate();
  const { entryId } = useParams();

  const { data: entry, isLoading, error } = useQuery({
    queryKey: ['screening', 'entry', String(entryId)],
    queryFn: () => api.screening.entry(entryId),
    enabled: !!entryId,
  });

  if (isLoading) {
    return <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}><CircularProgress /></Box>;
  }
  if (error || !entry) {
    return (
      <Box>
        <Button variant="outlined" startIcon={<FingerPrintIcon size={16} />} onClick={() => navigate('/screening')} sx={{ mb: 2 }}>
          Back to screening
        </Button>
        <Alert severity="error">{error?.message || 'Failed to load list entry.'}</Alert>
      </Box>
    );
  }

  const kind = listKind(entry.datasetCode);
  const individual = isIndividual(entry.schemaType);

  return (
    <Box>
      <Button size="small" variant="text" startIcon={<ArrowLeftIcon size={16} />} onClick={() => navigate('/screening')}
        sx={{ mb: 1.5, ml: -1, px: 1, color: TL.gray500, '&:hover': { color: TL.primary, bgcolor: 'transparent' } }}>
        Back to screening
      </Button>

      <Box sx={{ ...CARD_SX, mb: 3 }}>
        <Box sx={{ px: 3, py: 2.5 }}>
          <Typography component="h2" sx={{ fontSize: '1.25rem', fontWeight: 700, lineHeight: '1.75rem', color: TL.textPrimary }}>
            {entry.name || entry.caption || 'List entry'}
          </Typography>
          {(entry.aliases || []).length > 0 && (
            <Typography sx={{ fontSize: '0.8125rem', color: TL.gray500, mt: 0.5 }}>Also known as {entry.aliases.join(', ')}</Typography>
          )}
          <Box sx={{ mt: 2.5 }}>
            <FieldGrid sx={{ gridTemplateColumns: { xs: '1fr', sm: 'repeat(3, 1fr)' } }}>
            {individual ? (
              <>
                <F label="First Name" value={entry.firstName} />
                <F label="Middle Name" value={entry.middleName} />
                <F label="Surname" value={entry.lastName} />
                <F label="Date of Birth" value={joinList(entry.birthDates)} />
                <F label="Birth Country" value={entry.birthCountry} />
                <F label="Birth City" value={entry.birthCity} />
                <F label="Nationality" value={entry.nationality ? countryList(entry.nationality) : ''} />
                {kind === 'UN' && <F label="Position" value={entry.position} />}
                {kind === 'UN' && <F label="Title" value={entry.title} />}
              </>
            ) : (
              <>
                <F label="Entity Name" value={entry.name || entry.caption} />
                <F label="Incorporation Number" value={entry.registrationNumber} mono />
                <F label="Incorporation Date" value={fmtDate(entry.incorporationDate)} />
                <F label="Country" value={countryList(entry.countries)} />
              </>
            )}
            <F label="Reference Number" value={entry.referenceNo} mono />
            <F label="Record Date" value={fmtDate(entry.listingDate)} />
            <F label="Sanction Date" value={fmtDate(entry.sanctionDate)} />
            </FieldGrid>
          </Box>
        </Box>
      </Box>

      <Section icon={<ScaleIcon size={18} />} title="Designation">
        {kind === 'UN' && (entry.programs || []).length > 0 && (
          <FieldGrid>
            <Field label="Program" value={(entry.programs || []).map(programName).join(', ')} />
          </FieldGrid>
        )}
        {entry.reason && (
          <Box sx={{ mt: kind === 'UN' && (entry.programs || []).length > 0 ? 3 : 0 }}>
            <Typography sx={{ fontWeight: 600, textTransform: 'uppercase', letterSpacing: '0.05em', fontSize: '0.625rem', color: TL.gray400, mb: 1 }}>
              Reason for Designation
            </Typography>
            <Typography sx={{ whiteSpace: 'pre-wrap', lineHeight: 1.7, fontSize: '0.875rem', color: TL.gray700 }}>{entry.reason}</Typography>
          </Box>
        )}
      </Section>

      {((entry.phoneNumbers || []).length > 0 || (entry.addresses || []).length > 0 || entry.comments) && (
        <Section icon={<UserCircleIcon size={18} />} title="Contact & Comments">
          <FieldGrid>
            {(entry.phoneNumbers || []).length > 0 && <Field label={individual ? 'Phone Number' : 'Phone Numbers'} value={joinList(entry.phoneNumbers)} />}
            {(entry.addresses || []).length > 0 && <Field label="Address" value={(entry.addresses || []).join('; ')} />}
            {entry.comments && <Field label="Comments" value={entry.comments} />}
          </FieldGrid>
        </Section>
      )}

      {(entry.aliases || []).length > 0 && (
        <Section icon={<GlobeAltIcon size={18} />} title="Aliases">
          <Box sx={{ display: 'flex', gap: 0.75, flexWrap: 'wrap' }}>
            {entry.aliases.map((a, i) => <Chip key={i} size="small" variant="outlined" label={a} />)}
          </Box>
        </Section>
      )}

      {(entry.identifiers || []).length > 0 && (
        <Section icon={<DocumentTextIcon size={18} />} title="Identifiers">
          <Box sx={{ display: 'flex', gap: 0.75, flexWrap: 'wrap' }}>
            {entry.identifiers.map((id, i) => <Chip key={i} size="small" variant="outlined" label={id} sx={{ fontFamily: TL.mono }} />)}
          </Box>
        </Section>
      )}

      {kind === 'NG' && <LongText icon={<InformationCircleIcon size={18} />} title="Press Release" text={entry.pressRelease} />}
      {kind === 'NG' && <LongText icon={<DocumentTextIcon size={18} />} title="Narrative Summary" text={entry.narrativeSummary} />}
    </Box>
  );
}
