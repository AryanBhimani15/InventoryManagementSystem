# Stockware — Inventory Management System

A multi-location inventory management system built in **Java 8+** with **MySQL/JDBC**, featuring three UIs layered over a single service/DAO core: a menu-driven console, a Swing desktop GUI, and a modern web app served by an embedded HTTP server with a REST API.

---

## Features

- **Multi-location stock tracking** — products live in a catalog; quantities are tracked per *(product, location)* pair, so the same SKU can have independent stock counts across warehouses and stores.
- **Stock transfers** between locations with automatic audit logging.
- **Role-based auth** (admin / worker) with SHA-256 password hashing and bearer-token sessions for the web API.
- **Three UIs, one backend**:
  - Console (default)
  - Swing GUI (`--gui`)
  - Web app with REST API (`--web`) — runs on `http://localhost:8080`
- **Seeded defaults** on first run: `admin / admin123`, `worker / worker123`. **Change these before exposing the app.**

---

## Architecture

```
┌─────────────┐   ┌─────────────┐   ┌─────────────┐
│  ConsoleUI  │   │ InventoryGUI│   │  WebServer  │
└──────┬──────┘   └──────┬──────┘   └──────┬──────┘
       └─────────────────┼─────────────────┘
                         ▼
                ┌────────────────┐
                │InventoryService│  ← validation, auth, stock rules
                └────────┬───────┘
                         ▼
                ┌────────────────┐
                │InventoryDAOImpl│  ← JDBC / MySQL
                └────────┬───────┘
                         ▼
                ┌────────────────┐
                │  DBConnection  │  ← env-var driven
                └────────────────┘
```

### Layout

```
InventoryManagementSystem/
├── Main.java                 Entry point — picks UI via CLI flag
├── model/                    Domain objects (Product, Supplier, Location, Stock, User, ...)
├── dao/                      Data Access Layer
│   ├── InventoryDAO.java     Interface
│   └── InventoryDAOImpl.java JDBC implementation
├── service/                  Business-logic layer
│   └── InventoryService.java
├── ui/
│   ├── ConsoleUI.java        Menu-driven CLI
│   ├── InventoryGUI.java     Swing desktop UI
│   └── WebServer.java        Embedded HTTP server + REST API
├── web/                      Static assets served by WebServer
│   ├── index.html            Marketing landing page
│   ├── login.html            Login screen
│   └── app.html              Single-page app (vanilla JS)
├── util/
│   └── DBConnection.java     JDBC connection (reads DB_* env vars)
├── inventory_db.sql          Schema + seed data
├── setup.sh / setup.bat      One-shot install + run scripts
└── .env.example              Template for local DB credentials
```

---

## Setup

### 1. Prerequisites

- **Java 8+** (`javac -version`)
- **MySQL 8+** running locally on `localhost:3306`

### 2. Configure credentials

```bash
cp .env.example .env
# Edit .env with your MySQL password
```

### 3. Run the setup script

**macOS / Linux:**
```bash
./setup.sh
```

**Windows:**
```cmd
setup.bat
```

This will:
1. Download the MySQL JDBC driver (`mysql-connector-j-8.3.0.jar`) into `lib/`
2. Create the `inventory_db` schema and seed sample data
3. Compile all `.java` files into `out/`
4. Launch the web app on `http://localhost:8080`

### 4. Log in

Open [http://localhost:8080](http://localhost:8080) and sign in with the seeded admin account:

- **Username:** `admin`
- **Password:** `admin123`

Change this password from the Users panel before using the app for anything real.

---

## Running modes

After the initial setup, you can launch any of the three UIs directly:

```bash
# Web (default for setup.sh) — REST API + SPA at http://localhost:8080
java -cp "out:lib/mysql-connector-j-8.3.0.jar" Main --web

# Swing GUI
java -cp "out:lib/mysql-connector-j-8.3.0.jar" Main --gui

# Console (no flag)
java -cp "out:lib/mysql-connector-j-8.3.0.jar" Main
```

On Windows, replace the `:` in the classpath with `;`.

---

## REST API (quick reference)

All non-login endpoints require `Authorization: Bearer <token>`, where `<token>` comes from `/api/login`.

| Method | Path                   | Purpose                              |
|-------:|------------------------|--------------------------------------|
| POST   | `/api/login`           | Exchange username/password for token |
| GET    | `/api/products`        | List products with total stock       |
| POST   | `/api/products`        | Create product (admin)               |
| GET    | `/api/locations`       | List warehouses + stores             |
| POST   | `/api/locations`       | Create location (admin)              |
| GET    | `/api/stock`           | Per-location stock rows              |
| POST   | `/api/stock`           | Set stock at a (product, location)   |
| POST   | `/api/stock/transfer`  | Move stock between locations         |
| GET    | `/api/suppliers`       | List suppliers                       |
| GET    | `/api/inventory`       | Audit log of stock changes           |
| GET    | `/api/users`           | List users (admin)                   |

---

## Configuration

All DB config is read from environment variables. The setup scripts load them from `.env`, but you can also export them yourself:

| Variable      | Default                                        |
|---------------|------------------------------------------------|
| `DB_URL`      | `jdbc:mysql://localhost:3306/inventory_db`     |
| `DB_USER`     | `root`                                         |
| `DB_PASSWORD` | *(required)*                                   |

---

## Notes

- **Password storage**: user passwords are hashed with SHA-256 before being stored. This is sufficient for the scope of this project but is **not** production-grade — a real deployment should use bcrypt/argon2 with per-user salts.
- **Default warehouse**: location ID `1` is treated as the fallback warehouse for legacy code paths and cannot be deleted.
- **Session tokens**: web bearer tokens are in-memory only; restarting the server invalidates all sessions.
