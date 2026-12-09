import { HttpHeaders, HttpResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';

import { DownloadService } from './download.service';

function response(blob: Blob, disposition?: string): HttpResponse<Blob> {
  return new HttpResponse<Blob>({
    body: blob,
    headers: disposition ? new HttpHeaders({ 'Content-Disposition': disposition }) : undefined,
  });
}

// Covers DownloadService, Module M1.
describe('DownloadService', () => {
  let service: DownloadService;
  let clicked: { href: string; download: string } | null;

  beforeEach(() => {
    vi.clearAllMocks();
    clicked = null;
    TestBed.configureTestingModule({ providers: [DownloadService] });
    service = TestBed.inject(DownloadService);
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      clicked = { href: this.href, download: this.download };
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('prefers RFC5987 filename* over filename', () => {
    const header =
      "attachment; filename=fallback.csv; filename*=UTF-8''%D0%BE%D1%82%D1%87%D1%91%D1%82.csv";
    expect(service.filenameFromDisposition(header, 'fallback.csv')).toBe('отчёт.csv');
  });

  it('falls back to plain filename', () => {
    expect(
      service.filenameFromDisposition('attachment; filename="report.csv"', 'fallback.csv'),
    ).toBe('report.csv');
  });

  it('uses the fallback when the header is missing or invalid', () => {
    expect(service.filenameFromDisposition(null, 'fallback.csv')).toBe('fallback.csv');
    expect(service.filenameFromDisposition("filename*=UTF-8''%E0%A4%A", 'fallback.csv')).toBe(
      'fallback.csv',
    );
  });

  it('saves a non-empty blob, clicks a temporary link, and revokes the URL', () => {
    const blob = new Blob(['a,b'], { type: 'text/csv' });
    vi.mocked(URL.createObjectURL).mockReturnValue('blob:mock');

    service.save(
      response(blob, "attachment; filename*=UTF-8''report.csv"),
      'fallback.csv',
    );

    expect(URL.createObjectURL).toHaveBeenCalledWith(blob);
    expect(clicked).toEqual({ href: 'blob:mock', download: 'report.csv' });
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:mock');
    expect(document.querySelector('a[download]')).toBeNull();
  });

  it('uses the fallback name when Content-Disposition is absent', () => {
    const blob = new Blob(['x'], { type: 'text/plain' });
    vi.mocked(URL.createObjectURL).mockReturnValue('blob:mock');

    service.save(response(blob), 'fallback.txt');

    expect(clicked?.download).toBe('fallback.txt');
  });

  it('does not download an empty or missing blob', () => {
    service.save(response(new Blob([])), 'empty.txt');
    service.save(new HttpResponse<Blob>({ body: null }), 'empty.txt');

    expect(URL.createObjectURL).not.toHaveBeenCalled();
    expect(clicked).toBeNull();
  });
});
