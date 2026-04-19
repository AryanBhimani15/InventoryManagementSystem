package ui;

import model.Inventory;
import model.Product;
import model.Supplier;
import service.InventoryService;

import java.util.List;
import java.util.Scanner;

/**
 * ConsoleUI — Presentation Layer (User Interface).
 *
 * Provides a menu-driven console interface for the user.
 * Interacts only with InventoryService — never directly with DAO or DB.
 * This maintains a clean separation of concerns.
 */
public class ConsoleUI {

    private InventoryService service;
    private Scanner scanner;

    public ConsoleUI() {
        this.service = new InventoryService();
        this.scanner = new Scanner(System.in);
    }

    /**
     * Entry point for the UI — shows the main menu in a loop.
     */
    public void start() {
        printWelcomeBanner();
        int choice;

        do {
            printMainMenu();
            choice = readInt("Enter your choice: ");

            switch (choice) {
                case 1:
                    productMenu();
                    break;
                case 2:
                    supplierMenu();
                    break;
                case 3:
                    viewInventoryLog();
                    break;
                case 0:
                    System.out.println("\n  Thank you for using Inventory Management System. Goodbye!\n");
                    break;
                default:
                    System.out.println("  [!] Invalid choice. Please try again.");
                    break;
            }
        } while (choice != 0);
    }

    // =====================================================================
    //  MAIN MENU
    // =====================================================================

    private void printMainMenu() {
        System.out.println("\n+======================================+");
        System.out.println("|           MAIN MENU                  |");
        System.out.println("+======================================+");
        System.out.println("|  1. Product Management               |");
        System.out.println("|  2. Supplier Management              |");
        System.out.println("|  3. View Inventory Log               |");
        System.out.println("|  0. Exit                             |");
        System.out.println("+======================================+");
    }

    // =====================================================================
    //  PRODUCT MENU
    // =====================================================================

    private void productMenu() {
        int choice;
        do {
            System.out.println("\n+--------------------------------------+");
            System.out.println("|       PRODUCT MANAGEMENT             |");
            System.out.println("+--------------------------------------+");
            System.out.println("|  1. Add New Product                  |");
            System.out.println("|  2. View All Products                |");
            System.out.println("|  3. Search Product by ID             |");
            System.out.println("|  4. Search Product by Name           |");
            System.out.println("|  5. Update Product                   |");
            System.out.println("|  6. Delete Product                   |");
            System.out.println("|  0. Back to Main Menu                |");
            System.out.println("+--------------------------------------+");

            choice = readInt("Enter your choice: ");

            switch (choice) {
                case 1:  addProduct();        break;
                case 2:  viewAllProducts();   break;
                case 3:  searchProductById(); break;
                case 4:  searchProductByName(); break;
                case 5:  updateProduct();     break;
                case 6:  deleteProduct();     break;
                case 0:  System.out.println("  Returning to Main Menu..."); break;
                default: System.out.println("  [!] Invalid choice."); break;
            }
        } while (choice != 0);
    }

    private void addProduct() {
        System.out.println("\n  -- Add New Product --");

        // Show available suppliers so user picks a valid ID
        List<Supplier> suppliers = service.getAllSuppliers();
        if (suppliers.isEmpty()) {
            System.out.println("  [!] No suppliers found. Please add a supplier first.");
            return;
        }
        System.out.println("  Available Suppliers:");
        System.out.printf("    %-6s %-20s\n", "ID", "Name");
        System.out.println("    " + "-".repeat(26));
        for (Supplier s : suppliers) {
            System.out.printf("    %-6d %-20s\n", s.getId(), s.getName());
        }
        System.out.println();

        String name = readString("  Product Name      : ");
        double price = readDouble("  Price             : ");
        int quantity = readInt("  Initial Warehouse Qty : ");
        int supplierId = readInt("  Supplier ID       : ");

        // Validate supplier ID exists
        if (service.getSupplierById(supplierId) == null) {
            System.out.println("  [!] Supplier ID " + supplierId + " does not exist. Please choose from the list above.");
            return;
        }

        Product product = new Product(0, name, price, supplierId);

        if (service.addProduct(product, InventoryService.DEFAULT_WAREHOUSE_ID, quantity)) {
            System.out.println("  [OK] Product added successfully!");
        } else {
            System.out.println("  [FAIL] Failed to add product.");
        }
    }

