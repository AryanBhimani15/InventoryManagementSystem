package ui;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import model.Inventory;
import model.Location;
import model.Product;
import model.Stock;
import model.Supplier;
import model.User;
import service.InventoryService;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebServer — Lightweight HTTP server exposing:
 *   • a three-page web app (landing / login / dashboard), and
 *   • a role-gated JSON REST API backed by the same {@link InventoryService}.
 *
 * Multi-location inventory:
 *   • Products are the catalog (name, price, supplier).
 *   • Stock lives at (product_id, location_id). Reads are any-user; writes admin.
 *   • Transfers move qty between two locations in a single transaction.
 */
public class WebServer {

    private final InventoryService service = new InventoryService();

    /** token → userId */
    private final Map<String, Integer> sessions = new ConcurrentHashMap<>();

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/api/login",     this::handleLogin);
        server.createContext("/api/logout",    this::handleLogout);
        server.createContext("/api/me",        this::handleMe);
        server.createContext("/api/users",     this::handleUsers);
        server.createContext("/api/products",  this::handleProducts);
        server.createContext("/api/suppliers", this::handleSuppliers);
        server.createContext("/api/locations", this::handleLocations);
        server.createContext("/api/stock",     this::handleStock);
        server.createContext("/api/inventory", this::handleInventory);

        server.createContext("/assets/", this::serveStatic);
        server.createContext("/static/", this::serveStatic);
        server.createContext("/login",   ex -> servePage(ex, "web/login.html"));
        server.createContext("/app",     ex -> servePage(ex, "web/app.html"));
        server.createContext("/",        this::serveRoot);

        server.setExecutor(null);
        server.start();
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  AUTH
    // ═══════════════════════════════════════════════════════════════════════════

    private void handleLogin(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }
        if (!"POST".equals(ex.getRequestMethod())) { json(ex, 405, err("Method not allowed")); return; }

        String body = readBody(ex);
        String username = jStr(body, "username");
        String password = jStr(body, "password");

        User u = service.authenticate(username, password);
        if (u == null) { json(ex, 401, err("Invalid username or password")); return; }

        String token = UUID.randomUUID().toString();
        sessions.put(token, u.getId());

