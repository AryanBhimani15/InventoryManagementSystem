package model;

/**
 * Location — a physical place where stock lives (warehouse or store).
 * Extends Item so it can share the id/name encapsulation used by
 * Product and Supplier.
 */
public class Location extends Item {

    public static final String TYPE_WAREHOUSE = "warehouse";
    public static final String TYPE_STORE     = "store";

    private String type;     // "warehouse" | "store"
    private String address;

    public Location() { super(); }

    public Location(int id, String name, String type, String address) {
        super(id, name);
        this.type    = type;
        this.address = address;
    }

    public String  getType()                  { return type; }
    public void    setType(String t)          { this.type = t; }

    public String  getAddress()               { return address; }
    public void    setAddress(String a)       { this.address = a; }

    public boolean isWarehouse()              { return TYPE_WAREHOUSE.equalsIgnoreCase(type); }
    public boolean isStore()                  { return TYPE_STORE.equalsIgnoreCase(type); }

    @Override
    public void displayInfo() {
        System.out.println("+-----------------------------------------------+");
        System.out.printf("| Location ID : %-30d |%n", getId());
        System.out.printf("| Name        : %-30s |%n", getName());
        System.out.printf("| Type        : %-30s |%n", type);
        System.out.printf("| Address     : %-30s |%n", address == null ? "" : address);
        System.out.println("+-----------------------------------------------+");
    }

    @Override
    public String toString() {
        return "Location [id=" + getId() + ", name=" + getName()
             + ", type=" + type + "]";
    }
}
