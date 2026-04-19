package dao;

import model.Inventory;
import model.Location;
import model.Product;
import model.Stock;
import model.Supplier;
import model.User;

import java.util.List;

/**
 * InventoryDAO — Data Access Object Interface.
 * Defines WHAT data operations exist; the impl decides HOW (JDBC).
 */
public interface InventoryDAO {

    // ─── Product Operations ──────────────────────────────────────────────
    boolean          addProduct(Product product);
    List<Product>    getAllProducts();
    Product          getProductById(int productId);
    List<Product>    searchProductByName(String name);
    boolean          updateProduct(Product product);
    boolean          deleteProduct(int productId);

    // ─── Supplier Operations ─────────────────────────────────────────────
    boolean          addSupplier(Supplier supplier);
    List<Supplier>   getAllSuppliers();
    Supplier         getSupplierById(int supplierId);
    boolean          updateSupplier(Supplier supplier);
    boolean          deleteSupplier(int supplierId);

    // ─── Location Operations ─────────────────────────────────────────────
    boolean          addLocation(Location loc);
    List<Location>   getAllLocations();
    Location         getLocationById(int locationId);
    boolean          updateLocation(Location loc);
    boolean          deleteLocation(int locationId);

    // ─── Stock Operations ────────────────────────────────────────────────
    /** All stock rows joined with product and location names. */
    List<Stock>      getAllStock();
    /** Stock rows for one location, joined with product names. */
    List<Stock>      getStockByLocation(int locationId);
    /** Stock rows for one product, joined with location names. */
    List<Stock>      getStockByProduct(int productId);
    /** Read a single (product, location) cell; null if the row doesn't exist. */
    Stock            getStock(int productId, int locationId);
    /** Upsert: insert the row if missing, otherwise update its quantity. */
    boolean          setStock(int productId, int locationId, int quantity);
    /** Move qty from one location to another; atomic; rejects if source short. */
    boolean          transferStock(int productId, int fromLocationId, int toLocationId, int qty);

    // ─── Inventory Log Operations ────────────────────────────────────────
    List<Inventory>  getAllInventory();
    /** Record an audit entry. locationId / delta may be null for legacy callers. */
    boolean          logInventoryUpdate(int productId, Integer locationId, Integer delta);
    /** Legacy shim — no location / delta info. */
    boolean          logInventoryUpdate(int productId);

    // ─── User / Auth Operations ──────────────────────────────────────────
    User             findUserByUsername(String username);
    User             getUserById(int userId);
    List<User>       getAllUsers();
    boolean          addUser(User user);
    boolean          updateUser(User user);
    boolean          updateUserPassword(int userId, String passwordHash);
    boolean          deleteUser(int userId);
}
