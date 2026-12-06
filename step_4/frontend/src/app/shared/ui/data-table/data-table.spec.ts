import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TableModule } from 'primeng/table';

import { DataTable } from './data-table';

@Component({
  standalone: true,
  imports: [DataTable, TableModule],
  template: `
    <gp-data-table
      [value]="rows"
      [loading]="loading"
      [totalRecords]="total"
      [rows]="rowsPerPage"
      [first]="first"
      [emptyMessage]="emptyMessage"
      (pageChange)="pageChanges.push($event)"
    >
      <ng-template pTemplate="header">
        <tr>
          <th>ID</th>
          <th>Тип</th>
        </tr>
      </ng-template>
      <ng-template pTemplate="body" let-row>
        <tr>
          <td>{{ row.id }}</td>
          <td>{{ row.type }}</td>
        </tr>
      </ng-template>
    </gp-data-table>
  `,
})
class DataTableHost {
  rows: Array<{ id: number; type: string }> = [
    { id: 1, type: 'Лыжи' },
    { id: 2, type: 'Сноуборд' },
  ];
  loading = false;
  total = 57;
  rowsPerPage = 20;
  first = 0;
  emptyMessage = 'Пока нет данных';
  pageChanges: Array<{ page: number; size: number }> = [];
}

// Covers FR-UI-UISYS-05, PLAYBOOK §5.4 (DataTable), Module M1.
describe('DataTable', () => {
  let fixture: ComponentFixture<DataTableHost>;
  let host: DataTableHost;

  beforeEach(() => {
    fixture = TestBed.createComponent(DataTableHost);
    host = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renders projected header/body content', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('ID');
    expect(text).toContain('Лыжи');
    expect(text).toContain('Сноуборд');
  });

  it('shows the "Показано 1–20 из 57" page range', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toMatch(/Показано\s+1\s*[–-]\s*20\s+из\s+57/);
  });

  it('emits lazy pageChange with page/size when the next page is requested', () => {
    const next = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      '.p-paginator-next',
    );

    expect(next).not.toBeNull();
    next?.click();
    fixture.detectChanges();

    expect(host.pageChanges).toContainEqual({ page: 1, size: 20 });
  });

  it('renders the empty message when there are no rows', () => {
    host.rows = [];
    host.total = 0;
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Пока нет данных');
  });

  it('renders skeleton rows while loading', () => {
    host.loading = true;
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.p-skeleton')).not.toBeNull();
  });

  it('renders without crashing when there are no rows and no pagination data', () => {
    host.rows = [];
    host.total = 0;
    host.loading = false;
    fixture.detectChanges();

    expect(fixture.nativeElement).toBeTruthy();
  });
});
