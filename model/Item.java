package model;

/**
 * Abstract base class representing a generic item.
 * Demonstrates ABSTRACTION and INHERITANCE in OOP.
 * All entities (Product, Supplier) extend this class.
 */
public abstract class Item {

    // Encapsulated field — accessible only via getter/setter
    private int id;
    private String name;

    // Constructor
    public Item(int id, String name) {
        this.id = id;
        this.name = name;
    }

    // Default constructor
    public Item() {}

    // Getters and Setters (Encapsulation)
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    /**
     * Abstract method — each subclass must provide its own implementation.
     * This is ABSTRACTION: we define WHAT to do, not HOW.
     */
    public abstract void displayInfo();

    /**
     * Overridden toString() — demonstrates POLYMORPHISM (method overriding).
     */
    @Override
    public String toString() {
        return "Item [id=" + id + ", name=" + name + "]";
    }
}
