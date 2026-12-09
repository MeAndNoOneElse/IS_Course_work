import { definePreset } from '@primeng/themes';
import Aura from '@primeng/themes/aura';

type PresetConfig = Parameters<typeof definePreset>[1];

export const GpPreset = definePreset(Aura, {
  semantic: {
    primary: {
      50: '#F2F7FD',
      100: '#DCEAF8',
      200: '#C7DCF3',
      300: '#8FBCE8',
      400: '#5AA0E0',
      500: '#2F80D6',
      600: '#1565C0',
      700: '#0B4F9C',
      800: '#0A3D7A',
      900: '#062B5B',
      950: '#041E3D',
    },
    colorScheme: {
      light: {
        primary: {
          color: '{primary.600}',
          contrastColor: '#FFFFFF',
          inverseColor: '#FFFFFF',
          hoverColor: '{primary.500}',
          activeColor: '{primary.700}',
        },
        highlight: {
          background: '{primary.50}',
          focusBackground: '{primary.100}',
          color: '{primary.700}',
          focusColor: '{primary.800}',
        },
        surface: {
          0: '#FFFFFF',
          50: '#F5F8FC',
          100: '#F2F7FD',
          200: '#D7E2EF',
          300: '#B7C9DD',
          400: '#8A97A6',
          500: '#5B6B7C',
          600: '#10243A',
        },
        text: {
          color: '#10243A',
          mutedColor: '#5B6B7C',
        },
        focusRing: {
          color: '#2F80D6',
          ringColor: 'rgba(47, 128, 214, 0.25)',
          ringWidth: '2px',
          ringOffset: '0px',
        },
        formField: {
          background: '#FFFFFF',
          borderColor: '#D7E2EF',
          hoverBorderColor: '#B7C9DD',
          focusBorderColor: '#1565C0',
          invalidBorderColor: '#B3261E',
          color: '#10243A',
          placeholderColor: '#8A97A6',
          paddingX: '0.75rem',
          paddingY: '0.5rem',
          borderRadius: '2px',
        },
      },
    },
  },
  components: {
    button: {
      root: {
        borderRadius: '4px',
        paddingX: '1rem',
        paddingY: '0.625rem',
        label: { fontWeight: '500' },
      },
    },
    dialog: {
      root: {
        borderRadius: '0px',
        shadow: '0 12px 32px rgba(16, 36, 58, 0.18)',
      },
      header: { padding: '1rem 1.25rem' },
      content: { padding: '1.25rem' },
      footer: { padding: '1rem 1.25rem' },
    },
    confirmdialog: {
      root: { borderRadius: '0px' },
    },
    datatable: {
      root: { borderRadius: '0px' },
      header: {
        background: '#F2F7FD',
        color: '#062B5B',
        borderColor: '#D7E2EF',
      },
      headerCell: {
        background: '#F2F7FD',
        color: '#062B5B',
        borderColor: '#D7E2EF',
      },
      bodyCell: { borderColor: '#D7E2EF' },
      row: {
        hoverBackground: '#F2F7FD',
        selectedBackground: '#DCEAF8',
      },
    },
    inputtext: { root: { borderRadius: '2px' } },
    textarea: { root: { borderRadius: '2px' } },
    select: { root: { borderRadius: '2px' } },
    inputnumber: { root: { borderRadius: '2px' } },
    datepicker: { root: { borderRadius: '2px' } },
    password: { root: { borderRadius: '2px' } },
    card: { root: { borderRadius: '0px' } },
    panel: { root: { borderRadius: '0px' } },
    badge: { root: { borderRadius: '2px' } },
    tag: { root: { borderRadius: '2px' } },
    toast: { root: { borderRadius: '0px' } },
  },
} as PresetConfig);
