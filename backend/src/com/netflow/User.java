package com.netflow;

record User(int id, String name, String email, String salt, String passwordHash, Role role, boolean active)
        implements Entity {
    User withName(String v) { return new User(id, v, email, salt, passwordHash, role, active); }
    User withRole(Role v) { return new User(id, name, email, salt, passwordHash, v, active); }
    User withActive(boolean v) { return new User(id, name, email, salt, passwordHash, role, v); }
    User withPassword(String newSalt, String hash) { return new User(id, name, email, newSalt, hash, role, active); }
}
