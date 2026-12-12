package com.netflow;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Creates the bootstrap administrator and initial network data on an empty database. */
final class Seeder {
    private Seeder() { }

    static void seedIfEmpty(Repository repo) {
        if (repo.countUsers() > 0) return;
        repo.saveSettings(new Settings(5, true, true, 6));

        String adminName = System.getenv().getOrDefault("NETFLOW_ADMIN_NAME", "NetFlow Administrator").strip();
        String adminEmail = System.getenv().getOrDefault("NETFLOW_ADMIN_EMAIL", "").strip();
        String adminPassword = System.getenv().getOrDefault("NETFLOW_ADMIN_PASSWORD", "");
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            throw new IllegalStateException("No administrator exists yet. Set NETFLOW_ADMIN_EMAIL and NETFLOW_ADMIN_PASSWORD (and optionally NETFLOW_ADMIN_NAME) before the first start.");
        }
        if (adminPassword.length() < 6) {
            throw new IllegalStateException("NETFLOW_ADMIN_PASSWORD must contain at least 6 characters.");
        }
        User admin = repo.insert(user(adminName, adminEmail, adminPassword, Role.ADMIN));

        device(repo, "Core-Router-01", DeviceType.ROUTER, "10.0.0.1", "Main Building", DeviceStatus.ONLINE, 42, 55, 4, 0.0);
        device(repo, "Core-Switch-01", DeviceType.SWITCH, "10.0.0.2", "Main Building", DeviceStatus.ONLINE, 35, 48, 3, 0.0);
        device(repo, "Firewall-01", DeviceType.FIREWALL, "10.0.0.254", "Data Center", DeviceStatus.ONLINE, 51, 62, 5, 0.1);
        device(repo, "AP-Library-01", DeviceType.ACCESS_POINT, "10.0.1.11", "Library", DeviceStatus.ONLINE, 28, 40, 12, 0.3);
        device(repo, "AP-Lab-02", DeviceType.ACCESS_POINT, "10.0.1.22", "Computer Lab", DeviceStatus.WARNING, 93, 81, 64, 2.4);
        device(repo, "Server-Auth-01", DeviceType.SERVER, "10.0.2.5", "Data Center", DeviceStatus.ONLINE, 47, 70, 6, 0.0);
        Device hostel = device(repo, "Switch-Hostel-01", DeviceType.SWITCH, "10.0.3.2", "Hostel Block A", DeviceStatus.OFFLINE, 0, 0, 0, 0.0);
        device(repo, "AP-Auditorium-01", DeviceType.ACCESS_POINT, "10.0.1.40", "Auditorium", DeviceStatus.ONLINE, 33, 44, 10, 0.2);
        Device lab2 = repo.findDeviceByIp("10.0.1.22").orElseThrow();
        // The computer that runs this backend: its own CPU, memory and traffic are measured for real.
        try {
            if (new LocalMetricsService().snapshot().get("ipAddresses") instanceof List<?> ips && !ips.isEmpty()) {
                device(repo, "This Computer (Backend Host)", DeviceType.SERVER, String.valueOf(ips.get(0)), "Local", DeviceStatus.ONLINE, 20, 40, 1, 0.0);
            }
        } catch (RuntimeException ignored) { }

        Resource lab = repo.insert(new Resource(0, "Computer Lab 1", "Lab", 40, "Block B"));
        repo.insert(new Resource(0, "Seminar Hall", "Hall", 120, "Main Building"));
        Resource aud = repo.insert(new Resource(0, "Main Auditorium", "Auditorium", 500, "Main Building"));
        repo.insert(new Resource(0, "Meeting Room A", "Meeting Room", 12, "Admin Block"));
        repo.insert(new Resource(0, "Meeting Room B", "Meeting Room", 8, "Admin Block"));

        LocalDate today = LocalDate.now();
        repo.insert(new Booking(0, lab.id(), admin.id(), today.plusDays(1), "09:00-11:00", "Programming practice", BookingStatus.PENDING));
        repo.insert(new Booking(0, aud.id(), admin.id(), today.plusDays(3), "14:00-16:00", "Guest lecture", BookingStatus.APPROVED));

        LocalDateTime now = LocalDateTime.now().withNano(0);
        repo.insert(new Incident(0, "Hostel Block A switch unreachable", Severity.HIGH, IncidentStatus.OPEN,
                hostel.id(), admin.id(), now.minusHours(5), null));
        repo.insert(new Incident(0, "High CPU on Lab access point", Severity.MEDIUM, IncidentStatus.IN_PROGRESS,
                lab2.id(), admin.id(), now.minusHours(2), null));
        TrafficService traffic = new TrafficService(repo);
        for (int i = 0; i < 5; i++) traffic.record();
        repo.notify("Switch-Hostel-01 went OFFLINE");
        repo.notify("AP-Lab-02 is in WARNING state (high CPU)");
    }

    private static User user(String name, String email, String password, Role role) {
        String salt = Security.newSalt();
        return new User(0, Validate.text(name, "Name", 60), Validate.email(email), salt, Security.hash(salt, password), role, true);
    }

    private static Device device(Repository repo, String name, DeviceType t, String ip, String loc, DeviceStatus s,
                                 int cpu, int mem, int lat, double loss) {
        return repo.insert(new Device(0, name, t, ip, loc, s, cpu, mem, lat, loss));
    }
}
