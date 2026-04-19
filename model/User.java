package model;

/**
 * User — represents a login account with a role (admin or worker).
 *
 * Extends {@link Item} to reuse the common id/name encapsulation and to
 * participate in the shared {@code Item} inheritance hierarchy
 * (the same base class used by {@link Product} and {@link Supplier}).
 *
 * The password is NEVER kept in plain text — only its SHA-256 hex digest.
 */
public class User extends Item {

    // ── Private fields (ENCAPSULATION) ─────────────────────────────────────
    private String username;
    private String passwordHash;
    private String role;          // "admin" | "worker"

    // Default constructor
    public User() { super(); }

    /** Full constructor (typically called from the DAO). */
    public User(int id, String username, String fullName, String role, String passwordHash) {
        super(id, fullName);
        this.username     = username;
        this.role         = role;
        this.passwordHash = passwordHash;
    }

    /** Convenience constructor for registration. */
    public User(String username, String fullName, String role, String passwordHash) {
        super(0, fullName);
        this.username     = username;
        this.role         = role;
        this.passwordHash = passwordHash;
    }

    // ── Getters / setters ──────────────────────────────────────────────────
    public String getUsername()              { return username; }
    public void   setUsername(String u)      { this.username = u; }

    public String getFullName()              { return getName(); }
    public void   setFullName(String fn)     { setName(fn); }

    public String getPasswordHash()          { return passwordHash; }
    public void   setPasswordHash(String h)  { this.passwordHash = h; }

    public String getRole()                  { return role; }
    public void   setRole(String r)          { this.role = r; }

    public boolean isAdmin()                 { return "admin".equalsIgnoreCase(role); }
    public boolean isWorker()                { return "worker".equalsIgnoreCase(role); }

    // ── Polymorphism: override abstract method from Item ──────────────────
    @Override
    public void displayInfo() {
        System.out.println("+-----------------------------------------------+");
        System.out.printf("| User ID   : %-32d |%n", getId());
        System.out.printf("| Username  : %-32s |%n", username);
        System.out.printf("| Full Name : %-32s |%n", getName());
        System.out.printf("| Role      : %-32s |%n", role);
        System.out.println("+-----------------------------------------------+");
    }

    /** Method-overloading variant (POLYMORPHISM). */
    public void displayInfo(boolean compact) {
        if (compact) {
            System.out.printf("| %-4d | %-14s | %-20s | %-7s |%n",
                    getId(), username, getName(), role);
        } else {
            displayInfo();
        }
    }

    @Override
    public String toString() {
        return "User [id=" + getId() + ", username=" + username
             + ", name=" + getName() + ", role=" + role + "]";
    }
}
