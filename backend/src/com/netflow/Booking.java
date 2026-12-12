package com.netflow;

import java.time.LocalDate;

record Booking(int id, int resourceId, int userId, LocalDate date, String slot, String purpose,
               BookingStatus status) implements Entity {
    Booking withStatus(BookingStatus s) { return new Booking(id, resourceId, userId, date, slot, purpose, s); }
    boolean active() { return status == BookingStatus.PENDING || status == BookingStatus.APPROVED; }
}
