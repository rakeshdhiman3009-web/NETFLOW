package com.netflow;

import java.time.LocalDateTime;

record Incident(int id, String title, Severity severity, IncidentStatus status, int deviceId, int reportedBy,
                LocalDateTime createdAt, LocalDateTime resolvedAt)
        implements Entity, Exportable, Comparable<Incident> {
    Incident withStatus(IncidentStatus s, LocalDateTime resolved) {
        return new Incident(id, title, severity, s, deviceId, reportedBy, createdAt, resolved);
    }

    @Override
    public String toCsvRow() {
        return String.join(",", String.valueOf(id), Exportable.escape(title), severity.name(), status.name(),
                String.valueOf(deviceId), String.valueOf(reportedBy), createdAt.toString(),
                resolvedAt == null ? "" : resolvedAt.toString());
    }

    /** Natural order = triage order: most severe first, then oldest first. */
    @Override
    public int compareTo(Incident other) {
        int bySeverity = other.severity.compareTo(severity);
        return bySeverity != 0 ? bySeverity : createdAt.compareTo(other.createdAt);
    }
}
