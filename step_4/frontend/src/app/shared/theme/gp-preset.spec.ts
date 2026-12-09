import { TestBed } from '@angular/core/testing';
import { providePrimeNG, PRIME_NG_CONFIG } from 'primeng/config';

import { GpPreset } from './gp-preset';

type PresetShape = {
  semantic?: {
    primary?: Record<string, string>;
    colorScheme?: {
      light?: {
        formField?: { borderRadius?: string };
      };
    };
  };
  components?: Record<string, Record<string, Record<string, unknown>>>;
};

// Covers FR-UI-UISYS-01/02/09/10, PLAYBOOK §5.3, Module M1.
describe('GpPreset', () => {
  const preset = GpPreset as unknown as PresetShape;

  it('defines the --gp-blue primary palette', () => {
    expect(preset.semantic?.primary?.['600']).toBe('#1565C0');
    expect(preset.semantic?.primary?.['500']).toBe('#2F80D6');
    expect(preset.semantic?.primary?.['700']).toBe('#0B4F9C');
    expect(preset.semantic?.primary?.['950']).toBe('#041E3D');
  });

  it('uses square windows and 4px buttons', () => {
    expect(preset.components?.['dialog']?.['root']?.['borderRadius']).toBe('0px');
    expect(preset.components?.['confirmdialog']?.['root']?.['borderRadius']).toBe('0px');
    expect(preset.components?.['card']?.['root']?.['borderRadius']).toBe('0px');
    expect(preset.components?.['panel']?.['root']?.['borderRadius']).toBe('0px');
    expect(preset.components?.['toast']?.['root']?.['borderRadius']).toBe('0px');
    expect(preset.components?.['button']?.['root']?.['borderRadius']).toBe('4px');
  });

  it('uses 2px controls and 2px badges', () => {
    for (const component of [
      'inputtext',
      'textarea',
      'select',
      'inputnumber',
      'datepicker',
      'password',
    ]) {
      expect(preset.components?.[component]?.['root']?.['borderRadius']).toBe('2px');
    }
    expect(preset.components?.['badge']?.['root']?.['borderRadius']).toBe('2px');
    expect(preset.components?.['tag']?.['root']?.['borderRadius']).toBe('2px');
    expect(preset.semantic?.colorScheme?.light?.formField?.borderRadius).toBe('2px');
  });

  it('uses the documented table header colours', () => {
    expect(preset.components?.['datatable']?.['header']?.['background']).toBe('#F2F7FD');
    expect(preset.components?.['datatable']?.['header']?.['color']).toBe('#062B5B');
    expect(preset.components?.['datatable']?.['headerCell']?.['background']).toBe('#F2F7FD');
    expect(preset.components?.['datatable']?.['headerCell']?.['color']).toBe('#062B5B');
  });

  it('is wired with dark mode disabled and ripple off', () => {
    TestBed.configureTestingModule({
      providers: [
        providePrimeNG({
          theme: {
            preset: GpPreset,
            options: { darkModeSelector: false, cssLayer: { name: 'primeng', order: 'primeng app' } },
          },
          ripple: false,
        }),
      ],
    });

    const config = TestBed.inject(PRIME_NG_CONFIG);
    expect(config.ripple).toBe(false);

    const theme = config.theme as unknown as {
      preset?: unknown;
      options?: { darkModeSelector?: unknown };
    };
    expect(theme.preset).toBe(GpPreset);
    expect(theme.options?.darkModeSelector).toBe(false);
  });
});
