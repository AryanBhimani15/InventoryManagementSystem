package model;

/**
 * Product class — extends Item (Inheritance).
 * Represents the catalog entry for a product. Actual on-hand
 * quantity is tracked per location in the {@link Stock} table.
 */
public class Product extends Item {

    private double price;
    private int    supplierId;

    /** Total stock across every location — populated by the DAO via a JOIN+SUM.
     *  Not persisted on Products; read-only for display. */
    private int    totalQuantity;

    public Product() { super(); }

    public Product(int productId, String name, double price, int supplierId) {
        super(productId, name);
        this.price      = price;
        this.supplierId = supplierId;
    }

    public double getPrice()                    { return price; }
    public void   setPrice(double price)        { this.price = price; }

    public int    getSupplierId()               { return supplierId; }
    public void   setSupplierId(int supplierId) { this.supplierId = supplierId; }

    public int    getTotalQuantity()            { return totalQuantity; }
    public void   setTotalQuantity(int q)       { this.totalQuantity = q; }

    @Override
    public void displayInfo() {
        System.out.println("+-----------------------------------------------+");
        System.out.printf("| Product ID  : %-30d |%n", getId());
        System.out.printf("| Name        : %-30s |%n", getName());
        System.out.printf("| Price       : %-30.2f |%n", price);
        System.out.printf("| Total Qty   : %-30d |%n", totalQuantity);
        System.out.printf("| Supplier ID : %-30d |%n", supplierId);
        System.out.println("+-----------------------------------------------+");
    }

    public void displayInfo(boolean showCompact) {
        if (showCompact) {
            System.out.printf("| %-5d | %-20s | %8.2f | %8d | %-6d |%n",
                    getId(), getName(), price, totalQuantity, supplierId);
        } else {
            displayInfo();
        }
    }

    @Override
    public String toString() {
        return "Product [id=" + getId() + ", name=" + getName()
             + ", price=" + price + ", totalQty=" + totalQuantity
             + ", supplierId=" + supplierId + "]";
    }
}