        json(ex, 200, "{\"token\":\"" + esc(token) + "\",\"user\":" + userJson(u) + "}");
    }

    private void handleLogout(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }
        String token = bearerToken(ex);
        if (token != null) sessions.remove(token);
        json(ex, 200, "{\"success\":true}");
    }

    private void handleMe(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }
        User u = authUser(ex);
        if (u == null) { json(ex, 401, err("Not authenticated")); return; }
        json(ex, 200, userJson(u));
    }

    private User authUser(HttpExchange ex) {
        String token = bearerToken(ex);
        if (token == null) return null;
        Integer uid = sessions.get(token);
        if (uid == null) return null;
        return service.getUserById(uid);
    }

    private String bearerToken(HttpExchange ex) {
        List<String> hs = ex.getRequestHeaders().get("Authorization");
        if (hs == null || hs.isEmpty()) return null;
        String h = hs.get(0);
        if (h == null || !h.startsWith("Bearer ")) return null;
        return h.substring(7).trim();
    }

    private boolean requireAuth(HttpExchange ex, User u) throws IOException {
        if (u == null) { json(ex, 401, err("Please sign in")); return false; }
        return true;
    }

    private boolean requireAdmin(HttpExchange ex, User u) throws IOException {
        if (!requireAuth(ex, u)) return false;
        if (!u.isAdmin()) { json(ex, 403, err("Admin access only")); return false; }
        return true;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  USERS  (admin-only management)
    // ═══════════════════════════════════════════════════════════════════════════

    private void handleUsers(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }

        User caller   = authUser(ex);
        String method = ex.getRequestMethod();
        String path   = ex.getRequestURI().getPath();
        String query  = ex.getRequestURI().getRawQuery();

        if (path.endsWith("/password")) {
            if (!"PUT".equals(method)) { json(ex, 405, err("Method not allowed")); return; }
            if (!requireAuth(ex, caller)) return;
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            if (caller.getId() != id && !caller.isAdmin()) {
                json(ex, 403, err("You can only change your own password")); return;
            }
            String newPw = jStr(readBody(ex), "password");
            boolean ok = service.changePassword(id, newPw);
            json(ex, ok ? 200 : 400, ok ? "{\"success\":true}" : err("Password too short (min 4 chars)"));
            return;
        }

        if (!requireAdmin(ex, caller)) return;

        if ("GET".equals(method)) {
            json(ex, 200, listJson(service.getAllUsers(), this::userJson));
        } else if ("POST".equals(method)) {
            String body = readBody(ex);
            User u = new User();
            u.setUsername(jStr(body, "username"));
            u.setFullName(jStr(body, "fullName"));
            u.setRole    (jStr(body, "role"));
            String pw = jStr(body, "password");
            if (u.getUsername() == null || u.getUsername().trim().isEmpty()) {
                json(ex, 400, err("Username is required")); return;
            }
            if (service.getAllUsers().stream().anyMatch(x -> x.getUsername().equalsIgnoreCase(u.getUsername()))) {
                json(ex, 400, err("That username is already taken")); return;
            }
            boolean ok = service.addUser(u, pw);
            json(ex, ok ? 201 : 400, ok ? userJson(u) : err("Could not create user (check role + password length)"));
        } else if ("PUT".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            User existing = service.getUserById(id);
            if (existing == null) { json(ex, 404, err("User not found")); return; }
            String body = readBody(ex);
            existing.setFullName(jStr(body, "fullName"));
            existing.setRole    (jStr(body, "role"));
            boolean ok = service.updateUser(existing);
            json(ex, ok ? 200 : 400, ok ? userJson(existing) : err("Update failed"));
        } else if ("DELETE".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            if (id == caller.getId()) { json(ex, 400, err("You cannot delete your own account")); return; }
            boolean ok = service.deleteUser(id);
            sessions.entrySet().removeIf(e -> e.getValue() != null && e.getValue() == id);
            json(ex, ok ? 200 : 404, ok ? "{\"success\":true}" : err("User not found"));
        } else {
            json(ex, 405, err("Method not allowed"));
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  PRODUCTS
    // ═══════════════════════════════════════════════════════════════════════════

    private void handleProducts(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }

        User caller = authUser(ex);
        if (!requireAuth(ex, caller)) return;

        String method = ex.getRequestMethod();
        String path   = ex.getRequestURI().getPath();
        String query  = ex.getRequestURI().getRawQuery();

        if (path.endsWith("/search")) {
            if (!"GET".equals(method)) { json(ex, 405, err("Method not allowed")); return; }
            String q = param(query, "q");
            List<Product> results = new ArrayList<>();
            if (q != null && !q.trim().isEmpty()) {
                results.addAll(service.searchProductByName(q));
                try {
                    int id = Integer.parseInt(q.trim());
                    Product p = service.getProductById(id);
                    if (p != null) {
                        boolean found = false;
                        for (Product r : results) { if (r.getId() == id) { found = true; break; } }
                        if (!found) results.add(0, p);
                    }
                } catch (NumberFormatException ignored) {}
            } else {
                results.addAll(service.getAllProducts());
            }
            json(ex, 200, listJson(results, this::productJson));
            return;
        }

        if (path.endsWith("/quantity")) {
            // PUT/PATCH /api/products/quantity?id=X   body: { quantity, locationId? }
            if (!"PUT".equals(method) && !"PATCH".equals(method)) { json(ex, 405, err("Method not allowed")); return; }
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            String body = readBody(ex);
            int qty, locationId;
            try {
                qty        = Integer.parseInt(jVal(body, "quantity"));
                String loc = jVal(body, "locationId");
                locationId = loc.isEmpty() || "0".equals(loc) ? InventoryService.DEFAULT_WAREHOUSE_ID : Integer.parseInt(loc);
            } catch (Exception e) { json(ex, 400, err("quantity and locationId must be numbers")); return; }
            boolean ok = service.setStock(id, locationId, qty);
            if (ok) { json(ex, 200, productJson(service.getProductById(id))); }
            else    { json(ex, 400, err("Could not adjust stock (check product/location id and qty ≥ 0)")); }
            return;
        }

        if ("GET".equals(method)) {
            json(ex, 200, listJson(service.getAllProducts(), this::productJson));
            return;
        }

        if (!requireAdmin(ex, caller)) return;

        if ("POST".equals(method)) {
            String body = readBody(ex);
            Product p = parseProduct(body);
            if (p == null) { json(ex, 400, err("Invalid request body")); return; }

            int initialQty = 0, initialLoc = InventoryService.DEFAULT_WAREHOUSE_ID;
            try {
                String q = jVal(body, "initialQuantity");
                if (!q.isEmpty()) initialQty = Integer.parseInt(q);
                String l = jVal(body, "initialLocationId");
                if (!l.isEmpty() && !"0".equals(l)) initialLoc = Integer.parseInt(l);
            } catch (Exception ignored) {}

            boolean ok = service.addProduct(p, initialLoc, initialQty);
            if (ok) { json(ex, 201, productJson(service.getProductById(p.getId()))); }
            else    { json(ex, 400, err("Validation failed: price must be ≥ 0")); }

        } else if ("PUT".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            Product p = parseProduct(readBody(ex));
            if (p == null) { json(ex, 400, err("Invalid request body")); return; }
            p.setId(id);
            boolean ok = service.updateProduct(p);
            json(ex, ok ? 200 : 400, ok ? productJson(service.getProductById(id)) : err("Update failed"));

        } else if ("DELETE".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            boolean ok = service.deleteProduct(id);
            json(ex, ok ? 200 : 404, ok ? "{\"success\":true}" : err("Product not found"));

        } else {
            json(ex, 405, err("Method not allowed"));
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  SUPPLIERS
    // ═══════════════════════════════════════════════════════════════════════════

    private void handleSuppliers(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }

        User caller = authUser(ex);
        if (!requireAuth(ex, caller)) return;

        String method = ex.getRequestMethod();
        String query  = ex.getRequestURI().getRawQuery();

        if ("GET".equals(method)) {
            json(ex, 200, listJson(service.getAllSuppliers(), this::supplierJson));
            return;
        }

        if (!requireAdmin(ex, caller)) return;

        if ("POST".equals(method)) {
            Supplier s = parseSupplier(readBody(ex));
            if (s == null) { json(ex, 400, err("Invalid request body")); return; }
            boolean ok = service.addSupplier(s);
            json(ex, ok ? 201 : 400, ok ? supplierJson(s) : err("Validation failed: email must contain @"));
        } else if ("PUT".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            Supplier s = parseSupplier(readBody(ex));
            if (s == null) { json(ex, 400, err("Invalid request body")); return; }
            s.setId(id);
            boolean ok = service.updateSupplier(s);
            json(ex, ok ? 200 : 400, ok ? supplierJson(s) : err("Update failed"));
        } else if ("DELETE".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            boolean ok = service.deleteSupplier(id);
            json(ex, ok ? 200 : 404, ok ? "{\"success\":true}" : err("Supplier not found"));
        } else {
            json(ex, 405, err("Method not allowed"));
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  LOCATIONS  (read: any; write: admin-only)
    // ═══════════════════════════════════════════════════════════════════════════

    private void handleLocations(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }

        User caller = authUser(ex);
        if (!requireAuth(ex, caller)) return;

        String method = ex.getRequestMethod();
        String query  = ex.getRequestURI().getRawQuery();

        if ("GET".equals(method)) {
            json(ex, 200, listJson(service.getAllLocations(), this::locationJson));
            return;
        }

        if (!requireAdmin(ex, caller)) return;

        if ("POST".equals(method)) {
            Location loc = parseLocation(readBody(ex));
            if (loc == null) { json(ex, 400, err("Invalid request body")); return; }
            boolean ok = service.addLocation(loc);
            json(ex, ok ? 201 : 400, ok ? locationJson(loc) : err("Validation failed: name and type='warehouse'|'store' required"));
        } else if ("PUT".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            Location loc = parseLocation(readBody(ex));
            if (loc == null) { json(ex, 400, err("Invalid request body")); return; }
            loc.setId(id);
            boolean ok = service.updateLocation(loc);
            json(ex, ok ? 200 : 400, ok ? locationJson(loc) : err("Update failed"));
        } else if ("DELETE".equals(method)) {
            int id = parseId(query);
            if (id < 0) { json(ex, 400, err("Missing ?id=X")); return; }
            if (id == InventoryService.DEFAULT_WAREHOUSE_ID) {
                json(ex, 400, err("Cannot delete the default warehouse")); return;
            }
            boolean ok = service.deleteLocation(id);
            json(ex, ok ? 200 : 404, ok ? "{\"success\":true}" : err("Location not found or protected"));
        } else {
            json(ex, 405, err("Method not allowed"));
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  STOCK
    //    GET    /api/stock                         — all rows
    //    GET    /api/stock?locationId=X            — filtered by location
    //    GET    /api/stock?productId=Y             — filtered by product
    //    PUT    /api/stock?productId=Y&locationId=X body: { quantity }  (admin)
    //    POST   /api/stock/transfer body: { productId, from, to, quantity } (admin)
    // ═══════════════════════════════════════════════════════════════════════════

    private void handleStock(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }

        User caller = authUser(ex);
        if (!requireAuth(ex, caller)) return;

        String method = ex.getRequestMethod();
        String path   = ex.getRequestURI().getPath();
        String query  = ex.getRequestURI().getRawQuery();

        if (path.endsWith("/transfer")) {
            if (!"POST".equals(method)) { json(ex, 405, err("Method not allowed")); return; }
            if (!requireAdmin(ex, caller)) return;
            String body = readBody(ex);
            int productId, from, to, qty;
            try {
                productId = Integer.parseInt(jVal(body, "productId"));
                from      = Integer.parseInt(jVal(body, "from"));
                to        = Integer.parseInt(jVal(body, "to"));
                qty       = Integer.parseInt(jVal(body, "quantity"));
            } catch (Exception e) { json(ex, 400, err("productId, from, to, quantity required")); return; }
            boolean ok = service.transferStock(productId, from, to, qty);
            json(ex, ok ? 200 : 400, ok ? "{\"success\":true}" : err("Transfer failed (source short, same location, or bad ids)"));
            return;
        }

        if ("GET".equals(method)) {
            String locStr = param(query, "locationId");
            String prodStr = param(query, "productId");
            List<Stock> rows;
            if (locStr != null) {
                try { rows = service.getStockByLocation(Integer.parseInt(locStr)); }
                catch (NumberFormatException e) { json(ex, 400, err("locationId must be numeric")); return; }
            } else if (prodStr != null) {
                try { rows = service.getStockByProduct(Integer.parseInt(prodStr)); }
                catch (NumberFormatException e) { json(ex, 400, err("productId must be numeric")); return; }
            } else {
                rows = service.getAllStock();
            }
            json(ex, 200, listJson(rows, this::stockJson));
            return;
        }

        if ("PUT".equals(method) || "PATCH".equals(method)) {
            if (!requireAdmin(ex, caller)) return;
            int productId, locationId, qty;
            try {
                productId  = Integer.parseInt(param(query, "productId"));
                locationId = Integer.parseInt(param(query, "locationId"));
                qty        = Integer.parseInt(jVal(readBody(ex), "quantity"));
            } catch (Exception e) { json(ex, 400, err("productId, locationId (query) and quantity (body) required")); return; }
            boolean ok = service.setStock(productId, locationId, qty);
            if (ok) { json(ex, 200, stockJson(service.getStock(productId, locationId))); }
            else    { json(ex, 400, err("Could not set stock (check ids and qty ≥ 0)")); }
            return;
        }

        json(ex, 405, err("Method not allowed"));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  INVENTORY LOG
    // ═══════════════════════════════════════════════════════════════════════════

    private void handleInventory(HttpExchange ex) throws IOException {
        corsHeaders(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, ""); return; }
        User caller = authUser(ex);
        if (!requireAuth(ex, caller)) return;
        if (!"GET".equals(ex.getRequestMethod())) { json(ex, 405, err("Method not allowed")); return; }
        json(ex, 200, listJson(service.getAllInventory(), this::inventoryJson));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  JSON SERIALIZERS
    // ═══════════════════════════════════════════════════════════════════════════

    interface JsonFn<T> { String apply(T t); }

    private <T> String listJson(List<T> list, JsonFn<T> fn) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(fn.apply(list.get(i)));
        }
        return sb.append(']').toString();
    }

    private String productJson(Product p) {
        if (p == null) return "null";
        return "{\"id\":"            + p.getId()
             + ",\"name\":\""        + esc(p.getName())    + "\""
             + ",\"price\":"         + p.getPrice()
             + ",\"totalQuantity\":" + p.getTotalQuantity()
             + ",\"supplierId\":"    + p.getSupplierId()
             + "}";
    }

    private String supplierJson(Supplier s) {
        return "{\"id\":"        + s.getId()
             + ",\"name\":\""    + esc(s.getName())    + "\""
             + ",\"contact\":\"" + esc(s.getContact()) + "\""
             + ",\"email\":\""   + esc(s.getEmail())   + "\""
             + "}";
    }

    private String locationJson(Location l) {
        return "{\"id\":"        + l.getId()
             + ",\"name\":\""    + esc(l.getName())    + "\""
             + ",\"type\":\""    + esc(l.getType())    + "\""
             + ",\"address\":\"" + esc(l.getAddress()) + "\""
             + "}";
    }

    private String stockJson(Stock s) {
        if (s == null) return "null";
        return "{\"productId\":"     + s.getProductId()
             + ",\"locationId\":"    + s.getLocationId()
             + ",\"quantity\":"      + s.getQuantity()
             + ",\"productName\":\""  + esc(s.getProductName())  + "\""
             + ",\"locationName\":\"" + esc(s.getLocationName()) + "\""
             + ",\"locationType\":\"" + esc(s.getLocationType()) + "\""
             + "}";
    }

    private String inventoryJson(Inventory inv) {
        return "{\"inventoryId\":"    + inv.getInventoryId()
             + ",\"productId\":"      + inv.getProductId()
             + ",\"locationId\":"     + (inv.getLocationId() == null ? "null" : inv.getLocationId())
             + ",\"delta\":"          + (inv.getDelta()      == null ? "null" : inv.getDelta())
             + ",\"productName\":\""  + esc(inv.getProductName())  + "\""
             + ",\"locationName\":\"" + esc(inv.getLocationName()) + "\""
             + ",\"lastUpdated\":\""  + esc(String.valueOf(inv.getLastUpdated())) + "\""
             + "}";
    }

    private String userJson(User u) {
        return "{\"id\":"         + u.getId()
             + ",\"username\":\"" + esc(u.getUsername()) + "\""
             + ",\"fullName\":\"" + esc(u.getFullName()) + "\""
             + ",\"role\":\""     + esc(u.getRole())     + "\""
             + "}";
    }

    private String err(String msg) { return "{\"error\":\"" + esc(msg) + "\"}"; }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  JSON PARSERS
    // ═══════════════════════════════════════════════════════════════════════════

    private Product parseProduct(String json) {
        try {
            Product p = new Product();
            p.setName(jStr(json, "name"));
            p.setPrice(Double.parseDouble(jVal(json, "price")));
            p.setSupplierId(Integer.parseInt(jVal(json, "supplierId")));
            return p;
        } catch (Exception e) { return null; }
    }

    private Supplier parseSupplier(String json) {
        try {
            Supplier s = new Supplier();
            s.setName   (jStr(json, "name"));
            s.setContact(jStr(json, "contact"));
            s.setEmail  (jStr(json, "email"));
            return s;
        } catch (Exception e) { return null; }
    }

    private Location parseLocation(String json) {
        try {
            Location l = new Location();
            l.setName   (jStr(json, "name"));
            l.setType   (jStr(json, "type"));
            l.setAddress(jStr(json, "address"));
            return l;
        } catch (Exception e) { return null; }
    }

    private String jStr(String json, String key) {
        int ki = json.indexOf("\"" + key + "\"");
        if (ki < 0) return "";
        int ci = json.indexOf(':', ki);
        int q1 = json.indexOf('"', ci + 1);
        if (q1 < 0) return "";
        int q2 = q1 + 1;
        while (q2 < json.length()) {
            char c = json.charAt(q2);
            if (c == '"' && json.charAt(q2 - 1) != '\\') break;
            q2++;
        }
        return json.substring(q1 + 1, q2)
                   .replace("\\\"", "\"")
                   .replace("\\\\", "\\")
                   .replace("\\n", "\n")
                   .replace("\\t", "\t");
    }

    private String jVal(String json, String key) {
        int ki = json.indexOf("\"" + key + "\"");
        if (ki < 0) return "";
        int ci = json.indexOf(':', ki) + 1;
        while (ci < json.length() && (json.charAt(ci) == ' ' || json.charAt(ci) == '\t')) ci++;
        int end = ci;
        while (end < json.length() && json.charAt(end) != ',' && json.charAt(end) != '}') end++;
        return json.substring(ci, end).trim();
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  HTTP PLUMBING
    // ═══════════════════════════════════════════════════════════════════════════

    private String readBody(HttpExchange ex) throws IOException {
        InputStream is = ex.getRequestBody();
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = is.read(chunk)) != -1) buf.write(chunk, 0, n);
        return buf.toString("UTF-8");
    }

    private void json(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private void respond(HttpExchange ex, int status, String body) throws IOException {
        if (body == null || body.isEmpty()) {
            ex.sendResponseHeaders(status, -1);
            ex.getResponseBody().close();
        } else {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        }
    }

    private void corsHeaders(HttpExchange ex) {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin",  "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private String param(String query, String key) {
        if (query == null) return null;
        for (String kv : query.split("&")) {
            String[] parts = kv.split("=", 2);
            if (parts.length == 2 && key.equals(parts[0])) {
                try { return java.net.URLDecoder.decode(parts[1], "UTF-8"); }
                catch (Exception e) { return parts[1]; }
            }
        }
        return null;
    }

    private int parseId(String query) {
        String s = param(query, "id");
        if (s == null) return -1;
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { return -1; }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  PAGES / STATIC FILES
    // ═══════════════════════════════════════════════════════════════════════════

    private void serveRoot(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { respond(ex, 405, ""); return; }
        String p = ex.getRequestURI().getPath();
        if ("/".equals(p) || "/index.html".equals(p)) { servePage(ex, "web/index.html"); return; }
        respond(ex, 404, "Not found");
    }

    private void servePage(HttpExchange ex, String relPath) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { respond(ex, 405, ""); return; }
        Path file = Paths.get(relPath);
        if (!Files.exists(file)) {
            byte[] msg = ("<h1>Missing " + relPath + "</h1>").getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            ex.sendResponseHeaders(500, msg.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(msg); }
            return;
        }
        byte[] html = Files.readAllBytes(file);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, html.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(html); }
    }

    private void serveStatic(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { respond(ex, 405, ""); return; }
        String uriPath = ex.getRequestURI().getPath();
        String rel;
        if (uriPath.startsWith("/assets/"))      rel = "web" + uriPath;
        else if (uriPath.startsWith("/static/")) rel = "web/" + uriPath.substring(8);
        else                                     rel = uriPath.substring(1);

        if (rel.contains("..")) { respond(ex, 400, "Bad path"); return; }

        Path file = Paths.get(rel);
        if (!Files.exists(file) || Files.isDirectory(file)) { respond(ex, 404, ""); return; }
        byte[] bytes = Files.readAllBytes(file);
        String ct;
        if      (rel.endsWith(".js"))    ct = "application/javascript; charset=UTF-8";
        else if (rel.endsWith(".css"))   ct = "text/css; charset=UTF-8";
        else if (rel.endsWith(".woff2")) ct = "font/woff2";
        else if (rel.endsWith(".mp4"))   ct = "video/mp4";
        else if (rel.endsWith(".png"))   ct = "image/png";
        else if (rel.endsWith(".jpg")||rel.endsWith(".jpeg")) ct = "image/jpeg";
        else if (rel.endsWith(".svg"))   ct = "image/svg+xml";
        else                             ct = "application/octet-stream";
        ex.getResponseHeaders().set("Content-Type", ct);
        ex.getResponseHeaders().set("Cache-Control", "public, max-age=3600");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }
}
