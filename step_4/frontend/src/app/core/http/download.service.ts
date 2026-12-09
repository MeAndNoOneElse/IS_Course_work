import { HttpResponse } from '@angular/common/http';
import { Injectable } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class DownloadService {
  filenameFromDisposition(header: string | null, fallback: string): string {
    if (!header) {
      return fallback;
    }
    const utf8 = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(header);
    if (utf8 && utf8[1]) {
      try {
        return decodeURIComponent(utf8[1].trim().replace(/^"|"$/g, ''));
      } catch {
        return fallback;
      }
    }
    const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(header);
    if (plain && plain[1]) {
      return plain[1].trim();
    }
    return fallback;
  }

  save(response: HttpResponse<Blob>, fallbackName: string): void {
    const blob = response.body;
    if (!blob || blob.size === 0) {
      return;
    }
    const filename = this.filenameFromDisposition(
      response.headers.get('Content-Disposition'),
      fallbackName,
    );
    const objectUrl = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = objectUrl;
    link.download = filename;
    link.rel = 'noopener';
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(objectUrl);
  }
}
