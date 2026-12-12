package com.netflow;

import java.util.List;

final class UserService {
    private final Repository repo;
    private final AuthService auth;

    UserService(Repository repo, AuthService auth) { this.repo = repo; this.auth = auth; }

    List<User> all() { return repo.users(); }

    User require(int id) {
        return repo.findUser(id).orElseThrow(() -> new IllegalArgumentException("No user with id " + id));
    }

    User add(String name, String email, String password, Role role) { return auth.signup(name, email, password, role); }

    User rename(User u, String name) {
        User updated = u.withName(Validate.text(name, "Name", 60));
        repo.update(updated);
        return updated;
    }

    User setRole(int id, Role role) {
        User u = require(id);
        if (u.role() == Role.ADMIN && role != Role.ADMIN) ensureAnotherAdmin(u);
        User updated = u.withRole(role);
        repo.update(updated);
        return updated;
    }

    User setActive(int id, boolean active, User actor) {
        User u = require(id);
        if (!active) {
            if (u.id() == actor.id()) throw new IllegalStateException("You cannot disable your own account");
            if (u.role() == Role.ADMIN) ensureAnotherAdmin(u);
        }
        User updated = u.withActive(active);
        repo.update(updated);
        return updated;
    }

    void resetPassword(int id, String newPassword) { auth.setPassword(require(id), newPassword); }

    void delete(int id, User actor) {
        User u = require(id);
        if (u.id() == actor.id()) throw new IllegalStateException("You cannot delete your own account");
        if (u.role() == Role.ADMIN) ensureAnotherAdmin(u);
        repo.deleteUser(id);
    }

    private void ensureAnotherAdmin(User target) {
        if (!repo.hasOtherActiveAdmin(target.id())) {
            throw new IllegalStateException("There must be at least one active administrator");
        }
    }
}
