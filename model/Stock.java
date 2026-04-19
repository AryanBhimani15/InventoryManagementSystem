package model;

/**
 * Stock — how much of a given Product sits at a given Location.
 * Composite key: (productId, locationId).
 *
 * The productName / locationName fields are populated when the DAO joins
 * against Products / Locations so the UI can render a single row without
 * a second round-trip.
 */
public class Stock {

    private int    productId;
    private int    locationId;
    private int    quantity;

    // Joined display fields (optional — may be null for raw rows)
    private String productName;
    private String locationName;
    private String locationType;

    public Stock() {}

    public Stock(int productId, int locationId, int quantity) {
        this.productId  = productId;
        this.locationId = locationId;
        this.quantity   = quantity;
    }

    public int     getProductId()              { return productId; }
    public void    setProductId(int v)         { this.productId = v; }

    public int     getLocationId()             { return locationId; }
    public void    setLocationId(int v)        { this.locationId = v; }

    public int     getQuantity()               { return quantity; }
    public void    setQuantity(int v)          { this.quantity = v; }

    public String  getProductName()            { return productName; }
    public void    setProductName(String v)    { this.productName = v; }

    public String  getLocationName()           { return locationName; }
    public void    setLocationName(String v)   { this.locationName = v; }

    public String  getLocationType()           { return locationType; }
    public void    setLocationType(String v)   { this.locationType = v; }

    @Override
    public String toString() {
        return "Stock [product=" + productId + ", location=" + locationId
             + ", qty=" + quantity + "]";
    }
}
