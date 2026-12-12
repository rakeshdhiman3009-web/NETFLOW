package com.netflow;

import java.nio.file.Path;
import java.util.Arrays;

public class ResetAdminPassword {
    public static void main(String[] args) {
        String email = "admin1@gmail.com";
        String password = System.getenv("NETFLOW_RESET_PASSWORD");

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Set NETFLOW_RESET_PASSWORD first.");
        }

        Database db = Database.open(Path.of("netflow.properties"));
        Repository repo = new Repository(db);

        User user = repo.findUserByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Admin account not found."));

        if (user.role() != Role.ADMIN) {
            throw new IllegalStateException("This account is not an administrator.");
        }

        if (!user.active()) {
            throw new IllegalStateException("Admin account is disabled.");
        }

        int min = repo.settings().minPasswordLen();
        if (password.length() < min) {
            throw new IllegalArgumentException("Password must be at least " + min + " characters.");
        }

        String salt = Security.newSalt();
        String hash = Security.hash(salt, password);

        repo.update(user.withPassword(salt, hash));

        System.out.println("Admin password reset successfully!");
        System.out.println("Admin email: " + email);
    }
}
