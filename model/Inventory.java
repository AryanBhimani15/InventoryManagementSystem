package model;

import java.sql.Timestamp;

/**
 * Inventory — one row in the audit log: a stock change at a location.
 *
 * delta is the *change* (positive for additions, negative for deductions,
 * null for legacy rows created before per-location tracking).
 */
public class Inventory {

    private int       inventoryId;
    private int       productId;
    private Integer   locationId;     // nullable — legacy rows have none
    private Integer   delta;          // nullable — legacy rows have none
    private Timestamp lastUpdated;

    // Joined display fields (optional)
    private String    productName;
    private String    locationName;

    public Inventory() {}

    public Inventory(int inventoryId, int productId, Timestamp lastUpdated) {
        this.inventoryId = inventoryId;
        this.productId   = productId;
        this.lastUpdated = lastUpdated;
    }

    public Inventory(int inventoryId, int productId, Integer locationId,
                     Integer delta, Timestamp lastUpdated) {
        this.inventoryId = inventoryId;
        this.productId   = productId;
        this.locationId  = locationId;
        this.delta       = delta;
        this.lastUpdated = lastUpdated;
    }

    public int       getInventoryId()             { return inventoryId; }
    public void      setInventoryId(int v)        { this.inventoryId = v; }

    public int       getProductId()               { return productId; }
    public void      setProductId(int v)          { this.productId = v; }

    public Integer   getLocationId()              { return locationId; }
    public void      setLocationId(Integer v)     { this.locationId = v; }

    public Integer   getDelta()                   { return delta; }
    public void      setDelta(Integer v)          { this.delta = v; }

    public Timestamp getLastUpdated()             { return lastUpdated; }
    public void      setLastUpdated(Timestamp v)  { this.lastUpdated = v; }

    public String    getProductName()             { return productName; }
    public void      setProductName(String v)     { this.productName = v; }

    public String    getLocationName()            { return locationName; }
    public void      setLocationName(String v)    { this.locationName = v; }

    public void displayInfo() {
        System.out.printf("| %-6d | %-6d | %-6s | %-6s | %-25s |%n",
                inventoryId, productId,
                locationId == null ? "-" : locationId,
                delta      == null ? "-" : delta,
                lastUpdated);
    }

    @Override
    public String toString() {
        return "Inventory [inventoryId=" + inventoryId
             + ", productId="   + productId
             + ", locationId="  + locationId
             + ", delta="       + delta
             + ", lastUpdated=" + lastUpdated + "]";
    }
}
