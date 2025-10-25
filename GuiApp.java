import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.RowFilter;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * DMS Phase 3 - Maintenance Shop GUI
 */
public class GuiApp extends JFrame {

    // Table model and table
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Phone", "Name", "Address", "Email"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(tableModel);

    // Search field
    private final JTextField searchField = new JTextField(18);

    // Data store
    private final CustomerStore store = new CustomerStore();

    // Log area
    private final JTextArea log = new JTextArea(6, 100);

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GuiApp().setVisible(true));
    }

    public GuiApp() {
        super("Maintenance Shop");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1020, 720);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8,8));

        Color appBg = new Color(246,249,250);
        getContentPane().setBackground(appBg);

        table.setFillsViewportHeight(true);
        table.setFont(new Font("TimesNewRoman", Font.ITALIC, 12));
        table.setBackground(Color.WHITE);
        table.setRowSorter(sorter);

        log.setEditable(false);
        log.setBackground(Color.WHITE);

        setJMenuBar(buildMenuBar());
        add(buildToolbar(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(new JScrollPane(log), BorderLayout.SOUTH);

        installSearchUI();
        refreshTable();

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { doExit(); }
        });
    }

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();
        JMenu ops = new JMenu("Operations");
        ops.add(mi("Load From CSV...", e -> onLoadCsv()));
        ops.addSeparator();
        ops.add(mi("Refresh", e -> refreshTable()));
        JMenuItem findItem = mi("Find…", e -> onFind());
        findItem.setAccelerator(KeyStroke.getKeyStroke(
                java.awt.event.KeyEvent.VK_F,
                java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        ops.add(findItem);
        ops.addSeparator();
        ops.add(mi("Add Record...", e -> onAdd()));
        ops.add(mi("Update Selected...", e -> onUpdateSelected()));
        ops.add(mi("Delete Selected", e -> onDeleteSelected()));
        ops.add(mi("Export All to CSV...", e -> onExportAllCSV()));
        ops.addSeparator();
        ops.add(mi("Exit", e -> doExit()));
        bar.add(ops);
        return bar;
    }

    private JToolBar buildToolbar() {
        JToolBar tb = new JToolBar();
        tb.setFloatable(false);
        tb.add(btn("Load CSV", e -> onLoadCsv()));
        tb.add(btn("Refresh", e -> refreshTable()));
        tb.addSeparator();
        tb.add(btn("Add", e -> onAdd()));
        tb.add(btn("Update", e -> onUpdateSelected()));
        tb.add(btn("Delete", e -> onDeleteSelected()));
        tb.add(btn("Export All", e -> onExportAllCSV()));
        tb.addSeparator();
        tb.add(btn("Exit", e -> doExit()));
        tb.add(Box.createHorizontalGlue());
        tb.add(new JLabel("Search: "));
        tb.add(searchField);
        JButton clearBtn = new JButton("✕");
        clearBtn.setToolTipText("Clear search");
        clearBtn.addActionListener(e -> searchField.setText(""));
        tb.add(clearBtn);
        return tb;
    }

    private JMenuItem mi(String text, java.awt.event.ActionListener a) {
        JMenuItem m = new JMenuItem(text);
        m.addActionListener(a);
        return m;
    }

    private JButton btn(String text, java.awt.event.ActionListener a) {
        JButton b = new JButton(text);
        b.addActionListener(a);
        return b;
    }

    // Live search setup
    private void installSearchUI() {
        searchField.setToolTipText("Search (filters all columns) — press Ctrl+F to focus");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void update() {
                String text = searchField.getText();
                if (text == null || text.isBlank()) {
                    sorter.setRowFilter(null);
                } else {
                    RowFilter<DefaultTableModel,Object> rf = new RowFilter<>() {
                        public boolean include(Entry<? extends DefaultTableModel, ? extends Object> entry) {
                            String needle = text.toLowerCase();
                            for (int i = 0; i < entry.getValueCount(); i++) {
                                Object v = entry.getValue(i);
                                if (v != null && v.toString().toLowerCase().contains(needle)) return true;
                            }
                            return false;
                        }
                    };
                    sorter.setRowFilter(rf);
                }
            }
            public void insertUpdate(DocumentEvent e) { update(); }
            public void removeUpdate(DocumentEvent e) { update(); }
            public void changedUpdate(DocumentEvent e) { update(); }
        });

        KeyStroke findKs = KeyStroke.getKeyStroke(
                java.awt.event.KeyEvent.VK_F,
                java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()
        );
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(findKs, "focusSearch");
        getRootPane().getActionMap().put("focusSearch", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                onFind();
            }
        });
    }

    private void onFind() {
        searchField.requestFocusInWindow();
        searchField.selectAll();
    }

    private void onLoadCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select CSV file to load");
        int res = chooser.showOpenDialog(this);
        if (res != JFileChooser.APPROVE_OPTION) { log("Load canceled"); return; }
        File file = chooser.getSelectedFile();
        if (file == null || !file.exists() || !file.isFile()) { warn("Invalid file. Choose an existing CSV."); return; }
        try {
            int n = loadCsvIntoStore(file.toPath());
            log("Loaded " + n + " record(s) from " + file.getName());
            refreshTable();
        } catch (Exception ex) {
            warn("Failed to load: " + ex.getMessage());
            ex.printStackTrace();
        }
    }

    private void refreshTable() {
        tableModel.setRowCount(0);
        List<Customer> all = store.listAll();
        for (Customer c : all) {
            tableModel.addRow(new Object[]{
                    safe(c.getPhoneNumber()),
                    safe(c.getName()),
                    safe(c.getAddress()),
                    safe(c.getEmail())
            });
        }
        log("Table refreshed. Rows=" + tableModel.getRowCount());
    }

    private void onAdd() {
        Customer c = CustomerDialogs.showCustomerDialog(this, null);
        if (c == null) return;
        if (store.getByPhone(c.getPhoneNumber()) != null) { warn("A customer with that phone already exists."); return; }
        boolean ok = store.insert(c);
        if (!ok) { warn("Insert failed."); return; }
        log("Added: " + c.getName());
        refreshTable();
    }

    private void onUpdateSelected() {
        int row = table.getSelectedRow();
        if (row < 0) { warn("Select a row to update."); return; }
        int modelRow = table.convertRowIndexToModel(row);
        String originalPhone = String.valueOf(tableModel.getValueAt(modelRow, 0));
        Customer current = (Customer) store.getByPhone(originalPhone);
        if (current == null) { warn("Record not found."); return; }
        Customer updated = CustomerDialogs.showCustomerDialog(this, current);
        if (updated == null) return;

        if (updated.getPhoneNumber().equals(originalPhone)) {
            store.delete(originalPhone);
            boolean ok = store.insert(updated);
            if (!ok) { warn("Update failed."); return; }
        } else {
            if (store.getByPhone(updated.getPhoneNumber()) != null) { warn("Another record already uses that phone."); return; }
            store.delete(originalPhone);
            boolean ok = store.insert(updated);
            if (!ok) { warn("Update failed after phone change."); return; }
        }
        log("Updated: " + updated.getName());
        refreshTable();
    }

    private void onDeleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0) { warn("Select a row to delete."); return; }
        int modelRow = table.convertRowIndexToModel(row);
        String phone = String.valueOf(tableModel.getValueAt(modelRow, 0));
        int ans = JOptionPane.showConfirmDialog(this, "Delete record with phone " + phone + "?",
                "Confirm Delete", JOptionPane.OK_CANCEL_OPTION);
        if (ans != JOptionPane.OK_OPTION) return;
        boolean removed = store.delete(phone);
        if (!removed) { warn("Nothing deleted (not found)."); return; }
        log("Deleted phone=" + phone);
        refreshTable();
    }

    private void onExportAllCSV() {
        try {
            if (store.size() <= 0) {
                warn("Nothing to export (store is empty). Load or add records first.");
                log("[Warn] Export aborted: store is empty");
                return;
            }

            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Save All Rows as CSV");
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("CSV Files", "csv"));

            int res = chooser.showSaveDialog(this);
            if (res != JFileChooser.APPROVE_OPTION) {
                log("[Info] Export canceled by user.");
                return;
            }

            File f = chooser.getSelectedFile();
            if (f == null) {
                warn("No file selected.");
                log("[Warn] Export aborted: selected file was null.");
                return;
            }

            String outPath = f.getName().toLowerCase().endsWith(".csv")
                    ? f.getAbsolutePath() : f.getAbsolutePath() + ".csv";

            if (new File(outPath).exists()) {
                int ans = JOptionPane.showConfirmDialog(
                        this,
                        "File exists. Overwrite?\n" + outPath,
                        "Confirm Overwrite",
                        JOptionPane.OK_CANCEL_OPTION
                );
                if (ans != JOptionPane.OK_OPTION) {
                    log("[Info] Export aborted: user declined overwrite.");
                    return;
                }
            }

            String status = store.saveToCsv(outPath);
            log(status + " -> " + outPath);

            if (status.startsWith("[OK]")) {
                JOptionPane.showMessageDialog(
                        this,
                        status + "\n Saved to: \n" + outPath,
                        "Export Complete",
                        JOptionPane.INFORMATION_MESSAGE
                );
            } else {
                warn("Export reported a problem:\n" + status + "\nPath: " + outPath);
            }
        } catch (Throwable t) {
            warn("Export failed: " + t.getMessage());
            t.printStackTrace();
            log("[Error] Export threw: " + t);
        }
    }

    private void doExit() {
        int ans = JOptionPane.showConfirmDialog(this, "Are you sure you want to exit?", "Exit",
                JOptionPane.OK_CANCEL_OPTION);
        if (ans == JOptionPane.OK_OPTION) { dispose(); System.exit(0); }
    }

    private int loadCsvIntoStore(Path path) throws Exception {
        int before = store.size();
        String status = store.loadFromCsv(path.toString());
        log(status);
        int after = store.size();
        return Math.max(0, after - before);
    }

    @SuppressWarnings("unused")
    private static boolean looksLikeHeader(String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        return lower.contains("phone") && lower.contains("name");
    }

    private void log(String s) { log.append(s + "\n"); }

    private void warn(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Notice", JOptionPane.WARNING_MESSAGE);
    }

    @SuppressWarnings("unused")
    private String prompt(String label) { return JOptionPane.showInputDialog(this, label); }

    private static String safe(String s) { return s == null ? "" : s; }

    static final class CustomerDialogs {
        private CustomerDialogs() {}

        public static Customer showCustomerDialog(Component parent, Customer existing) {
            JTextField phone = new JTextField(existing == null ? "" : safe(existing.getPhoneNumber()));
            JTextField name = new JTextField(existing == null ? "" : safe(existing.getName()));
            JTextField address = new JTextField(existing == null ? "" : safe(existing.getAddress()));
            JTextField email = new JTextField(existing == null ? "" : safe(existing.getEmail()));

            JPanel panel = new JPanel(new GridLayout(0,1,6,6));
            panel.setBorder(new EmptyBorder(10,10,10,10));
            panel.add(new JLabel("Phone (10-15 digits):")); panel.add(phone);
            panel.add(new JLabel("Name:")); panel.add(name);
            panel.add(new JLabel("Address:")); panel.add(address);
            panel.add(new JLabel("Email:")); panel.add(email);

            while (true) {
                int result = JOptionPane.showConfirmDialog(parent, panel,
                        existing == null ? "Add Customer" : "Update Customer",
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                if (result != JOptionPane.OK_OPTION) return null;

                String ph = phone.getText().trim();
                if (!allDigits(ph) || ph.length() < 10 || ph.length() > 15) {
                    JOptionPane.showMessageDialog(parent, "Phone must be 10-15 digits.", "Invalid", JOptionPane.WARNING_MESSAGE);
                    continue;
                }
                String nm = name.getText().trim();
                if (nm.isEmpty()) {
                    JOptionPane.showMessageDialog(parent, "Name is required.", "Invalid", JOptionPane.WARNING_MESSAGE);
                    continue;
                }
                String ad = address.getText().trim();
                if (ad.isEmpty()) {
                    JOptionPane.showMessageDialog(parent, "Address is required.", "Invalid", JOptionPane.WARNING_MESSAGE);
                    continue;
                }
                String em = email.getText().trim();
                return new Customer(ph, nm, ad, em);
            }
        }

        private static boolean allDigits(String s) {
            if (s == null) return false;
            for (int i=0;i<s.length();i++){
                if (!Character.isDigit(s.charAt(i))) return false;
            }
            return true;
        }

        private static String safe(String s) { return s == null ? "" : s; }
    }
}