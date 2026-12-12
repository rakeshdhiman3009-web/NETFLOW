package com.netflow;

record Device(int id, String name, DeviceType type, String ip, String location, DeviceStatus status,
              int cpu, int mem, int latencyMs, double packetLoss)
        implements Entity, Exportable, Comparable<Device> {
    Device withDetails(String n, DeviceType t, String i, String l, DeviceStatus s) {
        return new Device(id, n, t, i, l, s, cpu, mem, latencyMs, packetLoss);
    }
    Device withStatus(DeviceStatus s) { return new Device(id, name, type, ip, location, s, cpu, mem, latencyMs, packetLoss); }
    Device withMetrics(int c, int m, int lat, double loss, DeviceStatus s) {
        return new Device(id, name, type, ip, location, s, c, m, lat, loss);
    }

    @Override
    public String toCsvRow() {
        return String.join(",", String.valueOf(id), Exportable.escape(name), type.name(), ip, Exportable.escape(location),
                status.name(), String.valueOf(cpu), String.valueOf(mem), String.valueOf(latencyMs), String.valueOf(packetLoss));
    }

    /** Natural order: by name (case-insensitive). */
    @Override
    public int compareTo(Device other) { return name.compareToIgnoreCase(other.name); }
}
