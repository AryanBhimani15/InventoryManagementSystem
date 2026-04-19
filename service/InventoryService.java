package service;

import dao.InventoryDAO;
import dao.InventoryDAOImpl;
import model.*;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * InventoryService — Business-logic layer.
 * Sits between the UI (Console / GUI / Web) and the DAO. Applies validation,
 * hashes passwords, and contains the multi-location stock rules.
 */
public class InventoryService {

    private final InventoryDAO dao;

    /** Default location used by legacy code paths that don't know about multi-location. */
    public static final int DEFAULT_WAREHOUSE_ID = 1;

    public InventoryService() {
        this.dao = new InventoryDAOImpl();

        if (dao.findUserByUsername("admin") == null) {
            User admin = new User();
            admin.setUsername("admin");
            admin.setFullName("Site Administrator");
            admin.setRole("admin");
            admin.setPasswordHash(sha256Hex("admin123"));
            dao.addUser(admin);
            System.out.println("[System] Default admin created → admin / admin123");
        }
        if (dao.findUserByUsername("worker") == null) {
            User worker = new User();
            worker.setUsername("worker");
            worker.setFullName("Floor Worker");
            worker.setRole("worker");
            worker.setPasswordHash(sha256Hex("worker123"));
            dao.addUser(worker);
            System.out.println("[System] Default worker created → worker / worker123");
        }
    }

    // ─── AUTH / USERS ─────────────────────────────────────────────────────

    public User authenticate(String username, String password) {
        if (username == null || password == null) return null;
        User u = dao.findUserByUsername(username.trim());
        if (u == null) return null;
        String hashed = sha256Hex(password);
        return hashed != null && hashed.equalsIgnoreCase(u.getPasswordHash()) ? u : null;
    }

    public User       getUserById(int id)  { return dao.getUserById(id); }
    public List<User> getAllUsers()        { return dao.getAllUsers(); }

    public boolean addUser(User u, String plainPassword) {
        if (u == null || u.getUsername() == null || u.getUsername().trim().isEmpty()) return false;
        if (plainPassword == null || plainPassword.length() < 4) return false;
        if (!"admin".equals(u.getRole()) && !"worker".equals(u.getRole())) return false;
        u.setPasswordHash(sha256Hex(plainPassword));
        return dao.addUser(u);
    }

    public boolean updateUser(User u) {
        if (u == null || u.getId() <= 0) return false;
        if (!"admin".equals(u.getRole()) && !"worker".equals(u.getRole())) return false;
        return dao.updateUser(u);
    }

    public boolean changePassword(int userId, String newPassword) {
        if (newPassword == null || newPassword.length() < 4) return false;
        return dao.updateUserPassword(userId, sha256Hex(newPassword));
    }

    public boolean deleteUser(int userId) { return dao.deleteUser(userId); }

    // ─── PRODUCTS ─────────────────────────────────────────────────────────

    public boolean addProduct(Product p) {
        if (p == null || p.getName() == null || p.getName().trim().isEmpty()) return false;
        if (p.getPrice() < 0) return false;
        return dao.addProduct(p);
    }

    /** Create a product AND seed an initial stock row at the given location. */
    public boolean addProduct(Product p, int locationId, int initialQty) {
        if (initialQty < 0) return false;
        if (!addProduct(p)) return false;
        if (p.getId() > 0 && initialQty > 0) {
            dao.setStock(p.getId(), locationId, initialQty);
            dao.logInventoryUpdate(p.getId(), locationId, initialQty);
        }
        return true;
    }

    public List<Product> getAllProducts()              { return dao.getAllProducts(); }
    public Product       getProductById(int id)        { return dao.getProductById(id); }
    public List<Product> searchProductByName(String n) { return dao.searchProductByName(n == null ? "" : n); }

    public boolean updateProduct(Product p) {
        if (p == null || p.getId() <= 0) return false;
        if (p.getPrice() < 0) return false;
        return dao.updateProduct(p);
    }