    private void viewAllProducts() {
        List<Product> products = service.getAllProducts();

        if (products.isEmpty()) {
            System.out.println("\n  No products found.");
            return;
        }

        System.out.println("\n  -- All Products ---------------------------------------------------------");
        System.out.printf("  | %-5s | %-20s | %8s | %8s | %-6s |\n",
                "ID", "Name", "Price", "Qty", "Sup.ID");
        System.out.println("  +---------------------------------------------------------------+");

        // Iterate over ArrayList of Product objects — use of COLLECTIONS
        for (Product p : products) {
            System.out.print("  ");
            p.displayInfo(true); // Polymorphism: overloaded method
        }
        System.out.println("  +---------------------------------------------------------------+");
        System.out.println("  Total: " + products.size() + " product(s)");
    }

    private void searchProductById() {
        int id = readInt("  Enter Product ID: ");
        Product p = service.getProductById(id);
        if (p != null) {
            System.out.println();
            p.displayInfo(); // Polymorphism: overridden method from Item
        } else {
            System.out.println("  Product with ID " + id + " not found.");
        }
    }

    private void searchProductByName() {
        String name = readString("  Enter product name to search: ");
        List<Product> results = service.searchProductByName(name);

        if (results.isEmpty()) {
            System.out.println("  No products found matching '" + name + "'.");
        } else {
            System.out.printf("  Found %d result(s):\n\n", results.size());
            for (Product p : results) {
                p.displayInfo();
            }
        }
    }

    private void updateProduct() {
        int id = readInt("  Enter Product ID to update: ");
        Product existing = service.getProductById(id);

        if (existing == null) {
            System.out.println("  Product not found.");
            return;
        }

        System.out.println("  Current details:");
        existing.displayInfo();

        System.out.println("  Enter new details (leave blank to keep current):");

        String name = readString("  New Name [" + existing.getName() + "]: ");
        if (name.isEmpty()) name = existing.getName();

        String priceStr = readString("  New Price [" + existing.getPrice() + "]: ");
        double price = priceStr.isEmpty() ? existing.getPrice() : Double.parseDouble(priceStr);

        String supStr = readString("  New Supplier ID [" + existing.getSupplierId() + "]: ");
        int supId = supStr.isEmpty() ? existing.getSupplierId() : Integer.parseInt(supStr);

        Product updated = new Product(id, name, price, supId);

        if (service.updateProduct(updated)) {
            System.out.println("  [OK] Product updated successfully!");
        } else {
            System.out.println("  [FAIL] Failed to update product.");
        }
    }

    private void deleteProduct() {
        int id = readInt("  Enter Product ID to delete: ");
        String confirm = readString("  Are you sure? (yes/no): ");

        if (confirm.equalsIgnoreCase("yes")) {
            if (service.deleteProduct(id)) {
                System.out.println("  [OK] Product deleted successfully.");
            } else {
                System.out.println("  [FAIL] Product not found or could not be deleted.");
            }
        } else {
            System.out.println("  Deletion cancelled.");
        }
    }

    // =====================================================================
    //  SUPPLIER MENU
    // =====================================================================

    private void supplierMenu() {
        int choice;
        do {
            System.out.println("\n+--------------------------------------+");
            System.out.println("|       SUPPLIER MANAGEMENT            |");
            System.out.println("+--------------------------------------+");
            System.out.println("|  1. Add New Supplier                 |");
            System.out.println("|  2. View All Suppliers               |");
            System.out.println("|  3. Search Supplier by ID            |");
            System.out.println("|  4. Update Supplier                  |");
            System.out.println("|  5. Delete Supplier                  |");
            System.out.println("|  0. Back to Main Menu                |");
            System.out.println("+--------------------------------------+");

            choice = readInt("Enter your choice: ");

            switch (choice) {
                case 1:  addSupplier();        break;
                case 2:  viewAllSuppliers();   break;
                case 3:  searchSupplierById(); break;
                case 4:  updateSupplier();     break;
                case 5:  deleteSupplier();     break;
                case 0:  System.out.println("  Returning to Main Menu..."); break;
                default: System.out.println("  [!] Invalid choice."); break;
            }
        } while (choice != 0);
    }

