package ru.itmo.is.analytics.export;

/** Export payload (PLAYBOOK §14.8, FR-ANL-5). */
public record ReportFile(String filename, String contentType, byte[] content) {
}