package com.netflow;

import java.time.LocalDate;
import java.util.List;

final class ResourceService {
    static final List<String> SLOTS = List.of("08:00 AM – 10:00 AM", "10:00 AM – 12:00 PM", "01:00 PM – 03:00 PM", "03:00 PM – 05:00 PM", "05:00 PM – 07:00 PM");
    private final Repository repo;

    ResourceService(Repository repo) { this.repo = repo; }

    Resource requireResource(int id) {
        return repo.findResource(id).orElseThrow(() -> new IllegalArgumentException("No resource with id " + id));
    }

    Booking requireBooking(int id) {
        return repo.findBooking(id).orElseThrow(() -> new IllegalArgumentException("No booking with id " + id));
    }

    List<Resource> allResources() { return repo.resources(); }

    Resource addResource(String name, String type, int capacity, String location) {
        if (capacity < 1) throw new IllegalArgumentException("Capacity must be at least 1");
        return repo.insert(new Resource(0, Validate.text(name, "Name", 60), Validate.text(type, "Type", 30),
                capacity, Validate.text(location, "Location", 60)));
    }

    void deleteResource(int id) {
        requireResource(id);
        if (repo.countActiveBookings(id) > 0) {
            throw new IllegalStateException("Resource has active bookings. Cancel them first.");
        }
        repo.deleteResource(id);
    }

    List<String> freeSlots(int resourceId, LocalDate date) {
        return SLOTS.stream().filter(s -> !repo.isSlotTaken(resourceId, date, s)).toList();
    }

    int activeBookingsOn(int resourceId, LocalDate date) { return repo.countActiveBookings(resourceId, date); }

    /** Admin/faculty bookings are approved immediately; student bookings wait for approval. */
    Booking book(int resourceId, User user, LocalDate date, String slot, String purpose) {
        requireResource(resourceId);
        if (date.isBefore(LocalDate.now())) throw new IllegalArgumentException("Date cannot be in the past");
        if (!SLOTS.contains(slot)) throw new IllegalArgumentException("Unknown time slot");
        if (repo.isSlotTaken(resourceId, date, slot)) throw new IllegalStateException("That slot is already booked");
        BookingStatus status = user.role() == Role.STUDENT ? BookingStatus.PENDING : BookingStatus.APPROVED;
        return repo.insert(new Booking(0, resourceId, user.id(), date, slot,
                Validate.text(purpose, "Purpose", 100), status));
    }

    Booking decide(int bookingId, boolean approve) {
        Booking b = requireBooking(bookingId);
        if (b.status() != BookingStatus.PENDING) throw new IllegalStateException("Only pending bookings can be decided");
        Booking updated = b.withStatus(approve ? BookingStatus.APPROVED : BookingStatus.REJECTED);
        repo.update(updated);
        return updated;
    }

    Booking cancel(int bookingId, User actor) {
        Booking b = requireBooking(bookingId);
        if (b.userId() != actor.id() && actor.role() != Role.ADMIN) {
            throw new IllegalStateException("You can only cancel your own bookings");
        }
        if (!b.active()) throw new IllegalStateException("Booking is already " + b.status());
        Booking updated = b.withStatus(BookingStatus.CANCELLED);
        repo.update(updated);
        return updated;
    }

    /** Two-dimensional array: rows = resources, columns = time slots. */
    String[][] availabilityGrid(LocalDate date) {
        List<Resource> all = repo.resources();
        String[][] grid = new String[all.size()][SLOTS.size() + 1];
        for (int row = 0; row < all.size(); row++) {
            grid[row][0] = all.get(row).name();
            for (int col = 0; col < SLOTS.size(); col++) {
                grid[row][col + 1] = repo.isSlotTaken(all.get(row).id(), date, SLOTS.get(col)) ? "BOOKED" : "free";
            }
        }
        return grid;
    }

    List<Booking> forUser(int userId) { return repo.bookingsForUser(userId); }

    List<Booking> allBookings() { return repo.bookings(); }

    List<Booking> pending() { return repo.bookingsByStatus(BookingStatus.PENDING); }
}