    private void addSupplier() {
        System.out.println("\n  -- Add New Supplier --");
        String name    = readString("  Supplier Name : ");
        String contact = readString("  Contact No.   : ");
        String email   = readString("  Email         : ");

        Supplier supplier = new Supplier(0, name, contact, email);

        if (service.addSupplier(supplier)) {
            System.out.println("  [OK] Supplier added successfully!");
        } else {
            System.out.println("  [FAIL] Failed to add supplier.");
        }
    }

    private void viewAllSuppliers() {
        List<Supplier> suppliers = service.getAllSuppliers();

        if (suppliers.isEmpty()) {
            System.out.println("\n  No suppliers found.");
            return;
        }

        System.out.println("\n  -- All Suppliers --------------------------------------------------------");
        System.out.printf("  | %-5s | %-20s | %-15s | %-25s |\n",
                "ID", "Name", "Contact", "Email");
        System.out.println("  +-----------------------------------------------------------------------+");

        for (Supplier s : suppliers) {
            System.out.print("  ");
            s.displayInfo(true); // Polymorphism: overloaded method
        }
        System.out.println("  +-----------------------------------------------------------------------+");
        System.out.println("  Total: " + suppliers.size() + " supplier(s)");
    }

    private void searchSupplierById() {
        int id = readInt("  Enter Supplier ID: ");
        Supplier s = service.getSupplierById(id);
        if (s != null) {
            System.out.println();
            s.displayInfo(); // Polymorphism: overridden abstract method
        } else {
            System.out.println("  Supplier with ID " + id + " not found.");
        }
    }

    private void updateSupplier() {
        int id = readInt("  Enter Supplier ID to update: ");
        Supplier existing = service.getSupplierById(id);

        if (existing == null) {
            System.out.println("  Supplier not found.");
            return;
        }

        existing.displayInfo();

        String name = readString("  New Name [" + existing.getName() + "]: ");
        if (name.isEmpty()) name = existing.getName();

        String contact = readString("  New Contact [" + existing.getContact() + "]: ");
        if (contact.isEmpty()) contact = existing.getContact();

        String email = readString("  New Email [" + existing.getEmail() + "]: ");
        if (email.isEmpty()) email = existing.getEmail();

        Supplier updated = new Supplier(id, name, contact, email);

        if (service.updateSupplier(updated)) {
            System.out.println("  [OK] Supplier updated successfully!");
        } else {
            System.out.println("  [FAIL] Failed to update supplier.");
        }
    }

    private void deleteSupplier() {
        int id = readInt("  Enter Supplier ID to delete: ");
        String confirm = readString("  Are you sure? (yes/no): ");

        if (confirm.equalsIgnoreCase("yes")) {
            if (service.deleteSupplier(id)) {
                System.out.println("  [OK] Supplier deleted.");
            } else {
                System.out.println("  [FAIL] Could not delete supplier.");
            }
        } else {
            System.out.println("  Deletion cancelled.");
        }
    }

    // =====================================================================
    //  INVENTORY LOG
    // =====================================================================

    private void viewInventoryLog() {
        List<Inventory> inventoryList = service.getAllInventory();

        if (inventoryList.isEmpty()) {
            System.out.println("\n  No inventory records found.");
            return;
        }

        System.out.println("\n  -- Inventory Log --------------------------------------------------------");
        System.out.printf("  | %-12s | %-12s | %-25s |\n",
                "Inv. ID", "Product ID", "Last Updated");
        System.out.println("  +---------------------------------------------------------+");

        for (Inventory inv : inventoryList) {
            System.out.print("  ");
            inv.displayInfo();
        }
        System.out.println("  +---------------------------------------------------------+");
        System.out.println("  Total entries: " + inventoryList.size());
    }

    // =====================================================================
    //  UTILITY / INPUT HELPERS
    // =====================================================================

    private int readInt(String prompt) {
        while (true) {
            try {
                System.out.print(prompt);
                return Integer.parseInt(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("  [!] Please enter a valid integer.");
            }
        }
    }

    private double readDouble(String prompt) {
        while (true) {
            try {
                System.out.print(prompt);
                return Double.parseDouble(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("  [!] Please enter a valid number.");
            }
        }
    }

    private String readString(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private void printWelcomeBanner() {
        System.out.println();
        System.out.println("  +==================================================+");
        System.out.println("  |     INVENTORY MANAGEMENT SYSTEM  v1.0            |");
        System.out.println("  |     Built with Java + MySQL (JDBC)               |");
        System.out.println("  +==================================================+");
        System.out.println("  Welcome! Please choose an option from the menu.");
    }
}
