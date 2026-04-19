-- ============================================================
--  inventory_db.sql
--  MySQL Setup Script for Inventory Management System
--  Run this script before launching the Java application.
-- ============================================================

-- Step 1: Create and select the database
CREATE DATABASE IF NOT EXISTS inventory_db;
USE inventory_db;

-- ============================================================
--  TABLE: Suppliers
--  Must be created BEFORE Products (foreign key dependency)
-- ============================================================
CREATE TABLE IF NOT EXISTS Suppliers (
    supplier_id  INT          AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(100) NOT NULL,
    contact      VARCHAR(20),
    email        VARCHAR(100)
);

-- ============================================================
--  TABLE: Products
--  References Suppliers via supplier_id (Foreign Key)
-- ============================================================
CREATE TABLE IF NOT EXISTS Products (
    product_id  INT            AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100)   NOT NULL,
    price       DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    quantity    INT            NOT NULL DEFAULT 0,
    supplier_id INT,
    CONSTRAINT fk_supplier
        FOREIGN KEY (supplier_id)
        REFERENCES Suppliers(supplier_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE
);

-- ============================================================
--  TABLE: Inventory
--  Tracks every time a product's stock is added or modified.
--  References Products via product_id (Foreign Key)
-- ============================================================
CREATE TABLE IF NOT EXISTS Inventory (
    inventory_id  INT       AUTO_INCREMENT PRIMARY KEY,
    product_id    INT       NOT NULL,
    last_updated  DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_product
        FOREIGN KEY (product_id)
        REFERENCES Products(product_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE
);

-- ============================================================
--  TABLE: Users
--  Holds login accounts with role-based access (admin / worker)
--  password_hash stores SHA-256(password) as lowercase hex (64 chars)
-- ============================================================
CREATE TABLE IF NOT EXISTS Users (
    user_id        INT          AUTO_INCREMENT PRIMARY KEY,
    username       VARCHAR(40)  NOT NULL UNIQUE,
    password_hash  CHAR(64)     NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    role           ENUM('admin','worker') NOT NULL DEFAULT 'worker',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
--  SAMPLE DATA: Suppliers
-- ============================================================
INSERT INTO Suppliers (name, contact, email) VALUES
    ('TechSource India',  '9876543210', 'techsource@example.com'),
    ('GlobalParts Ltd',   '9123456789', 'globalparts@example.com'),
    ('QuickSupply Co.',   '9988776655', 'quicksupply@example.com');

-- ============================================================
--  SAMPLE DATA: Products
-- ============================================================
INSERT INTO Products (name, price, quantity, supplier_id) VALUES
    ('USB-C Cable 2m',         249.00,  120, 1),
    ('Wireless Mouse',         799.00,   85, 1),
    ('Mechanical Keyboard',   2499.00,   40, 2),
    ('HDMI Cable 1.5m',        399.00,   60, 2),
    ('Laptop Stand',          1299.00,   30, 3),
    ('Webcam 1080p',          1899.00,   25, 3),
    ('Portable SSD 512GB',    4299.00,   15, 1),
    ('LED Desk Lamp',          599.00,   50, 3);

-- ============================================================
--  SAMPLE DATA: Inventory Log
--  Logs initial stock entries for each product
-- ============================================================
INSERT INTO Inventory (product_id, last_updated) VALUES
    (1, NOW()),
    (2, NOW()),
    (3, NOW()),
    (4, NOW()),
    (5, NOW()),
    (6, NOW()),
    (7, NOW()),
    (8, NOW());

-- ============================================================
--  SAMPLE DATA: Users
--  Default accounts — username / password
--    admin  / admin123   (full access)
--    worker / worker123  (restocking only)
--  Password hashes are SHA-256(password) in lowercase hex.
-- ============================================================
INSERT INTO Users (username, password_hash, full_name, role) VALUES
    ('admin',
     '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9',
     'Site Administrator',
     'admin'),
    ('worker',
     '312bba6ac1c4274943d7d3c1f346e8e27310c731e407ce5592d82f0d101fbff1',
     'Floor Worker',
     'worker');

-- ============================================================
--  VERIFICATION QUERIES (Optional — run to confirm setup)
-- ============================================================
-- SELECT * FROM Suppliers;
-- SELECT * FROM Products;
-- SELECT * FROM Inventory;

-- Join query to view product with supplier name:
-- SELECT p.product_id, p.name AS Product, p.price, p.quantity,
--        s.name AS Supplier
-- FROM Products p
-- JOIN Suppliers s ON p.supplier_id = s.supplier_id;

SELECT 'Database setup complete!' AS Status;
