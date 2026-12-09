import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'gp-forbidden-page',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './forbidden-page.html',
  styleUrl: './forbidden-page.scss',
})
export class ForbiddenPage {}
