package com.netflow;

import java.util.Optional;

final class AuthService {
    private final Repository repo;

    AuthService(Repository repo) { this.repo = repo; }

    /** Returns the user on success, empty on bad credentials. Throws if the account is disabled. */
    Optional<User> login(String email, String password) {
        String mail = email == null ? "" : email.strip().toLowerCase();
        Optional<User> found = repo.findUserByEmail(mail)
                .filter(u -> Security.matches(u.salt(), password, u.passwordHash()));
        if (found.isPresent() && !found.get().active()) {
            throw new IllegalStateException("This account has been disabled. Contact an administrator.");
        }
        return found;
    }

    User signup(String name, String email, String password, Role role) {
        String cleanName = Validate.text(name, "Name", 60);
        String mail = Validate.email(email);
        checkPassword(password);
        if (repo.findUserByEmail(mail).isPresent()) {
            throw new IllegalArgumentException("An account with this email already exists");
        }
        String salt = Security.newSalt();
        return repo.insert(new User(0, cleanName, mail, salt, Security.hash(salt, password), role, true));
    }

    void checkPassword(String password) {
        int min = repo.settings().minPasswordLen();
        if (password == null || password.length() < min) {
            throw new IllegalArgumentException("Password must be at least " + min + " characters");
        }
    }

    void changePassword(User user, String oldPassword, String newPassword) {
        if (!Security.matches(user.salt(), oldPassword, user.passwordHash())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        setPassword(user, newPassword);
    }

    void setPassword(User user, String newPassword) {
        checkPassword(newPassword);
        String salt = Security.newSalt();
        repo.update(user.withPassword(salt, Security.hash(salt, newPassword)));
    }
}
