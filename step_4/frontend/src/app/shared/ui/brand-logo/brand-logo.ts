import { Component, input } from '@angular/core';

@Component({
  selector: 'gp-brand-logo',
  standalone: true,
  templateUrl: './brand-logo.html',
  styleUrl: './brand-logo.scss',
})
export class BrandLogo {
  readonly size = input<'sm' | 'md'>('md');
}
