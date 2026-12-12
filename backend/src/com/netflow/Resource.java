package com.netflow;

record Resource(int id, String name, String type, int capacity, String location) implements Entity { }
