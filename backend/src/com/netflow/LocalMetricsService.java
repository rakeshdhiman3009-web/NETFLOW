package com.netflow;

import java.lang.management.ManagementFactory;
import java.net.*;
import java.util.*;
import com.sun.management.OperatingSystemMXBean;

/** Reads real metrics from the Windows machine running the NetFlow Java backend. */
final class LocalMetricsService {
    private final OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private long previousRx = -1, previousTx = -1, previousAt = -1;
    private double rxMbps = -1, txMbps = -1;

    synchronized Map<String,Object> snapshot() {
        long total = os.getTotalMemorySize();
        long free = os.getFreeMemorySize();
        double cpu = os.getCpuLoad();
        if (cpu < 0) cpu = 0;
        List<String> addresses = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> ips = ni.getInetAddresses();
                while (ips.hasMoreElements()) {
                    InetAddress ip = ips.nextElement();
                    if (ip instanceof Inet4Address && !ip.isLoopbackAddress()) addresses.add(ip.getHostAddress());
                }
            }
        } catch (Exception ignored) { }
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("hostname", System.getenv().getOrDefault("COMPUTERNAME", "Local computer"));
        result.put("platform", System.getProperty("os.name"));
        result.put("cpuPercent", Math.round(cpu * 1000.0) / 10.0);
        result.put("memoryTotalBytes", total);
        result.put("memoryUsedBytes", Math.max(0, total - free));
        result.put("memoryPercent", total > 0 ? Math.round((total - free) * 1000.0 / total) / 10.0 : 0);
        result.put("ipAddresses", addresses);
        long[] counters = windowsNetworkCounters();
        if (counters != null) {
            long now = System.nanoTime();
            if (previousAt > 0 && now > previousAt && counters[0] >= previousRx && counters[1] >= previousTx) {
                double seconds = (now - previousAt) / 1_000_000_000.0;
                rxMbps = ((counters[0] - previousRx) * 8.0 / seconds) / 1_000_000.0;
                txMbps = ((counters[1] - previousTx) * 8.0 / seconds) / 1_000_000.0;
            }
            previousRx = counters[0]; previousTx = counters[1]; previousAt = now;
        }
        result.put("downloadMbps", rxMbps < 0 ? null : Math.round(rxMbps * 100.0) / 100.0);
        result.put("uploadMbps", txMbps < 0 ? null : Math.round(txMbps * 100.0) / 100.0);
        result.put("networkCountersAvailable", counters != null);
        result.put("sampledAt", java.time.Instant.now().toString());
        result.put("source", "OperatingSystemMXBean (actual local host metrics)");
        return result;
    }

    private long[] windowsNetworkCounters() {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")) return null;
        String script = "$s=Get-NetAdapterStatistics | Where-Object {$_.ReceivedBytes -ne $null}; $rx=($s | Measure-Object -Property ReceivedBytes -Sum).Sum; $tx=($s | Measure-Object -Property SentBytes -Sum).Sum; Write-Output ($rx.ToString() + ',' + $tx.ToString())";
        try {
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script).redirectErrorStream(true).start();
            if (!p.waitFor(4, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); return null; }
            String out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
            String[] parts = out.split(",");
            if (p.exitValue() != 0 || parts.length != 2) return null;
            return new long[]{Long.parseLong(parts[0].trim()), Long.parseLong(parts[1].trim())};
        } catch (Exception e) { return null; }
    }
}
