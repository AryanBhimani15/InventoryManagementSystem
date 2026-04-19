@echo off
REM ============================================================
REM  setup.bat — Windows Setup Script
REM  Inventory Management System (Java + MySQL + JDBC)
REM
REM  This script will:
REM   1. Download MySQL JDBC Connector JAR (if not present)
REM   2. Run the SQL setup script to create the database
REM   3. Compile all Java source files
REM   4. Run the application
REM ============================================================

echo.
echo  ====================================================
echo   Inventory Management System - Setup Script
echo  ====================================================
echo.

REM --- Configuration ---
REM Load from .env if present, otherwise prompt.
if exist .env (
    for /f "usebackq tokens=1,2 delims==" %%a in (".env") do set %%a=%%b
)
if "%DB_USER%"==""     set DB_USER=root
if "%DB_NAME%"==""     set DB_NAME=inventory_db
if "%DB_URL%"==""      set DB_URL=jdbc:mysql://localhost:3306/%DB_NAME%
if "%DB_PASSWORD%"=="" set /p DB_PASSWORD=MySQL password for %DB_USER%:
set MYSQL_USER=%DB_USER%
set MYSQL_PASS=%DB_PASSWORD%

REM --- Step 0: Check Java ---
echo [1/4] Checking Java installation...
javac -version >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] javac not found. Please install JDK 8 or above.
    echo         Download from: https://www.oracle.com/java/technologies/downloads/
    pause
    exit /b 1
)
echo [OK] Java compiler found.

REM --- Step 1: Download JDBC Driver ---
echo.
echo [2/4] Checking MySQL JDBC Driver...
if not exist "lib" mkdir lib
if not exist "lib\mysql-connector-j-8.3.0.jar" (
    echo Downloading MySQL Connector/J 8.3.0...
    powershell -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.3.0/mysql-connector-j-8.3.0.jar' -OutFile 'lib\mysql-connector-j-8.3.0.jar'"
    if %ERRORLEVEL% NEQ 0 (
        echo [ERROR] Failed to download. Please download manually from:
        echo         https://dev.mysql.com/downloads/connector/j/
        echo         Place the JAR in the 'lib' folder.
        pause
        exit /b 1
    )
    echo [OK] JDBC Driver downloaded.
) else (
    echo [OK] JDBC Driver already present.
)

REM --- Step 2: Setup Database ---
echo.
echo [3/4] Setting up MySQL database...
mysql -u %MYSQL_USER% -p%MYSQL_PASS% < inventory_db.sql 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo [WARNING] Could not auto-run SQL script.
    echo          Please run inventory_db.sql manually in MySQL Workbench.
    echo          Make sure MySQL is running and credentials are correct.
) else (
    echo [OK] Database created and sample data loaded.
)

REM --- Step 3: Compile ---
echo.
echo [4/4] Compiling Java source files...
if not exist "out" mkdir out
javac -cp "lib\mysql-connector-j-8.3.0.jar" -d out model\Item.java model\Product.java model\Supplier.java model\Inventory.java util\DBConnection.java dao\InventoryDAO.java dao\InventoryDAOImpl.java service\InventoryService.java ui\ConsoleUI.java Main.java
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Compilation failed. Check the errors above.
    pause
    exit /b 1
)
echo [OK] Compilation successful!

REM --- Run ---
echo.
echo ====================================================
echo  Setup complete! Starting application...
echo ====================================================
echo.
java -cp "out;lib\mysql-connector-j-8.3.0.jar" Main

pause