    public boolean deleteProduct(int id) { return dao.deleteProduct(id); }

    /** Legacy: adjust stock at the default warehouse. */
    public boolean adjustQuantity(int productId, int newQuantity) {
        return setStock(productId, DEFAULT_WAREHOUSE_ID, newQuantity);
    }

    // ─── SUPPLIERS ────────────────────────────────────────────────────────

    public boolean addSupplier(Supplier s) {
        if (s == null || s.getName() == null || s.getName().trim().isEmpty()) return false;
        if (s.getEmail() == null || !s.getEmail().contains("@")) return false;
        return dao.addSupplier(s);
    }

    public List<Supplier> getAllSuppliers()       { return dao.getAllSuppliers(); }
    public Supplier       getSupplierById(int id) { return dao.getSupplierById(id); }

    public boolean updateSupplier(Supplier s) {
        if (s == null || s.getId() <= 0) return false;
        if (s.getEmail() == null || !s.getEmail().contains("@")) return false;
        return dao.updateSupplier(s);
    }

    public boolean deleteSupplier(int id) { return dao.deleteSupplier(id); }

    // ─── LOCATIONS ────────────────────────────────────────────────────────

    public boolean addLocation(Location loc) {
        if (loc == null || loc.getName() == null || loc.getName().trim().isEmpty()) return false;
        if (!Location.TYPE_WAREHOUSE.equals(loc.getType())
         && !Location.TYPE_STORE    .equals(loc.getType())) return false;
        return dao.addLocation(loc);
    }

    public List<Location> getAllLocations()       { return dao.getAllLocations(); }
    public Location       getLocationById(int id) { return dao.getLocationById(id); }

    public boolean updateLocation(Location loc) {
        if (loc == null || loc.getId() <= 0) return false;
        if (loc.getName() == null || loc.getName().trim().isEmpty()) return false;
        if (!Location.TYPE_WAREHOUSE.equals(loc.getType())
         && !Location.TYPE_STORE    .equals(loc.getType())) return false;
        return dao.updateLocation(loc);
    }

    public boolean deleteLocation(int id) {
        // Guard against deleting the fallback warehouse; everything would unravel.
        if (id == DEFAULT_WAREHOUSE_ID) return false;
        return dao.deleteLocation(id);
    }

    // ─── STOCK ────────────────────────────────────────────────────────────

    public List<Stock> getAllStock()                         { return dao.getAllStock(); }
    public List<Stock> getStockByLocation(int locationId)    { return dao.getStockByLocation(locationId); }
    public List<Stock> getStockByProduct (int productId)     { return dao.getStockByProduct (productId); }
    public Stock       getStock(int productId, int locId)    { return dao.getStock(productId, locId); }

    /** Set an absolute quantity at a given (product, location). Also audit-logs the delta. */
    public boolean setStock(int productId, int locationId, int newQuantity) {
        if (newQuantity < 0) return false;
        if (getProductById (productId) == null) return false;
        if (getLocationById(locationId) == null) return false;

        Stock prev = dao.getStock(productId, locationId);
        int oldQty = prev == null ? 0 : prev.getQuantity();
        if (!dao.setStock(productId, locationId, newQuantity)) return false;
        dao.logInventoryUpdate(productId, locationId, newQuantity - oldQty);
        return true;
    }

    /** Move qty from one location to another. Fails if source is short or locations are the same. */
    public boolean transferStock(int productId, int fromLocationId, int toLocationId, int qty) {
        if (qty <= 0 || fromLocationId == toLocationId) return false;
        if (getProductById (productId)      == null) return false;
        if (getLocationById(fromLocationId) == null) return false;
        if (getLocationById(toLocationId)   == null) return false;
        return dao.transferStock(productId, fromLocationId, toLocationId, qty);
    }

    // ─── INVENTORY LOG ────────────────────────────────────────────────────

    public List<Inventory> getAllInventory() { return dao.getAllInventory(); }

    // ─── HASH ─────────────────────────────────────────────────────────────

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }
}
