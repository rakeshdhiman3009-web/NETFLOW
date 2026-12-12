package com.netflow;

import java.util.LinkedList;
import java.util.Queue;

/**
 * Thread-safe bounded queue built with synchronized + wait()/notifyAll() (the classic producer-consumer buffer).
 * put() waits while the buffer is full; take() waits while it is empty.
 */
final class BoundedBuffer<T> {
    private final Queue<T> queue = new LinkedList<>();
    private final int capacity;

    BoundedBuffer(int capacity) { this.capacity = capacity; }

    synchronized void put(T item) throws InterruptedException {
        while (queue.size() == capacity) {
            wait();                       // releases the lock and sleeps until notified
        }
        queue.add(item);
        notifyAll();                      // wake up waiting consumers
    }

    synchronized T take() throws InterruptedException {
        while (queue.isEmpty()) {
            wait();
        }
        T item = queue.remove();
        notifyAll();                      // wake up waiting producers
        return item;
    }

    synchronized int size() { return queue.size(); }
}
