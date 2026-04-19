#!/bin/bash
# ============================================================
#  setup.sh — macOS/Linux Setup Script
#  Inventory Management System (Java + MySQL + JDBC)
#
#  This script will:
#   1. Download MySQL JDBC Connector JAR (if not present)
#   2. Run the SQL setup script to create the database
#   3. Compile all Java source files
#   4. Run the application
# ============================================================

echo ""
echo "  ===================================================="
echo "   Inventory Management System - Setup Script"
echo "  ===================================================="
echo ""

# --- Configuration ---
# Load from .env if present, otherwise prompt.
if [ -f ".env" ]; then
    set -a; . ./.env; set +a
fi
MYSQL_USER="${DB_USER:-root}"
DB_NAME="${DB_NAME:-inventory_db}"
if [ -z "$DB_PASSWORD" ]; then
    read -r -s -p "MySQL password for $MYSQL_USER: " DB_PASSWORD
    echo ""
fi
MYSQL_PASS="$DB_PASSWORD"
export DB_URL="${DB_URL:-jdbc:mysql://localhost:3306/$DB_NAME}"
export DB_USER="$MYSQL_USER"
export DB_PASSWORD

# --- Step 0: Check Java ---
echo "[1/4] Checking Java installation..."
if ! command -v javac &> /dev/null; then
    echo "[ERROR] javac not found. Please install JDK 8 or above."
    echo "        On macOS: brew install openjdk@11"
    echo "        On Ubuntu: sudo apt install openjdk-11-jdk"
    exit 1
fi
echo "[OK] Java compiler found: $(javac -version 2>&1)"

# --- Step 1: Download JDBC Driver ---
echo ""
echo "[2/4] Checking MySQL JDBC Driver..."
mkdir -p lib
if [ ! -f "lib/mysql-connector-j-8.3.0.jar" ]; then
    echo "Downloading MySQL Connector/J 8.3.0..."
    curl -L -o "lib/mysql-connector-j-8.3.0.jar" \
        "https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.3.0/mysql-connector-j-8.3.0.jar"
    if [ $? -ne 0 ]; then
        echo "[ERROR] Failed to download. Please download manually from:"
        echo "        https://dev.mysql.com/downloads/connector/j/"
        echo "        Place the JAR in the 'lib' folder."
        exit 1
    fi
    echo "[OK] JDBC Driver downloaded."
else
    echo "[OK] JDBC Driver already present."
fi

# --- Step 2: Setup Database ---
echo ""
echo "[3/4] Setting up MySQL database..."
mysql -u "$MYSQL_USER" -p"$MYSQL_PASS" < inventory_db.sql 2>/dev/null
if [ $? -ne 0 ]; then
    echo "[WARNING] Could not auto-run SQL script."
    echo "          Please run inventory_db.sql manually in MySQL Workbench."
    echo "          Make sure MySQL is running and credentials are correct."
else
    echo "[OK] Database created and sample data loaded."
fi

# --- Step 3: Compile ---
echo ""
echo "[4/4] Compiling Java source files..."
mkdir -p out
javac -cp "lib/mysql-connector-j-8.3.0.jar" -d out \
    model/Item.java \
    model/Product.java \
    model/Supplier.java \
    model/Inventory.java \
    util/DBConnection.java \
    dao/InventoryDAO.java \
    dao/InventoryDAOImpl.java \
    service/InventoryService.java \
    ui/ConsoleUI.java \
    ui/WebServer.java \
    Main.java

if [ $? -ne 0 ]; then
    echo "[ERROR] Compilation failed. Check the errors above."
    exit 1
fi
echo "[OK] Compilation successful!"

# --- Run ---
echo ""
echo "===================================================="
echo " Setup complete! Starting application..."
echo "===================================================="
echo ""
echo "  Web app will be available at http://localhost:8080"
echo "  Press Ctrl+C to stop the server."
echo ""
java -cp "out:lib/mysql-connector-j-8.3.0.jar" Main --web
