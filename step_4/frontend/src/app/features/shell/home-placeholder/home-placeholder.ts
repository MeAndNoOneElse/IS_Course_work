import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'gp-home-placeholder',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './home-placeholder.html',
  styleUrl: './home-placeholder.scss',
})
export class HomePlaceholder {}
