package com.netflow;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** Uses real ICMP reachability checks for registered devices; it never invents device telemetry. */
final class NetworkService {
    private final Repository repo;
    NetworkService(Repository repo) { this.repo = repo; }

    void tick() {
        Settings settings = repo.settings();
        for (Device first : repo.devices()) {
            // Read the newest row just before pinging and save it right after, so CPU/RAM values that an agent
            // reported meanwhile are never overwritten with old numbers.
            Device d = repo.findDevice(first.id()).orElse(first);
            Device updated = probe(d);
            String msg = changeMessage(d, updated, settings);
            if (msg != null) repo.notify(msg);
            repo.updateMetrics(List.of(updated));
        }
    }

    /** Status/latency/loss come from the ping. CPU and memory are kept as they are. */
    private Device probe(Device d) {
        if (d.ip() == null || d.ip().isBlank()) return d.withMetrics(d.cpu(), d.mem(), 0, 100.0, DeviceStatus.OFFLINE);
        int sent = 1, received = 0, totalMs = 0;
        for (int i = 0; i < sent; i++) {
            long start = System.nanoTime();
            try {
                boolean ok = ping(d.ip(), 900);
                if (ok) { received++; totalMs += (int)Math.max(1, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)); }
            } catch (Exception ignored) { }
        }
        double loss = (sent - received) * 100.0 / sent;
        if (received == 0) return d.withMetrics(d.cpu(), d.mem(), 0, 100.0, DeviceStatus.OFFLINE);
        int latency = Math.max(1, totalMs / received);
        DeviceStatus status = (loss > 0 || latency > 150) ? DeviceStatus.WARNING : DeviceStatus.ONLINE;
        return d.withMetrics(d.cpu(), d.mem(), latency, loss, status);
    }

    boolean ping(String host, int timeoutMs) throws Exception {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        ProcessBuilder pb = windows
                ? new ProcessBuilder("ping", "-n", "1", "-w", String.valueOf(timeoutMs), host)
                : new ProcessBuilder("ping", "-c", "1", "-W", String.valueOf(Math.max(1, timeoutMs / 1000)), host);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        boolean ended = process.waitFor(timeoutMs + 500L, TimeUnit.MILLISECONDS);
        if (!ended) { process.destroyForcibly(); return false; }
        String output = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        return process.exitValue() == 0 && (output.toLowerCase(Locale.ROOT).contains("ttl=") || output.toLowerCase(Locale.ROOT).contains("bytes from"));
    }

    String changeMessage(Device before, Device after, Settings settings) {
        if (after.status() == before.status()) return null;
        return switch (after.status()) {
            case OFFLINE -> settings.notifyOffline() ? before.name() + " is unreachable (ICMP)" : null;
            case WARNING -> before.name() + " has packet loss or high latency";
            case ONLINE -> before.name() + " is reachable again";
        };
    }

    NetworkSummary summary() {
        List<Device> ds = repo.devices();
        long online = ds.stream().filter(d -> d.status() == DeviceStatus.ONLINE).count();
        long warn = ds.stream().filter(d -> d.status() == DeviceStatus.WARNING).count();
        long off = ds.stream().filter(d -> d.status() == DeviceStatus.OFFLINE).count();
        List<Device> live = ds.stream().filter(d -> d.status() != DeviceStatus.OFFLINE).toList();
        return new NetworkSummary(ds.size(), (int) online, (int) warn, (int) off,
                live.stream().mapToInt(Device::cpu).average().orElse(0),
                live.stream().mapToInt(Device::mem).average().orElse(0),
                live.stream().mapToInt(Device::latencyMs).average().orElse(0),
                live.stream().mapToDouble(Device::packetLoss).average().orElse(0));
    }

    List<String> topology() {
        List<String> out = new ArrayList<>(); out.add("[Network]");
        Map<String,List<Device>> byLoc = repo.devices().stream().sorted(Comparator.comparing(Device::name))
                .collect(Collectors.groupingBy(Device::location, LinkedHashMap::new, Collectors.toList()));
        for (var e : byLoc.entrySet()) { out.add("  |-- " + e.getKey()); for (Device d : e.getValue())
            out.add("      |-- [" + d.status() + "] " + d.name() + " " + d.ip() + (d.status()==DeviceStatus.OFFLINE?"":" "+d.latencyMs()+"ms")); }
        return out;
    }
}
