package com.netflow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.Optional;

final class DeviceService {
    private final Repository repo;

    DeviceService(Repository repo) { this.repo = repo; }

    List<Device> all() { return repo.devices(); }

    Optional<Device> find(int id) { return repo.findDevice(id); }

    Device require(int id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("No device with id " + id));
    }

    List<Device> search(String query, DeviceStatus status) { return repo.searchDevices(query, status); }

    Device add(String name, DeviceType type, String ip, String location) {
        String n = Validate.text(name, "Name", 60);
        String addr = Validate.ip(ip);
        String loc = Validate.text(location, "Location", 60);
        ensureUniqueIp(addr, -1);
        return repo.insert(new Device(0, n, type, addr, loc, DeviceStatus.ONLINE, 0, 0, 0, 0.0));
    }

    Device update(Device existing, String name, DeviceType type, String ip, String location, DeviceStatus status) {
        String n = Validate.text(name, "Name", 60);
        String addr = Validate.ip(ip);
        String loc = Validate.text(location, "Location", 60);
        ensureUniqueIp(addr, existing.id());
        Device updated = existing.withDetails(n, type, addr, loc, status);
        repo.update(updated);
        return updated;
    }

    void delete(int id) {
        require(id);
        repo.deleteDevice(id);
    }

    /** TreeMap keeps the keys sorted: number of devices per location. */
    Map<String, Integer> countByLocation() {
        Map<String, Integer> counts = new TreeMap<>();
        for (Device d : repo.devices()) counts.merge(d.location(), 1, Integer::sum);
        return counts;
    }

    /** Collections.sort uses Device.compareTo (Comparable): sorted by name. */
    List<Device> sortedByName() {
        List<Device> copy = new ArrayList<>(repo.devices());
        Collections.sort(copy);
        return copy;
    }

    /** Collections.max with a Comparator: the device with the highest CPU. */
    Optional<Device> busiest() {
        List<Device> all = repo.devices();
        return all.isEmpty() ? Optional.empty() : Optional.of(Collections.max(all, Comparator.comparingInt(Device::cpu)));
    }

    /** LinkedHashSet = no duplicates, keeps the order in which the types were first seen. */
    LinkedHashSet<DeviceType> typesInUse() {
        LinkedHashSet<DeviceType> set = new LinkedHashSet<>();
        for (Device d : repo.devices()) set.add(d.type());
        return set;
    }

    /** TreeSet = sorted set without duplicates. */
    TreeSet<String> locations() {
        TreeSet<String> set = new TreeSet<>();
        for (Device d : repo.devices()) set.add(d.location());
        return set;
    }

    private void ensureUniqueIp(String ip, int ignoreId) {
        if (repo.findDeviceByIp(ip).filter(d -> d.id() != ignoreId).isPresent()) {
            throw new IllegalArgumentException("Another device already uses IP " + ip);
        }
    }
}
