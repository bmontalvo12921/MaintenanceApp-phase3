import java.io.*;
import java.util.*;

/**
 *
 * - Load from CSV file
 * Status message
 *
 */
public class CustomerStore {

    private final Map<String, Customer> byPhone = new LinkedHashMap<>();

    // Main requirements

    public boolean insert(Customer c) {
        if (!isValidNew(c)) return false;
        String key = normalizePhone(c.getPhoneNumber());
        c.setPhoneNumber(key);
        byPhone.put(key, c);
        return true;
    }

    public Customer find(String phoneInput) {
        return byPhone.get(normalizePhone(phoneInput));
    }

    public boolean update(Customer c) {
        if (!isValidExisting(c)) return false;
        String key = normalizePhone(c.getPhoneNumber());
        if (!byPhone.containsKey(key)) return false;
        c.setPhoneNumber(key);
        byPhone.put(key, c);
        return true;
    }

    public boolean delete(String phoneInput) {
        return byPhone.remove(normalizePhone(phoneInput)) != null;
    }

    public List<Customer> listAll() {
        List<Customer> list = new ArrayList<>(byPhone.values());
        list.sort(new Comparator<Customer>() {
            @Override public int compare(Customer a, Customer b) {
                String an = a.getName() == null ? "" : a.getName().toLowerCase();
                String bn = b.getName() == null ? "" : b.getName().toLowerCase();
                int cmp = an.compareTo(bn);
                if (cmp != 0) return cmp;
                String ap = a.getPhoneNumber() == null ? "" : a.getPhoneNumber();
                String bp = b.getPhoneNumber() == null ? "" : b.getPhoneNumber();
                return ap.compareTo(bp);
            }
        });
        return list;
    }

    public int size() { return byPhone.size(); }

    public boolean exists(String phoneInput) {
        return byPhone.containsKey(normalizePhone(phoneInput));
    }

    // Files
    public String loadFromCsv(String path) { return loadFromFile(path); }
    public String saveToCsv(String path) { return saveToFile(path); }

    // File Loader

    /**
     * Load customers from a CSV file
     * Returns a status message.
     */
    public String loadFromFile(String path) {
        int loaded = 0, skipped = 0, duplicates = 0;
        if (path == null || path.trim().isEmpty()) return "[Error] Path cannot be blank.";

        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            boolean headerProcessed = false;
            Character sep = null;

            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                if (sep == null) sep = detectDelimiter(line);

                if (!headerProcessed) {
                    String expect = (sep == '|')
                            ? "phonenumber|name|address|email"
                            : "phonenumber,name,address,email";
                    if (line.toLowerCase().startsWith(expect)) {
                        headerProcessed = true;
                        continue;
                    }
                }

                List<String> fields;
                if (sep == '|') {
                    String[] cols = line.split("\\|", -1);
                    if (cols.length != 4) { skipped++; continue; }
                    fields = Arrays.asList(cols);
                } else { // CSV
                    List<String> cols = parseCsvLine(line);
                    if (cols.size() != 4) { skipped++; continue; }
                    fields = cols;
                }

                String phone = fields.get(0).trim();
                String name  = fields.get(1).trim();
                String addr  = fields.get(2).trim();
                String email = fields.get(3).trim();

                if (!isValidPhone(phone) || !isValidName(name) || !isValidAddress(addr) || !isValidEmail(email)) {
                    skipped++; continue;
                }

                String key = normalizePhone(phone);
                if (key.isEmpty()) { skipped++; continue; }
                if (byPhone.containsKey(key)) { duplicates++; continue; }

                byPhone.put(key, new Customer(key, name, addr, email)); // store normalized phone
                loaded++;
            }

            return "[OK] Loaded: " + loaded + " | Duplicates: " + duplicates + " | Skipped: " + skipped + " | Total: " + size();

        } catch (FileNotFoundException e) {
            return "[Error] File not found: " + path;
        } catch (IOException e) {
            return "[Error] " + e.getMessage();
        }
    }

    /**
     * Save customers to file
     */
    // CSV File
    public String saveToFile(String path) {
        if (path == null || path.trim().isEmpty()) return "[Error] Path cannot be blank.";
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(path))) {
            bw.write("PhoneNumber,Name,Address,Email");
            bw.newLine();
            for (Customer c : listAll()) {
                String row =
                        toCsv(safe(c.getPhoneNumber())) + "," +
                                toCsv(safe(c.getName()))        + "," +
                                toCsv(safe(c.getAddress()))      + "," +
                                toCsv(safe(c.getEmail()));
                bw.write(row);
                bw.newLine();
            }
            bw.flush();
            return "[OK] Saved CSV: " + path + " (" + size() + " customers)";
        } catch (IOException e) {
            return "[Error] " + e.getMessage();
        }
    }

    private char detectDelimiter(String line) {
        if (line.indexOf('|') >= 0) return '|';
        if (line.indexOf(',') >= 0) return ',';
        return '|'; // default
    }

    private List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"'); i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                out.add(cur.toString()); cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        out.add(cur.toString());
        return out;
    }

    //validators
    private boolean isValidNew(Customer c) {
        if (c == null) return false;
        if (!isValidPhone(c.getPhoneNumber())) return false;
        if (!isValidName(c.getName())) return false;
        if (!isValidAddress(c.getAddress())) return false;
        if (!isValidEmail(c.getEmail())) return false;
        String key = normalizePhone(c.getPhoneNumber());
        return !byPhone.containsKey(key);
    }

    private boolean isValidExisting(Customer c) {
        if (c == null) return false;
        if (!isValidPhone(c.getPhoneNumber())) return false;
        if (!isValidName(c.getName())) return false;
        if (!isValidAddress(c.getAddress())) return false;
        if (!isValidEmail(c.getEmail())) return false;
        return true;
    }

    private String normalizePhone(String s) {
        if (s == null) return "";
        String digits = s.replaceAll("[^0-9]", "");
        if (digits.length() < 10) return "";
        String last10 = digits.substring(digits.length() - 10);
        return "1" + last10;
    }

    // Numbers only
    boolean isValidPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return false;
        String digits = phone.replaceAll("[^0-9]", "");
        return digits.length() >= 10;
    }

    // name validation
    private boolean isValidName(String name) {
        if (name == null) return false;
        String n = name.trim();
        if (n.isEmpty() || n.length() > 50) return false;
        return n.matches("[A-Za-z0-9][A-Za-z0-9 .'()\\-]{0,49}");
    }

    // 100 character limit
    public boolean isValidAddress(String addr) {
        if (addr == null) return false; // address is now required
        String a = addr.trim();
        if (a.isEmpty()) return false;  // required: no blank
        if (a.length() > 100) return false;
        return a.indexOf('|') < 0;
    }

    // 100 character can be nulled
    boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) return true; // allow blank
        String e = email.trim();
        if (e.length() > 100) return false;
        if (e.indexOf('|') >= 0) return false;
        int at = e.indexOf('@');
        int dot = e.lastIndexOf('.');
        return at > 0 && dot > at + 1 && dot < e.length() - 1;
    }
    private String safe(String s) {
        return s == null ? "" : s.replace("\r"," ").replace("\n"," ").trim();
    }

    private String toCsv(String s) {
        if (s == null) s = "";
        boolean needsQuotes = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
        if (needsQuotes) {
            s = s.replace("\"", "\"\"");
            return "\"" + s + "\"";
        }
        return s;
    }

    public Object getByPhone(String phoneNumber) {
        return byPhone.get(phoneNumber);
    }
}
