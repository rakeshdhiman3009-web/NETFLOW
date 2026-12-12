package com.netflow;

import java.time.LocalDateTime;
import java.util.*;

/** Persists measured traffic only. No random or synthetic bandwidth samples are generated. */
final class TrafficService {
    private final Repository repo;
    private final LocalMetricsService local = new LocalMetricsService();
    TrafficService(Repository repo) { this.repo = repo; }

    synchronized List<TrafficSample> record() {
        Map<String,Object> snapshot = local.snapshot();
        Object down = snapshot.get("downloadMbps"), up = snapshot.get("uploadMbps");
        if (!(down instanceof Number) || !(up instanceof Number)) return List.of();
        Set<String> localIps = new HashSet<>();
        Object ips = snapshot.get("ipAddresses");
        if (ips instanceof List<?> list) for (Object ip : list) localIps.add(String.valueOf(ip));
        Optional<Device> host = repo.devices().stream().filter(d -> localIps.contains(d.ip())).findFirst();
        if (host.isEmpty()) return List.of();
        TrafficSample sample = new TrafficSample(0, host.get().id(), ((Number)down).doubleValue(), ((Number)up).doubleValue(), LocalDateTime.now().withNano(0));
        repo.insertTraffic(List.of(sample));
        return List.of(sample);
    }

    List<TrafficSample> latest() { return repo.latestTraffic(); }
    List<TrafficSample> history(int deviceId, int limit) { return repo.trafficHistory(deviceId, limit); }
    List<double[]> topTalkers(int limit) { return repo.topTalkers(limit); }
    String spikeMessage(TrafficSample t, String deviceName) {
        return t.total() > 900 ? String.format("Measured traffic spike on %s: %.0f Mbps", deviceName, t.total()) : null;
    }
}
