package ui;

import model.Inventory;
import model.Product;
import model.Supplier;
import service.InventoryService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * InventoryGUI — Swing GUI Presentation Layer.
 *
 * Provides a tabbed window interface for managing Products, Suppliers,
 * and viewing the Inventory Log. All data operations are delegated to
 * InventoryService — no direct DAO or DB calls from this class.
 */
public class InventoryGUI extends JFrame {

    private final InventoryService service;

    // Products tab
    private DefaultTableModel productTableModel;
    private JTable productTable;

    // Suppliers tab
    private DefaultTableModel supplierTableModel;
    private JTable supplierTable;

    // Inventory Log tab
    private DefaultTableModel inventoryTableModel;
    private JTable inventoryTable;

    public InventoryGUI() {
        this.service = new InventoryService();
        buildFrame();
    }

    // =========================================================================
    //  Frame / Layout Construction
    // =========================================================================

    private void buildFrame() {
        setTitle("Inventory Management System v1.0");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 600);
        setLocationRelativeTo(null); // centre on screen
        setMinimumSize(new Dimension(750, 450));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Products",      buildProductsTab());
        tabs.addTab("Suppliers",     buildSuppliersTab());
        tabs.addTab("Inventory Log", buildInventoryTab());

        // Refresh data when the user switches tabs
        tabs.addChangeListener(e -> {
            int idx = tabs.getSelectedIndex();
            if (idx == 0) loadProducts();
            else if (idx == 1) loadSuppliers();
            else loadInventory();
        });

