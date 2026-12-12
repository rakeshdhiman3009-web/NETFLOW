package com.netflow;

/**
 * OOP showcase: abstract class + inheritance + polymorphism.
 * Device is a record (cannot extend a class), so a DeviceProfile wraps one and adds type-specific behaviour.
 */
abstract class DeviceProfile {
    private static int created = 0;              // static: shared by all objects
    static { created = 0; }                      // static initialiser block

    protected final Device device;

    protected DeviceProfile(Device device) {     // constructor
        this.device = device;                    // this = the object being built
        created++;
    }

    static int created() { return created; }

    /** Factory: picks the right subclass for the device type. */
    static DeviceProfile of(Device d) {
        return switch (d.type()) {
            case ROUTER -> new RouterProfile(d);
            case SWITCH -> new SwitchProfile(d);
            case ACCESS_POINT -> new AccessPointProfile(d);
            case FIREWALL -> new FirewallProfile(d);
            case SERVER -> new ServerProfile(d);
            case PRINTER -> new PrinterProfile(d);
        };
    }

    /** Abstract methods: every subclass must implement them (each has its own formula). */
    abstract String role();

    abstract double penalty();

    /** Health 0-100. Offline devices score 0. */
    final int healthScore() {                    // final: cannot be overridden
        if (device.status() == DeviceStatus.OFFLINE) return 0;
        return (int) Math.max(0, Math.min(100, Math.round(100 - penalty())));
    }

    String summary() {
        return String.format("%-18s %-12s health %3d/100", device.name(), role(), healthScore());
    }

    @Override
    public String toString() { return summary(); }

    // ---------------------------------------------------------------- subclasses (static nested classes)

    static final class RouterProfile extends DeviceProfile {
        RouterProfile(Device d) { super(d); }
        @Override String role() { return "Router"; }
        @Override double penalty() { return device.cpu() * 0.3 + device.packetLoss() * 6 + device.latencyMs() * 0.1; }
    }

    static final class SwitchProfile extends DeviceProfile {
        SwitchProfile(Device d) { super(d); }
        @Override String role() { return "Switch"; }
        @Override double penalty() { return device.cpu() * 0.25 + device.packetLoss() * 8; }
    }

    static final class AccessPointProfile extends DeviceProfile {
        AccessPointProfile(Device d) { super(d); }
        @Override String role() { return "Access point"; }
        @Override double penalty() { return device.cpu() * 0.25 + device.latencyMs() * 0.25 + device.packetLoss() * 5; }
        @Override String summary() {                 // overrides AND reuses the parent version
            return super.summary() + (device.latencyMs() > 50 ? "  (slow Wi-Fi)" : "");
        }
    }

    static final class FirewallProfile extends DeviceProfile {
        FirewallProfile(Device d) { super(d); }
        @Override String role() { return "Firewall"; }
        @Override double penalty() { return device.cpu() * 0.4 + device.mem() * 0.15; }
    }

    static final class PrinterProfile extends DeviceProfile {
        PrinterProfile(Device d) { super(d); }
        @Override String role() { return "Printer"; }
        @Override double penalty() { return device.cpu() * 0.2 + device.packetLoss() * 3; }
    }

    static final class ServerProfile extends DeviceProfile {
        ServerProfile(Device d) { super(d); }
        @Override String role() { return "Server"; }
        @Override double penalty() { return device.cpu() * 0.3 + device.mem() * 0.3; }
    }
}
