package com.netflow;

import java.time.LocalDateTime;

/** One traffic measurement of a device: megabits per second received and sent. */
record TrafficSample(int id, int deviceId, double mbpsIn, double mbpsOut, LocalDateTime sampledAt) implements Entity {
    double total() { return mbpsIn + mbpsOut; }
}
