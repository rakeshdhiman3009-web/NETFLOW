package com.netflow;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Properties;

/**
 * JDBC connection settings and the table definitions.
 *
 * Flow:  Java code -> java.sql API -> driver .jar (in lib/) -> database.
 * Settings are read from netflow.properties (created on first run, MySQL by default).
 */
final class Database {
    private final String driver;
    private final String url;
    private final String user;
    private final String password;

    private Database(Properties p) {
        this.driver = p.getProperty("db.driver", "com.mysql.cj.jdbc.Driver").strip();
        this.url = p.getProperty("db.url", "jdbc:mysql://localhost:3306/netflow_backend?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true").strip();
        this.user = System.getenv().getOrDefault("NETFLOW_DB_USER", p.getProperty("db.user", "root")).strip();
        this.password = System.getenv().getOrDefault("NETFLOW_DB_PASSWORD", p.getProperty("db.password", ""));
    }

    /** Reads (or creates) the properties file, loads the JDBC driver class and creates the tables. */
    static Database open(Path propsFile) {
        if (!Files.exists(propsFile)) {
            writeDefaultProperties(propsFile);
            System.out.println("Created " + propsFile + " (SQLite by default). Edit it to use MySQL.");
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(propsFile)) {
            p.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + propsFile + ": " + e.getMessage(), e);
        }
        Database db = new Database(p);
        db.loadDriver();
        db.createTables();
        return db;
    }

    /** Step 1 of JDBC: load the driver class from the jar. */
    private void loadDriver() {
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("JDBC driver '" + driver + "' was not found.\n"
                    + "Put the MySQL Connector/J driver .jar in the lib folder\n"
                    + "and make sure db.driver / db.url in netflow.properties match that database.");
        }
    }

    /** Step 2 of JDBC: open a connection with DriverManager. Callers close it (try-with-resources). */
    Connection connect() throws SQLException {
        if (isSqlite()) {
            Path dbFile = Path.of(url.substring("jdbc:sqlite:".length()));
            Path parent = dbFile.toAbsolutePath().getParent();
            try {
                if (parent != null) Files.createDirectories(parent);
            } catch (IOException e) {
                throw new SQLException("Cannot create folder " + parent + ": " + e.getMessage(), e);
            }
        }
        return user.isEmpty() ? DriverManager.getConnection(url) : DriverManager.getConnection(url, user, password);
    }

    boolean isSqlite() { return url.startsWith("jdbc:sqlite:"); }

    String describe() { return isSqlite() ? "SQLite (" + url.substring("jdbc:sqlite:".length()) + ")" : "MySQL/other (" + url.split("\\?")[0] + ")"; }

    private void createTables() {
        try (Connection con = connect(); Statement st = con.createStatement()) {
            for (String ddl : ddl(isSqlite())) st.executeUpdate(ddl);
            // Upgrade an older database in place. Each statement is skipped quietly when it is not needed.
            for (String alter : upgrades(isSqlite())) {
                try { st.executeUpdate(alter); } catch (SQLException ignored) { }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot connect or create tables: " + e.getMessage()
                    + "\nCheck db.url, db.user and db.password in netflow.properties.", e);
        }
    }

    /** CREATE TABLE statements. Only the auto-increment keyword differs between SQLite and MySQL. */
    static List<String> ddl(boolean sqlite) {
        String pk = sqlite ? "INTEGER PRIMARY KEY AUTOINCREMENT" : "INT PRIMARY KEY AUTO_INCREMENT";
        return List.of(
            "CREATE TABLE IF NOT EXISTS users (id " + pk + ", name VARCHAR(60) NOT NULL, email VARCHAR(100) NOT NULL UNIQUE,"
                + " salt VARCHAR(64) NOT NULL, password_hash VARCHAR(128) NOT NULL, role VARCHAR(20) NOT NULL, active INT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS devices (id " + pk + ", name VARCHAR(60) NOT NULL, type VARCHAR(20) NOT NULL,"
                + " ip VARCHAR(45) NOT NULL UNIQUE, location VARCHAR(60) NOT NULL, status VARCHAR(20) NOT NULL,"
                + " cpu INT NOT NULL, mem INT NOT NULL, latency_ms INT NOT NULL, packet_loss DOUBLE NOT NULL)",
            "CREATE TABLE IF NOT EXISTS resources (id " + pk + ", name VARCHAR(60) NOT NULL, type VARCHAR(30) NOT NULL,"
                + " capacity INT NOT NULL, location VARCHAR(60) NOT NULL)",
            "CREATE TABLE IF NOT EXISTS bookings (id " + pk + ", resource_id INT NOT NULL, user_id INT NOT NULL,"
                + " booking_date VARCHAR(10) NOT NULL, slot VARCHAR(30) NOT NULL, purpose VARCHAR(100) NOT NULL,"
                + " status VARCHAR(20) NOT NULL, FOREIGN KEY (resource_id) REFERENCES resources(id))",
            "CREATE TABLE IF NOT EXISTS incidents (id " + pk + ", title VARCHAR(100) NOT NULL, severity VARCHAR(20) NOT NULL,"
                + " status VARCHAR(20) NOT NULL, device_id INT NULL, reported_by INT NOT NULL,"
                + " created_at VARCHAR(30) NOT NULL, resolved_at VARCHAR(30) NULL,"
                + " FOREIGN KEY (device_id) REFERENCES devices(id))",
            "CREATE TABLE IF NOT EXISTS traffic_samples (id " + pk + ", device_id INT NOT NULL, mbps_in DOUBLE NOT NULL,"
                + " mbps_out DOUBLE NOT NULL, sampled_at VARCHAR(30) NOT NULL, FOREIGN KEY (device_id) REFERENCES devices(id))",
            "CREATE TABLE IF NOT EXISTS notifications (id " + pk + ", message VARCHAR(255) NOT NULL, created_at VARCHAR(30) NOT NULL,"
                + " is_read INT NOT NULL DEFAULT 0)",
            "CREATE TABLE IF NOT EXISTS settings (id INT PRIMARY KEY, refresh_seconds INT NOT NULL, notify_offline INT NOT NULL,"
                + " notify_critical INT NOT NULL, min_password_len INT NOT NULL)"
        );
    }

    /** Changes for databases created by an older version (safe to run on every start). */
    static List<String> upgrades(boolean sqlite) {
        List<String> list = new java.util.ArrayList<>();
        list.add("ALTER TABLE notifications ADD COLUMN is_read INT NOT NULL DEFAULT 0");
        if (!sqlite) list.add("ALTER TABLE bookings MODIFY slot VARCHAR(30) NOT NULL");
        return list;
    }

    private static void writeDefaultProperties(Path file) {
        String text = """
                # NetFlow MySQL database settings. Set NETFLOW_DB_PASSWORD in your environment.
                db.driver=com.mysql.cj.jdbc.Driver
                db.url=jdbc:mysql://localhost:3306/netflow_backend?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true
                db.user=root
                db.password=
                """;
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create " + file + ": " + e.getMessage(), e);
        }
    }
}
