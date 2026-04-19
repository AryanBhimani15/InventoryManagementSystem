package dao;

import model.Inventory;
import model.Location;
import model.Product;
import model.Stock;
import model.Supplier;
import model.User;
import util.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * InventoryDAOImpl — JDBC implementation of {@link InventoryDAO}.
 * All statements are parameterized to prevent SQL injection.
 */
public class InventoryDAOImpl implements InventoryDAO {

    private final Connection conn = DBConnection.getConnection();

    // ═══════════════════════════════════════════════════════════════════════
    //  PRODUCTS
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public boolean addProduct(Product product) {
        String sql = "INSERT INTO Products (name, price, supplier_id) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, product.getName());
            ps.setDouble(2, product.getPrice());
            ps.setInt   (3, product.getSupplierId());

            if (ps.executeUpdate() <= 0) return false;
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) product.setId(keys.getInt(1));
            return true;
        } catch (SQLException e) {
            System.err.println("[ERROR] addProduct failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public List<Product> getAllProducts() {
        List<Product> products = new ArrayList<>();
        String sql = "SELECT p.product_id, p.name, p.price, p.supplier_id, "
                   + "       COALESCE(SUM(s.quantity),0) AS total_qty "
                   + "FROM Products p LEFT JOIN Stock s ON s.product_id = p.product_id "
                   + "GROUP BY p.product_id, p.name, p.price, p.supplier_id "
                   + "ORDER BY p.product_id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) products.add(productWithTotal(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] getAllProducts failed: " + e.getMessage());
        }
        return products;
    }

    @Override
    public Product getProductById(int productId) {
        String sql = "SELECT p.product_id, p.name, p.price, p.supplier_id, "
                   + "       COALESCE(SUM(s.quantity),0) AS total_qty "
                   + "FROM Products p LEFT JOIN Stock s ON s.product_id = p.product_id "
                   + "WHERE p.product_id = ? "
                   + "GROUP BY p.product_id, p.name, p.price, p.supplier_id";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return productWithTotal(rs);
        } catch (SQLException e) {
            System.err.println("[ERROR] getProductById failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    public List<Product> searchProductByName(String name) {
        List<Product> results = new ArrayList<>();
        String sql = "SELECT p.product_id, p.name, p.price, p.supplier_id, "
                   + "       COALESCE(SUM(s.quantity),0) AS total_qty "
                   + "FROM Products p LEFT JOIN Stock s ON s.product_id = p.product_id "
                   + "WHERE p.name LIKE ? "
                   + "GROUP BY p.product_id, p.name, p.price, p.supplier_id "
                   + "ORDER BY p.product_id";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + name + "%");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) results.add(productWithTotal(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] searchProductByName failed: " + e.getMessage());
        }
        return results;
    }

    @Override
    public boolean updateProduct(Product product) {
        String sql = "UPDATE Products SET name=?, price=?, supplier_id=? WHERE product_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, product.getName());
            ps.setDouble(2, product.getPrice());
            ps.setInt   (3, product.getSupplierId());
            ps.setInt   (4, product.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] updateProduct failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean deleteProduct(int productId) {
        String sql = "DELETE FROM Products WHERE product_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] deleteProduct failed: " + e.getMessage());
        }
        return false;
    }

    private Product productWithTotal(ResultSet rs) throws SQLException {
        Product p = new Product(
                rs.getInt   ("product_id"),
                rs.getString("name"),
                rs.getDouble("price"),
                rs.getInt   ("supplier_id"));
        p.setTotalQuantity(rs.getInt("total_qty"));
        return p;
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  SUPPLIERS
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public boolean addSupplier(Supplier supplier) {
        String sql = "INSERT INTO Suppliers (name, contact, email) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, supplier.getName());
            ps.setString(2, supplier.getContact());
            ps.setString(3, supplier.getEmail());
            if (ps.executeUpdate() <= 0) return false;
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) supplier.setId(keys.getInt(1));
            return true;
        } catch (SQLException e) {
            System.err.println("[ERROR] addSupplier failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public List<Supplier> getAllSuppliers() {
        List<Supplier> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM Suppliers ORDER BY supplier_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(supplierFrom(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] getAllSuppliers failed: " + e.getMessage());
        }
        return list;
    }

    @Override
    public Supplier getSupplierById(int supplierId) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM Suppliers WHERE supplier_id = ?")) {
            ps.setInt(1, supplierId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return supplierFrom(rs);
        } catch (SQLException e) {
            System.err.println("[ERROR] getSupplierById failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    public boolean updateSupplier(Supplier supplier) {
        String sql = "UPDATE Suppliers SET name=?, contact=?, email=? WHERE supplier_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, supplier.getName());
            ps.setString(2, supplier.getContact());
            ps.setString(3, supplier.getEmail());
            ps.setInt   (4, supplier.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] updateSupplier failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean deleteSupplier(int supplierId) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM Suppliers WHERE supplier_id = ?")) {
            ps.setInt(1, supplierId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] deleteSupplier failed: " + e.getMessage());
        }
        return false;
    }

    private Supplier supplierFrom(ResultSet rs) throws SQLException {
        return new Supplier(
                rs.getInt   ("supplier_id"),
                rs.getString("name"),
                rs.getString("contact"),
                rs.getString("email"));
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  LOCATIONS
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public boolean addLocation(Location loc) {
        String sql = "INSERT INTO Locations (name, type, address) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, loc.getName());
            ps.setString(2, loc.getType());
            ps.setString(3, loc.getAddress());
            if (ps.executeUpdate() <= 0) return false;
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) loc.setId(keys.getInt(1));
            return true;
        } catch (SQLException e) {
            System.err.println("[ERROR] addLocation failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public List<Location> getAllLocations() {
        List<Location> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM Locations ORDER BY location_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(locationFrom(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] getAllLocations failed: " + e.getMessage());
        }
        return list;
    }

    @Override
    public Location getLocationById(int locationId) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM Locations WHERE location_id = ?")) {
            ps.setInt(1, locationId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return locationFrom(rs);
        } catch (SQLException e) {
            System.err.println("[ERROR] getLocationById failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    public boolean updateLocation(Location loc) {
        String sql = "UPDATE Locations SET name=?, type=?, address=? WHERE location_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, loc.getName());
            ps.setString(2, loc.getType());
            ps.setString(3, loc.getAddress());
            ps.setInt   (4, loc.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] updateLocation failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean deleteLocation(int locationId) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM Locations WHERE location_id = ?")) {
            ps.setInt(1, locationId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] deleteLocation failed: " + e.getMessage());
        }
        return false;
    }

    private Location locationFrom(ResultSet rs) throws SQLException {
        return new Location(
                rs.getInt   ("location_id"),
                rs.getString("name"),
                rs.getString("type"),
                rs.getString("address"));
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  STOCK
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public List<Stock> getAllStock() {
        List<Stock> out = new ArrayList<>();
        String sql = "SELECT s.product_id, s.location_id, s.quantity, "
                   + "       p.name AS product_name, l.name AS location_name, l.type AS location_type "
                   + "FROM Stock s "
                   + "JOIN Products  p ON p.product_id  = s.product_id "
                   + "JOIN Locations l ON l.location_id = s.location_id "
                   + "ORDER BY l.location_id, p.product_id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(stockFrom(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] getAllStock failed: " + e.getMessage());
        }
        return out;
    }

    @Override
    public List<Stock> getStockByLocation(int locationId) {
        List<Stock> out = new ArrayList<>();
        String sql = "SELECT s.product_id, s.location_id, s.quantity, "
                   + "       p.name AS product_name, l.name AS location_name, l.type AS location_type "
                   + "FROM Stock s "
                   + "JOIN Products  p ON p.product_id  = s.product_id "
                   + "JOIN Locations l ON l.location_id = s.location_id "
                   + "WHERE s.location_id = ? "
                   + "ORDER BY p.product_id";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, locationId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) out.add(stockFrom(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] getStockByLocation failed: " + e.getMessage());
        }
        return out;
    }

    @Override
    public List<Stock> getStockByProduct(int productId) {
        List<Stock> out = new ArrayList<>();
        String sql = "SELECT s.product_id, s.location_id, s.quantity, "
                   + "       p.name AS product_name, l.name AS location_name, l.type AS location_type "
                   + "FROM Stock s "
                   + "JOIN Products  p ON p.product_id  = s.product_id "
                   + "JOIN Locations l ON l.location_id = s.location_id "
                   + "WHERE s.product_id = ? "
                   + "ORDER BY l.location_id";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) out.add(stockFrom(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] getStockByProduct failed: " + e.getMessage());
        }
        return out;
    }

    @Override
    public Stock getStock(int productId, int locationId) {
        String sql = "SELECT product_id, location_id, quantity FROM Stock "
                   + "WHERE product_id = ? AND location_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ps.setInt(2, locationId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return new Stock(rs.getInt(1), rs.getInt(2), rs.getInt(3));
        } catch (SQLException e) {
            System.err.println("[ERROR] getStock failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    public boolean setStock(int productId, int locationId, int quantity) {
        String sql = "INSERT INTO Stock (product_id, location_id, quantity) VALUES (?, ?, ?) "
                   + "ON DUPLICATE KEY UPDATE quantity = VALUES(quantity)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ps.setInt(2, locationId);
            ps.setInt(3, quantity);
            return ps.executeUpdate() >= 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] setStock failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean transferStock(int productId, int fromLocationId, int toLocationId, int qty) {
        if (fromLocationId == toLocationId || qty <= 0) return false;

        try {
            conn.setAutoCommit(false);

            Stock from = getStock(productId, fromLocationId);
            if (from == null || from.getQuantity() < qty) { conn.rollback(); conn.setAutoCommit(true); return false; }

            // Deduct source
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Stock SET quantity = quantity - ? WHERE product_id = ? AND location_id = ?")) {
                ps.setInt(1, qty); ps.setInt(2, productId); ps.setInt(3, fromLocationId);
                if (ps.executeUpdate() <= 0) { conn.rollback(); conn.setAutoCommit(true); return false; }
            }

            // Add to destination (upsert)
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO Stock (product_id, location_id, quantity) VALUES (?, ?, ?) "
                  + "ON DUPLICATE KEY UPDATE quantity = quantity + VALUES(quantity)")) {
                ps.setInt(1, productId); ps.setInt(2, toLocationId); ps.setInt(3, qty);
                if (ps.executeUpdate() <= 0) { conn.rollback(); conn.setAutoCommit(true); return false; }
            }

            conn.commit();
            conn.setAutoCommit(true);

            // Audit both legs (best-effort; not inside the txn so a failure here doesn't roll back the transfer)
            logInventoryUpdate(productId, fromLocationId, -qty);
            logInventoryUpdate(productId, toLocationId,    qty);
            return true;
        } catch (SQLException e) {
            try { conn.rollback(); conn.setAutoCommit(true); } catch (SQLException ignored) {}
            System.err.println("[ERROR] transferStock failed: " + e.getMessage());
            return false;
        }
    }

    private Stock stockFrom(ResultSet rs) throws SQLException {
        Stock s = new Stock(
                rs.getInt("product_id"),
                rs.getInt("location_id"),
                rs.getInt("quantity"));
        s.setProductName (rs.getString("product_name"));
        s.setLocationName(rs.getString("location_name"));
        s.setLocationType(rs.getString("location_type"));
        return s;
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  INVENTORY LOG
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public List<Inventory> getAllInventory() {
        List<Inventory> out = new ArrayList<>();
        String sql = "SELECT i.inventory_id, i.product_id, i.location_id, i.delta, i.last_updated, "
                   + "       p.name AS product_name, l.name AS location_name "
                   + "FROM Inventory i "
                   + "LEFT JOIN Products  p ON p.product_id  = i.product_id "
                   + "LEFT JOIN Locations l ON l.location_id = i.location_id "
                   + "ORDER BY i.last_updated DESC, i.inventory_id DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Inventory inv = new Inventory();
                inv.setInventoryId(rs.getInt("inventory_id"));
                inv.setProductId  (rs.getInt("product_id"));
                int locId = rs.getInt("location_id");
                inv.setLocationId (rs.wasNull() ? null : locId);
                int delta = rs.getInt("delta");
                inv.setDelta      (rs.wasNull() ? null : delta);
                inv.setLastUpdated(rs.getTimestamp("last_updated"));
                inv.setProductName (rs.getString("product_name"));
                inv.setLocationName(rs.getString("location_name"));
                out.add(inv);
            }
        } catch (SQLException e) {
            System.err.println("[ERROR] getAllInventory failed: " + e.getMessage());
        }
        return out;
    }

    @Override
    public boolean logInventoryUpdate(int productId, Integer locationId, Integer delta) {
        String sql = "INSERT INTO Inventory (product_id, location_id, delta, last_updated) "
                   + "VALUES (?, ?, ?, NOW())";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            if (locationId == null) ps.setNull(2, Types.INTEGER); else ps.setInt(2, locationId);
            if (delta      == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, delta);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] logInventoryUpdate failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean logInventoryUpdate(int productId) {
        return logInventoryUpdate(productId, null, null);
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  USERS
    // ═══════════════════════════════════════════════════════════════════════

    private User userFrom(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt   ("user_id"),
                rs.getString("username"),
                rs.getString("full_name"),
                rs.getString("role"),
                rs.getString("password_hash"));
    }

    @Override
    public User findUserByUsername(String username) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM Users WHERE username = ?")) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return userFrom(rs);
        } catch (SQLException e) {
            System.err.println("[ERROR] findUserByUsername failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    public User getUserById(int userId) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM Users WHERE user_id = ?")) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return userFrom(rs);
        } catch (SQLException e) {
            System.err.println("[ERROR] getUserById failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    public List<User> getAllUsers() {
        List<User> users = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM Users ORDER BY user_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) users.add(userFrom(rs));
        } catch (SQLException e) {
            System.err.println("[ERROR] getAllUsers failed: " + e.getMessage());
        }
        return users;
    }

    @Override
    public boolean addUser(User user) {
        String sql = "INSERT INTO Users (username, password_hash, full_name, role) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, user.getFullName());
            ps.setString(4, user.getRole());
            if (ps.executeUpdate() <= 0) return false;
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) user.setId(keys.getInt(1));
            return true;
        } catch (SQLException e) {
            System.err.println("[ERROR] addUser failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean updateUser(User user) {
        String sql = "UPDATE Users SET full_name=?, role=? WHERE user_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user.getFullName());
            ps.setString(2, user.getRole());
            ps.setInt   (3, user.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] updateUser failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean updateUserPassword(int userId, String passwordHash) {
        String sql = "UPDATE Users SET password_hash=? WHERE user_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setInt   (2, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] updateUserPassword failed: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean deleteUser(int userId) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM Users WHERE user_id=?")) {
            ps.setInt(1, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ERROR] deleteUser failed: " + e.getMessage());
        }
        return false;
    }
}
