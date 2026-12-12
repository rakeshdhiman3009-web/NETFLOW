# NetFlow Java REST backend

This is the Java backend for the NetFlow React application. It uses Java 17+, the JDK built-in HTTP server, JDBC, and MySQL Connector/J. No JavaScript/Node backend is used.

## Start

1. Start MySQL Server.
2. Open PowerShell in this folder.
3. Set your database credentials and start the server:

```powershell
$env:NETFLOW_DB_USER = "root"
$env:NETFLOW_DB_PASSWORD = "YOUR_MYSQL_PASSWORD"
$env:NETFLOW_ADMIN_NAME = "Your Name"
$env:NETFLOW_ADMIN_EMAIL = "your-admin@email.com"
$env:NETFLOW_ADMIN_PASSWORD = "ChooseAStrongPassword"
.\run.bat
```

The backend creates the `netflow_backend` database/tables and seeds initial network data when the users table is empty. On the first run, it creates the first Administrator account from the bootstrap environment variables below. It listens on `http://localhost:8080/api`.

The credentials can alternatively be placed in a local `netflow.properties` copied from `netflow.properties.example`. Do not share or commit that file.

## First administrator and user management

There are no built-in demo credentials. On a brand-new database, set `NETFLOW_ADMIN_NAME`, `NETFLOW_ADMIN_EMAIL`, and `NETFLOW_ADMIN_PASSWORD` before the first backend start. That account is created with the Administrator role. Keep these values private.

After signing in, open **Users → Add User**. An administrator can create Student, Faculty, or Administrator accounts by entering the user's name, email, role, and initial password. The new Administrator can then sign in on the normal login page with that email and password. Only an existing Administrator can call the user-creation API; public signup always creates Student accounts.

If you already ran an older version that populated the database with demo users, those existing database rows are not automatically deleted or overwritten. To start clean, back up any data you need and recreate the `netflow_backend` database, then run the backend with your bootstrap administrator environment variables set.

See the root `README.md` for full-stack setup and the REST endpoint list.

## Actual telemetry scope

- `GET /api/monitoring/local` (staff roles): returns real CPU, memory, active IPv4 addresses, and Windows adapter download/upload rates when available.
- `POST /api/monitoring/ping` (staff roles, JSON `{ "ip": "192.168.1.1" }`): sends four real OS ping probes and returns packet loss and average latency.
- `POST /api/monitoring/refresh` (staff roles): performs real reachability checks for registered devices. It no longer randomizes their online/offline state or invents CPU/memory/latency values.
- `POST /api/monitoring/traffic/record`: saves a measured local-host traffic sample only if a registered device matches one of the backend host's active IPv4 addresses and Windows adapter counters are available.

Windows network rates need at least two samples. Ping can be blocked by hotspot/client isolation or device firewalls. SNMP polling and remote-device CPU/RAM collection are not included in this build.
