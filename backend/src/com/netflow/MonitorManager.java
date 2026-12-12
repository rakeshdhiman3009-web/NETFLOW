package com.netflow;

import java.util.ArrayList;
import java.util.List;

/**
 * Background monitoring with two threads:
 *   producer  - periodically performs real ICMP checks and records available measured host traffic
 *   consumer  - takes messages from the buffer and stores them as notifications
 * Shows: Runnable, Thread, start, sleep, interrupt, join, daemon, priority, volatile, synchronized, wait/notify.
 */
final class MonitorManager {
    /** Counters touched by both threads: every access is synchronized. */
    static final class Stats {
        private int produced;
        private int consumed;
        synchronized void produced() { produced++; }
        synchronized void consumed() { consumed++; }
        synchronized String text() { return "produced=" + produced + ", consumed=" + consumed; }
    }

    private final Repository repo;
    private final NetworkService network;
    private final TrafficService traffic;
    private final BoundedBuffer<String> buffer = new BoundedBuffer<>(10);
    private final Stats stats = new Stats();

    private Thread producer;
    private Thread consumer;
    private volatile boolean running;       // volatile: other threads always see the latest value
    private volatile String lastError = "";

    MonitorManager(Repository repo, NetworkService network, TrafficService traffic) {
        this.repo = repo;
        this.network = network;
        this.traffic = traffic;
    }

    synchronized void start(int intervalSeconds) {
        if (running) throw new IllegalStateException("Monitoring is already running");
        running = true;
        lastError = "";
        producer = new Thread(() -> produce(intervalSeconds), "telemetry-producer");
        consumer = new Thread(this::consume, "alert-consumer");
        producer.setDaemon(true);           // daemon threads do not keep the JVM alive
        consumer.setDaemon(true);
        producer.setPriority(Thread.NORM_PRIORITY);
        consumer.setPriority(Thread.NORM_PRIORITY + 1);
        producer.start();
        consumer.start();
    }

    synchronized void stop() {
        if (!running) return;
        running = false;
        producer.interrupt();               // wakes a sleeping/waiting thread with InterruptedException
        consumer.interrupt();
        try {
            producer.join(2000);            // wait for the threads to finish
            consumer.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    boolean isRunning() { return running; }

    String status() {
        if (producer == null) return "Monitoring has not been started.";
        return (running ? "RUNNING" : "STOPPED") + " | " + stats.text() + " | queued=" + buffer.size()
                + " | producer=" + producer.getState() + ", consumer=" + consumer.getState()
                + (lastError.isEmpty() ? "" : " | last error: " + lastError);
    }

    private void produce(int intervalSeconds) {
        try {
            while (running && !Thread.currentThread().isInterrupted()) {
                network.tick();
                traffic.record();
                stats.produced();
                Thread.sleep(intervalSeconds * 1000L);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            lastError = String.valueOf(e.getMessage());
            running = false;
        }
    }

    private void consume() {
        try {
            while (running || buffer.size() > 0) {
                String msg = buffer.take();
                repo.notify(msg);
                stats.consumed();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            lastError = String.valueOf(e.getMessage());
            running = false;
        }
    }
}
