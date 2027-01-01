import { createTheme } from '@mui/material/styles';
import { thirdlineTheme, TL } from 'shared';

const sharedComponents = thirdlineTheme.components || {};

const legacyControlsTheme = createTheme({
  ...thirdlineTheme,
  components: {
    ...sharedComponents,
    MuiButton: {
      defaultProps: {},
      styleOverrides: {
        root: { textTransform: 'none', fontWeight: 600, borderRadius: 8, padding: '8px 20px' },
        containedPrimary: { backgroundColor: TL.primary, '&:hover': { backgroundColor: TL.primaryLight } },
        containedSecondary: { backgroundColor: TL.secondary, '&:hover': { backgroundColor: '#3A9D5A' } },
      },
    },
    MuiOutlinedInput: { styleOverrides: {} },
    MuiInputBase: { styleOverrides: {} },
    MuiInputLabel: { styleOverrides: {} },
    MuiFormHelperText: { styleOverrides: {} },
    MuiSelect: { styleOverrides: {} },
    MuiMenu: { styleOverrides: {} },
    MuiPopover: { styleOverrides: {} },
    MuiMenuItem: { styleOverrides: {} },
  },
});

export default legacyControlsTheme;
