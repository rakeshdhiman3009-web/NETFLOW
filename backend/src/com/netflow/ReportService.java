package com.netflow;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class ReportService {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private final Repository repo;
    private final NetworkService network;
    private final Path dir;

    ReportService(Repository repo, NetworkService network, Path dir) {
        this.repo = repo;
        this.network = network;
        this.dir = dir;
    }

    Path exportDevices() {
        return exportAll("devices", "ID,Name,Type,IP,Location,Status,CPU%,Mem%,LatencyMs,PacketLoss%", repo.devices());
    }

    Path exportIncidents() {
        return exportAll("incidents", "ID,Title,Severity,Status,DeviceId,ReportedBy,Created,Resolved", repo.incidents());
    }

    /** Generic + interface: works for any list of Exportable objects (wildcard "? extends"). */
    private Path exportAll(String name, String header, List<? extends Exportable> items) {
        StringBuilder sb = new StringBuilder(header).append('\n');
        for (Exportable e : items) sb.append(e.csvLine());
        return write(name, "csv", sb.toString());
    }

    Path exportBookings() {
        StringBuilder sb = new StringBuilder("ID,ResourceId,UserId,Date,Slot,Purpose,Status\n");
        for (Booking b : repo.bookings()) {
            sb.append(row(b.id(), b.resourceId(), b.userId(), b.date(), b.slot(), b.purpose(), b.status()));
        }
        return write("bookings", "csv", sb.toString());
    }

    String summaryText() {
        NetworkSummary s = network.summary();
        long openInc = repo.countOpenIncidents();
        long pending = repo.bookingsByStatus(BookingStatus.PENDING).size();
        return "NETFLOW OPERATIONAL SUMMARY\n"
                + "Generated: " + LocalDateTime.now().withNano(0) + "\n\n"
                + "Devices: " + s.total() + " total, " + s.online() + " online, " + s.warning()
                + " warning, " + s.offline() + " offline\n"
                + String.format("Average CPU: %.1f%%  Memory: %.1f%%  Latency: %.1f ms  Packet loss: %.2f%%%n",
                        s.avgCpu(), s.avgMem(), s.avgLatency(), s.avgLoss())
                + "Open incidents: " + openInc + "\n"
                + "Pending bookings: " + pending + "\n"
                + "Users: " + repo.countUsers() + "\n";
    }

    /** Stream API: filter / map / sorted / limit / distinct / groupingBy / partitioningBy / summaryStatistics. */
    List<String> analytics() {
        List<Device> devices = repo.devices();
        List<String> out = new ArrayList<>();

        Map<String, Double> cpuByLocation = devices.stream()
                .filter(d -> d.status() != DeviceStatus.OFFLINE)
                .collect(Collectors.groupingBy(Device::location, TreeMap::new, Collectors.averagingInt(Device::cpu)));
        out.add("Average CPU per location (groupingBy + averagingInt):");
        cpuByLocation.forEach((loc, avg) -> out.add(String.format("   %-16s %5.1f%%", loc, avg)));

        out.add("Top 3 busiest devices (sorted + limit):");
        devices.stream().sorted(Comparator.comparingInt(Device::cpu).reversed()).limit(3)
                .forEach(d -> out.add("   " + d.name() + "  CPU " + d.cpu() + "%"));

        out.add("Device types in use (map + distinct + sorted + joining): " + devices.stream()
                .map(d -> d.type().name()).distinct().sorted().collect(Collectors.joining(", ")));

        Map<Boolean, Long> split = devices.stream()
                .collect(Collectors.partitioningBy(d -> d.status() == DeviceStatus.ONLINE, Collectors.counting()));
        out.add("Online vs not online (partitioningBy): " + split.get(true) + " / " + split.get(false));

        IntSummaryStatistics lat = devices.stream().filter(d -> d.status() != DeviceStatus.OFFLINE)
                .mapToInt(Device::latencyMs).summaryStatistics();
        out.add("Latency ms (summaryStatistics): min " + lat.getMin() + ", max " + lat.getMax()
                + String.format(", avg %.1f", lat.getAverage()));

        out.add("Any device above 90% CPU (anyMatch): " + devices.stream().anyMatch(d -> d.cpu() > 90));
        out.add("Incidents per severity (database GROUP BY): " + repo.openIncidentsBySeverity());
        return out;
    }

    Path saveSummary() { return write("summary", "txt", summaryText()); }

    private Path write(String base, String ext, String content) {
        try {
            Files.createDirectories(dir);
            Path p = dir.resolve(base + "-" + LocalDateTime.now().format(STAMP) + "." + ext);
            Files.writeString(p, content, StandardCharsets.UTF_8);
            return p;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write report: " + e.getMessage(), e);
        }
    }

    private static String row(Object... cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(csv(String.valueOf(cells[i])));
        }
        return sb.append('\n').toString();
    }

    /** Quotes for CSV and neutralises spreadsheet formula injection. */
    private static String csv(String v) {
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 && !v.matches("-?\\d+(\\.\\d+)?")) v = "'" + v;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) return "\"" + v.replace("\"", "\"\"") + "\"";
        return v;
    }
}
