package model;

/**
 * Supplier class — extends Item (Inheritance).
 * Represents a supplier who provides products.
 * Demonstrates ENCAPSULATION with private fields.
 */
public class Supplier extends Item {

    // Private fields — Encapsulation
    private String contact;
    private String email;

    // Default constructor
    public Supplier() {
        super();
    }

    // Parameterized constructor
    public Supplier(int supplierId, String name, String contact, String email) {
        super(supplierId, name);  // Call parent constructor (Inheritance)
        this.contact = contact;
        this.email = email;
    }

    // Getters and Setters
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    /**
     * Implements abstract method from Item — POLYMORPHISM (method overriding).
     */
    @Override
    public void displayInfo() {
        System.out.println("+-----------------------------------------------+");
        System.out.printf("| Supplier ID : %-30d |\n", getId());
        System.out.printf("| Name        : %-30s |\n", getName());
        System.out.printf("| Contact     : %-30s |\n", contact);
        System.out.printf("| Email       : %-30s |\n", email);
        System.out.println("+-----------------------------------------------+");
    }

    /**
     * Overloaded displayInfo — POLYMORPHISM (method overloading).
     */
    public void displayInfo(boolean showCompact) {
        if (showCompact) {
            System.out.printf("| %-5d | %-20s | %-15s | %-25s |\n",
                    getId(), getName(), contact, email);
        } else {
            displayInfo();
        }
    }

    @Override
    public String toString() {
        return "Supplier [id=" + getId() + ", name=" + getName()
                + ", contact=" + contact + ", email=" + email + "]";
    }
}