        add(tabs, BorderLayout.CENTER);
        setVisible(true);
    }

    // =========================================================================
    //  PRODUCTS TAB
    // =========================================================================

    private JPanel buildProductsTab() {
        productTableModel = new DefaultTableModel(
                new String[]{"ID", "Name", "Price", "Quantity", "Supplier ID"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        productTable = new JTable(productTableModel);
        productTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        productTable.getTableHeader().setReorderingAllowed(false);

        // Column widths
        productTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        productTable.getColumnModel().getColumn(1).setPreferredWidth(200);
        productTable.getColumnModel().getColumn(2).setPreferredWidth(80);
        productTable.getColumnModel().getColumn(3).setPreferredWidth(80);
        productTable.getColumnModel().getColumn(4).setPreferredWidth(90);

        JButton addBtn    = new JButton("Add");
        JButton updateBtn = new JButton("Update");
        JButton deleteBtn = new JButton("Delete");
        JButton searchBtn = new JButton("Search");
        JButton refreshBtn = new JButton("Refresh");

        addBtn.addActionListener(e    -> showAddProductDialog());
        updateBtn.addActionListener(e -> showUpdateProductDialog());
        deleteBtn.addActionListener(e -> deleteSelectedProduct());
        searchBtn.addActionListener(e -> showSearchProductDialog());
        refreshBtn.addActionListener(e -> loadProducts());

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        btnPanel.add(addBtn);
        btnPanel.add(updateBtn);
        btnPanel.add(deleteBtn);
        btnPanel.add(searchBtn);
        btnPanel.add(refreshBtn);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(new JScrollPane(productTable), BorderLayout.CENTER);
        panel.add(btnPanel, BorderLayout.SOUTH);

        loadProducts();
        return panel;
    }

    private void loadProducts() {
        productTableModel.setRowCount(0);
        for (Product p : service.getAllProducts()) {
            productTableModel.addRow(new Object[]{
                p.getId(), p.getName(),
                String.format("%.2f", p.getPrice()),
                p.getTotalQuantity(), p.getSupplierId()
            });
        }
    }

    private void showAddProductDialog() {
        List<Supplier> suppliers = service.getAllSuppliers();
        if (suppliers.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "No suppliers found. Please add a supplier first.",
                "No Suppliers", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JTextField nameField  = new JTextField(20);
        JTextField priceField = new JTextField(20);
        JTextField qtyField   = new JTextField(20);

        // Supplier combo box — display "ID: Name"
        JComboBox<String> supplierCombo = buildSupplierCombo(suppliers);

        JPanel form = buildFormPanel(new String[]{"Name:", "Price:", "Quantity:", "Supplier:"},
                new JComponent[]{nameField, priceField, qtyField, supplierCombo});

        int result = JOptionPane.showConfirmDialog(this, form,
                "Add New Product", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        try {
            String name   = nameField.getText().trim();
            double price  = Double.parseDouble(priceField.getText().trim());
            int    qty    = Integer.parseInt(qtyField.getText().trim());
            int    supId  = suppliers.get(supplierCombo.getSelectedIndex()).getId();

            if (name.isEmpty()) { showError("Product name cannot be empty."); return; }

            Product p = new Product(0, name, price, supId);
            if (service.addProduct(p, InventoryService.DEFAULT_WAREHOUSE_ID, qty)) {
                loadProducts();
                JOptionPane.showMessageDialog(this, "Product added successfully!");
            } else {
                showError("Failed to add product. Check price and quantity (must be >= 0).");
            }
        } catch (NumberFormatException ex) {
            showError("Price and Quantity must be valid numbers.");
        }
    }

    private void showUpdateProductDialog() {
        int row = productTable.getSelectedRow();
        if (row < 0) { showError("Please select a product to update."); return; }

        int id = (int) productTableModel.getValueAt(row, 0);
        Product existing = service.getProductById(id);
        if (existing == null) { showError("Product not found."); return; }

        List<Supplier> suppliers = service.getAllSuppliers();

        JTextField nameField  = new JTextField(existing.getName(), 20);
        JTextField priceField = new JTextField(String.valueOf(existing.getPrice()), 20);
        JComboBox<String> supplierCombo = buildSupplierCombo(suppliers);

        // Pre-select the current supplier
        for (int i = 0; i < suppliers.size(); i++) {
            if (suppliers.get(i).getId() == existing.getSupplierId()) {
                supplierCombo.setSelectedIndex(i);
                break;
            }
        }

        JPanel form = buildFormPanel(new String[]{"Name:", "Price:", "Supplier:"},
                new JComponent[]{nameField, priceField, supplierCombo});

        int result = JOptionPane.showConfirmDialog(this, form,
                "Update Product (ID: " + id + ")",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        try {
            String name  = nameField.getText().trim();
            double price = Double.parseDouble(priceField.getText().trim());
            int    supId = suppliers.isEmpty() ? existing.getSupplierId()
                                               : suppliers.get(supplierCombo.getSelectedIndex()).getId();

            if (name.isEmpty()) { showError("Product name cannot be empty."); return; }

            Product updated = new Product(id, name, price, supId);
            if (service.updateProduct(updated)) {
                loadProducts();
                JOptionPane.showMessageDialog(this, "Product updated successfully!");
            } else {
                showError("Failed to update product.");
            }
        } catch (NumberFormatException ex) {
            showError("Price and Quantity must be valid numbers.");
        }
    }

    private void deleteSelectedProduct() {
        int row = productTable.getSelectedRow();
        if (row < 0) { showError("Please select a product to delete."); return; }

        int id   = (int) productTableModel.getValueAt(row, 0);
        String name = (String) productTableModel.getValueAt(row, 1);

        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete product \"" + name + "\" (ID: " + id + ")?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        if (service.deleteProduct(id)) {
            loadProducts();
            JOptionPane.showMessageDialog(this, "Product deleted.");
        } else {
            showError("Failed to delete product.");
        }
    }

    private void showSearchProductDialog() {
        String query = JOptionPane.showInputDialog(this,
                "Enter product name to search:", "Search Product", JOptionPane.QUESTION_MESSAGE);
        if (query == null || query.trim().isEmpty()) return;

        List<Product> results = service.searchProductByName(query.trim());
        if (results.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "No products found matching \"" + query + "\".",
                    "Search Result", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // Fill table with search results only
        productTableModel.setRowCount(0);
        for (Product p : results) {
            productTableModel.addRow(new Object[]{
                p.getId(), p.getName(),
                String.format("%.2f", p.getPrice()),
                p.getTotalQuantity(), p.getSupplierId()
            });
        }
        JOptionPane.showMessageDialog(this,
                results.size() + " result(s) found.",
                "Search Result", JOptionPane.INFORMATION_MESSAGE);
    }

    // =========================================================================
    //  SUPPLIERS TAB
    // =========================================================================

    private JPanel buildSuppliersTab() {
        supplierTableModel = new DefaultTableModel(
                new String[]{"ID", "Name", "Contact", "Email"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        supplierTable = new JTable(supplierTableModel);
        supplierTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        supplierTable.getTableHeader().setReorderingAllowed(false);

        supplierTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        supplierTable.getColumnModel().getColumn(1).setPreferredWidth(200);
        supplierTable.getColumnModel().getColumn(2).setPreferredWidth(130);
        supplierTable.getColumnModel().getColumn(3).setPreferredWidth(220);

        JButton addBtn     = new JButton("Add");
        JButton updateBtn  = new JButton("Update");
        JButton deleteBtn  = new JButton("Delete");
        JButton refreshBtn = new JButton("Refresh");

        addBtn.addActionListener(e    -> showAddSupplierDialog());
        updateBtn.addActionListener(e -> showUpdateSupplierDialog());
        deleteBtn.addActionListener(e -> deleteSelectedSupplier());
        refreshBtn.addActionListener(e -> loadSuppliers());

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        btnPanel.add(addBtn);
        btnPanel.add(updateBtn);
        btnPanel.add(deleteBtn);
        btnPanel.add(refreshBtn);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(new JScrollPane(supplierTable), BorderLayout.CENTER);
        panel.add(btnPanel, BorderLayout.SOUTH);

        return panel;
    }

    private void loadSuppliers() {
        supplierTableModel.setRowCount(0);
        for (Supplier s : service.getAllSuppliers()) {
            supplierTableModel.addRow(new Object[]{
                s.getId(), s.getName(), s.getContact(), s.getEmail()
            });
        }
    }

    private void showAddSupplierDialog() {
        JTextField nameField    = new JTextField(20);
        JTextField contactField = new JTextField(20);
        JTextField emailField   = new JTextField(20);

        JPanel form = buildFormPanel(
                new String[]{"Name:", "Contact:", "Email:"},
                new JComponent[]{nameField, contactField, emailField});

        int result = JOptionPane.showConfirmDialog(this, form,
                "Add New Supplier", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        String name    = nameField.getText().trim();
        String contact = contactField.getText().trim();
        String email   = emailField.getText().trim();

        if (name.isEmpty()) { showError("Supplier name cannot be empty."); return; }

        Supplier s = new Supplier(0, name, contact, email);
        if (service.addSupplier(s)) {
            loadSuppliers();
            JOptionPane.showMessageDialog(this, "Supplier added successfully!");
        } else {
            showError("Failed to add supplier. Ensure the email contains '@'.");
        }
    }

    private void showUpdateSupplierDialog() {
        int row = supplierTable.getSelectedRow();
        if (row < 0) { showError("Please select a supplier to update."); return; }

        int id = (int) supplierTableModel.getValueAt(row, 0);
        Supplier existing = service.getSupplierById(id);
        if (existing == null) { showError("Supplier not found."); return; }

        JTextField nameField    = new JTextField(existing.getName(), 20);
        JTextField contactField = new JTextField(existing.getContact(), 20);
        JTextField emailField   = new JTextField(existing.getEmail(), 20);

        JPanel form = buildFormPanel(
                new String[]{"Name:", "Contact:", "Email:"},
                new JComponent[]{nameField, contactField, emailField});

        int result = JOptionPane.showConfirmDialog(this, form,
                "Update Supplier (ID: " + id + ")",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        String name    = nameField.getText().trim();
        String contact = contactField.getText().trim();
        String email   = emailField.getText().trim();

        if (name.isEmpty()) { showError("Supplier name cannot be empty."); return; }

        Supplier updated = new Supplier(id, name, contact, email);
        if (service.updateSupplier(updated)) {
            loadSuppliers();
            JOptionPane.showMessageDialog(this, "Supplier updated successfully!");
        } else {
            showError("Failed to update supplier.");
        }
    }

    private void deleteSelectedSupplier() {
        int row = supplierTable.getSelectedRow();
        if (row < 0) { showError("Please select a supplier to delete."); return; }

        int id     = (int) supplierTableModel.getValueAt(row, 0);
        String name = (String) supplierTableModel.getValueAt(row, 1);

        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete supplier \"" + name + "\" (ID: " + id + ")?\n"
                + "This will also affect products linked to this supplier.",
                "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        if (service.deleteSupplier(id)) {
            loadSuppliers();
            JOptionPane.showMessageDialog(this, "Supplier deleted.");
        } else {
            showError("Failed to delete supplier.");
        }
    }

    // =========================================================================
    //  INVENTORY LOG TAB
    // =========================================================================

    private JPanel buildInventoryTab() {
        inventoryTableModel = new DefaultTableModel(
                new String[]{"Inventory ID", "Product ID", "Last Updated"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        inventoryTable = new JTable(inventoryTableModel);
        inventoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        inventoryTable.getTableHeader().setReorderingAllowed(false);

        inventoryTable.getColumnModel().getColumn(0).setPreferredWidth(120);
        inventoryTable.getColumnModel().getColumn(1).setPreferredWidth(120);
        inventoryTable.getColumnModel().getColumn(2).setPreferredWidth(250);

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> loadInventory());

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        btnPanel.add(refreshBtn);

        JLabel note = new JLabel("  Read-only view — updated automatically when products change.");
        note.setForeground(Color.GRAY);
        btnPanel.add(note);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(new JScrollPane(inventoryTable), BorderLayout.CENTER);
        panel.add(btnPanel, BorderLayout.SOUTH);

        loadInventory();
        return panel;
    }

    private void loadInventory() {
        inventoryTableModel.setRowCount(0);
        for (Inventory inv : service.getAllInventory()) {
            inventoryTableModel.addRow(new Object[]{
                inv.getInventoryId(), inv.getProductId(), inv.getLastUpdated()
            });
        }
    }

    // =========================================================================
    //  HELPERS
    // =========================================================================

    /** Builds a two-column GridBagLayout form panel from parallel label/field arrays. */
    private JPanel buildFormPanel(String[] labels, JComponent[] fields) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 5, 5, 5);
        gc.anchor = GridBagConstraints.WEST;

        for (int i = 0; i < labels.length; i++) {
            gc.gridx = 0; gc.gridy = i; gc.fill = GridBagConstraints.NONE;
            panel.add(new JLabel(labels[i]), gc);

            gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1.0;
            panel.add(fields[i], gc);
            gc.weightx = 0;
        }
        return panel;
    }

    /** Builds a JComboBox populated with "ID: Name" entries from a supplier list. */
    private JComboBox<String> buildSupplierCombo(List<Supplier> suppliers) {
        String[] items = new String[suppliers.size()];
        for (int i = 0; i < suppliers.size(); i++) {
            Supplier s = suppliers.get(i);
            items[i] = s.getId() + ": " + s.getName();
        }
        return new JComboBox<>(items);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    // =========================================================================
    //  Entry point (called from Main)
    // =========================================================================

    public static void launch() {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            new InventoryGUI();
        });
    }
}
