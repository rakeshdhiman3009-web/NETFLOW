package com.netflow;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

final class IncidentService {
    private final Repository repo;

    IncidentService(Repository repo) { this.repo = repo; }

    List<Incident> all() {
        return repo.incidents().stream()
                .sorted(Comparator.comparing((Incident i) -> i.severity().ordinal()).reversed()
                        .thenComparing(Incident::createdAt, Comparator.reverseOrder()))
                .toList();
    }

    List<Incident> bySeverity(Severity s) { return all().stream().filter(i -> i.severity() == s).toList(); }

    Incident report(String title, Severity severity, int deviceId, int reporterId) {
        String t = Validate.text(title, "Title", 100);
        if (deviceId != 0) {
            Device d = repo.findDevice(deviceId)
                    .orElseThrow(() -> new IllegalArgumentException("No device with id " + deviceId));
            if (severity == Severity.CRITICAL && d.status() == DeviceStatus.ONLINE) {
                repo.update(d.withStatus(DeviceStatus.WARNING));
            }
        }
        Incident i = repo.insert(new Incident(0, t, severity, IncidentStatus.OPEN, deviceId, reporterId,
                LocalDateTime.now().withNano(0), null));
        if (severity == Severity.CRITICAL && repo.settings().notifyCritical()) {
            repo.notify("CRITICAL incident #" + i.id() + ": " + t);
        }
        return i;
    }

    Incident setStatus(int id, IncidentStatus status) {
        Incident i = repo.findIncident(id)
                .orElseThrow(() -> new IllegalArgumentException("No incident with id " + id));
        Incident updated = i.withStatus(status,
                status == IncidentStatus.RESOLVED ? LocalDateTime.now().withNano(0) : null);
        repo.update(updated);
        return updated;
    }

    /** PriorityQueue uses Incident.compareTo, so poll() always returns the most urgent open incident. */
    List<Incident> triageOrder() {
        PriorityQueue<Incident> queue = new PriorityQueue<>();
        for (Incident i : repo.incidents()) if (i.status() != IncidentStatus.RESOLVED) queue.add(i);
        List<Incident> order = new ArrayList<>();
        while (!queue.isEmpty()) order.add(queue.poll());
        return order;
    }

    Map<Severity, Long> openBySeverity() { return repo.openIncidentsBySeverity(); }
}
