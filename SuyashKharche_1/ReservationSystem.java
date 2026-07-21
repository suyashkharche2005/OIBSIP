/*

 *  HOW TO RUN
 *  ----------
 *  1. Download the SQLite JDBC driver jar (Maven coordinates below) and put
 *     it on your classpath. Example file name: sqlite-jdbc-3.45.0.0.jar
 *
 *
 *
 *  2. Compile:
 *       javac ReservationSystem.java
 *
 *  3. Run (Windows classpath separator is ";", Linux/Mac is ":"):
 *       java -cp .:sqlite-jdbc-3.45.0.0.jar ReservationSystem        (Linux/Mac)
 *       java -cp .;sqlite-jdbc-3.45.0.0.jar ReservationSystem        (Windows)
 *
 *  4. A file named "reservation.db" will be created automatically in the
 *     working directory the first time you run the app, pre-loaded with:
 *       - a default login  ->  username: admin   password: admin123
 *       - a handful of sample trains (see DBHelper.initializeDatabase)

 */

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;


public class ReservationSystem {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(AppFrame::new);
    }
}


class DBHelper {

    private static final String DB_URL = "jdbc:sqlite:reservation.db";

    /** Opens a fresh connection. Caller is responsible for closing it. */
    static Connection connect() throws SQLException {
        return DriverManager.getConnection(DB_URL);
    }

    /** Creates tables (if they don't exist yet) and seeds demo data. */
    static void initializeDatabase() {
        String usersTable =
                "CREATE TABLE IF NOT EXISTS users (" +
                "  username TEXT PRIMARY KEY," +
                "  password TEXT NOT NULL" +
                ")";

        String trainsTable =
                "CREATE TABLE IF NOT EXISTS trains (" +
                "  train_number INTEGER PRIMARY KEY," +
                "  train_name TEXT NOT NULL" +
                ")";

        String reservationsTable =
                "CREATE TABLE IF NOT EXISTS reservations (" +
                "  pnr TEXT PRIMARY KEY," +
                "  passenger_name TEXT NOT NULL," +
                "  train_number INTEGER NOT NULL," +
                "  train_name TEXT NOT NULL," +
                "  class_type TEXT NOT NULL," +
                "  journey_date TEXT NOT NULL," +
                "  source TEXT NOT NULL," +
                "  destination TEXT NOT NULL," +
                "  booking_time TEXT NOT NULL" +
                ")";

        try (Connection conn = connect(); Statement st = conn.createStatement()) {
            st.execute(usersTable);
            st.execute(trainsTable);
            st.execute(reservationsTable);

            // Seed a default login if the users table is empty.
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) AS cnt FROM users")) {
                if (rs.next() && rs.getInt("cnt") == 0) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO users (username, password) VALUES (?, ?)")) {
                        ps.setString(1, "admin");
                        ps.setString(2, "admin123");
                        ps.executeUpdate();
                    }
                }
            }

            // Seed sample trains if the trains table is empty.
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) AS cnt FROM trains")) {
                if (rs.next() && rs.getInt("cnt") == 0) {
                    String insertTrain = "INSERT INTO trains (train_number, train_name) VALUES (?, ?)";
                    try (PreparedStatement ps = conn.prepareStatement(insertTrain)) {
                        Object[][] demoTrains = {
                                {12001, "Shatabdi Express"},
                                {12002, "Rajdhani Express"},
                                {12951, "Mumbai Rajdhani"},
                                {16031, "Andaman Express"},
                                {22691, "Rajdhani SF Express"}
                        };
                        for (Object[] t : demoTrains) {
                            ps.setInt(1, (Integer) t[0]);
                            ps.setString(2, (String) t[1]);
                            ps.executeUpdate();
                        }
                    }
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null,
                    "Database initialization failed:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Returns true if the username/password pair matches a row in users. */
    static boolean validateLogin(String username, String password) {
        String sql = "SELECT 1 FROM users WHERE username = ? AND password = ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null, "Login check failed:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /** Looks up a train name from its number. Returns null if not found. */
    static String getTrainName(int trainNumber) {
        String sql = "SELECT train_name FROM trains WHERE train_number = ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, trainNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString("train_name");
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null, "Train lookup failed:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
        return null;
    }

    /**
     * Inserts a new reservation and returns the generated PNR,
     * or null if the insert failed.
     */
    static String bookTicket(String passengerName, int trainNumber, String trainName,
                              String classType, String journeyDate, String source,
                              String destination) {
        String pnr = generatePnr();
        String sql = "INSERT INTO reservations " +
                "(pnr, passenger_name, train_number, train_name, class_type, journey_date, " +
                " source, destination, booking_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pnr);
            ps.setString(2, passengerName);
            ps.setInt(3, trainNumber);
            ps.setString(4, trainName);
            ps.setString(5, classType);
            ps.setString(6, journeyDate);
            ps.setString(7, source);
            ps.setString(8, destination);
            ps.setString(9, new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            ps.executeUpdate();
            return pnr;
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null, "Booking failed:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
            return null;
        }
    }

    /** Fetches a reservation by PNR, or null if it doesn't exist. */
    static Reservation fetchReservation(String pnr) {
        String sql = "SELECT * FROM reservations WHERE pnr = ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pnr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Reservation r = new Reservation();
                    r.pnr = rs.getString("pnr");
                    r.passengerName = rs.getString("passenger_name");
                    r.trainNumber = rs.getInt("train_number");
                    r.trainName = rs.getString("train_name");
                    r.classType = rs.getString("class_type");
                    r.journeyDate = rs.getString("journey_date");
                    r.source = rs.getString("source");
                    r.destination = rs.getString("destination");
                    r.bookingTime = rs.getString("booking_time");
                    return r;
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null, "Fetch failed:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
        return null;
    }

    /** Deletes a reservation by PNR. Returns true if a row was removed. */
    static boolean cancelReservation(String pnr) {
        String sql = "DELETE FROM reservations WHERE pnr = ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pnr);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null, "Cancellation failed:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /** Generates a reasonably-unique 10-digit numeric PNR string. */
    private static String generatePnr() {
        long base = System.currentTimeMillis() % 10_000_000_000L; // last 10 digits
        return String.format("%010d", base);
    }
}

/** Simple data holder for a reservation row. */
class Reservation {
    String pnr, passengerName, trainName, classType, journeyDate, source, destination, bookingTime;
    int trainNumber;
}


class AppFrame extends JFrame {

    static final String CARD_LOGIN = "LOGIN";
    static final String CARD_MENU = "MENU";
    static final String CARD_BOOK = "BOOK";
    static final String CARD_CANCEL = "CANCEL";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardPanel = new JPanel(cardLayout);

    AppFrame() {
        super("Online Train Reservation System");

        DBHelper.initializeDatabase();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(560, 480);
        setMinimumSize(new Dimension(480, 420));
        setLocationRelativeTo(null);

        cardPanel.add(new LoginPanel(this), CARD_LOGIN);
        cardPanel.add(new MenuPanel(this), CARD_MENU);
        cardPanel.add(new ReservationPanel(this), CARD_BOOK);
        cardPanel.add(new CancellationPanel(this), CARD_CANCEL);

        add(cardPanel);
        showCard(CARD_LOGIN);
        setVisible(true);
    }

    void showCard(String name) {
        cardLayout.show(cardPanel, name);
    }

    /** Called by ReservationPanel/CancellationPanel just before they're shown,
     *  so each screen starts with a blank form. */
    void refreshCard(String name) {
        for (Component c : cardPanel.getComponents()) {
            if (name.equals(CARD_BOOK) && c instanceof ReservationPanel) {
                ((ReservationPanel) c).resetForm();
            }
            if (name.equals(CARD_CANCEL) && c instanceof CancellationPanel) {
                ((CancellationPanel) c).resetForm();
            }
        }
        showCard(name);
    }
}


class LoginPanel extends JPanel {

    private final JTextField usernameField = new JTextField(16);
    private final JPasswordField passwordField = new JPasswordField(16);

    LoginPanel(AppFrame app) {
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(20, 20, 20, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Train Reservation System - Login");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        add(title, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 0; gbc.gridy = 1;
        add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        add(passwordField, gbc);

        JButton loginBtn = new JButton("Login");
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        add(loginBtn, gbc);

        JLabel hint = new JLabel("(demo login  ->  admin / admin123)");
        hint.setFont(hint.getFont().deriveFont(Font.ITALIC, 11f));
        gbc.gridy = 4;
        add(hint, gbc);

        ActionListener doLogin = e -> {
            String user = usernameField.getText().trim();
            String pass = new String(passwordField.getPassword());

            if (user.isEmpty() || pass.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Username and password are required.",
                        "Validation Error", JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (DBHelper.validateLogin(user, pass)) {
                usernameField.setText("");
                passwordField.setText("");
                app.showCard(AppFrame.CARD_MENU);
            } else {
                JOptionPane.showMessageDialog(this, "Access denied: invalid username or password.",
                        "Login Failed", JOptionPane.ERROR_MESSAGE);
                passwordField.setText("");
            }
        };

        loginBtn.addActionListener(doLogin);
        passwordField.addActionListener(doLogin); // allow Enter key to submit
    }
}


class MenuPanel extends JPanel {

    MenuPanel(AppFrame app) {
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(20, 20, 20, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Main Menu");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
        gbc.gridx = 0; gbc.gridy = 0;
        add(title, gbc);

        JButton bookBtn = new JButton("Book a Ticket");
        JButton cancelBtn = new JButton("Cancel a Ticket (by PNR)");
        JButton logoutBtn = new JButton("Logout");

        gbc.gridy = 1; add(bookBtn, gbc);
        gbc.gridy = 2; add(cancelBtn, gbc);
        gbc.gridy = 3; add(logoutBtn, gbc);

        bookBtn.addActionListener(e -> app.refreshCard(AppFrame.CARD_BOOK));
        cancelBtn.addActionListener(e -> app.refreshCard(AppFrame.CARD_CANCEL));
        logoutBtn.addActionListener(e -> app.showCard(AppFrame.CARD_LOGIN));
    }
}


class ReservationPanel extends JPanel {

    private final JTextField passengerNameField = new JTextField(18);
    private final JTextField trainNumberField = new JTextField(18);
    private final JTextField trainNameField = new JTextField(18);
    private final JComboBox<String> classTypeBox = new JComboBox<>(
            new String[]{"Sleeper", "AC 3 Tier", "AC 2 Tier", "AC 1st Class", "General"});
    private final JTextField dateField = new JTextField(18);
    private final JTextField sourceField = new JTextField(18);
    private final JTextField destinationField = new JTextField(18);

    ReservationPanel(AppFrame app) {
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(20, 20, 20, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("Book a Ticket");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        add(title, gbc);
        gbc.gridwidth = 1;

        int row = 1;
        row = addRow(gbc, row, "Passenger Name:", passengerNameField);
        row = addRow(gbc, row, "Train Number:", trainNumberField);

        trainNameField.setEditable(false);
        row = addRow(gbc, row, "Train Name (auto):", trainNameField);

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Class Type:"), gbc);
        gbc.gridx = 1; add(classTypeBox, gbc);
        row++;

        row = addRow(gbc, row, "Date of Journey (yyyy-MM-dd):", dateField);
        row = addRow(gbc, row, "Source Station:", sourceField);
        row = addRow(gbc, row, "Destination Station:", destinationField);

        // Auto-populate train name when the train number field loses focus.
        trainNumberField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                lookupTrainName();
            }
        });
        // Also refresh on Enter for convenience.
        trainNumberField.addActionListener(e -> lookupTrainName());

        JButton bookBtn = new JButton("Book Ticket");
        JButton backBtn = new JButton("Back to Menu");

        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 1;
        add(bookBtn, gbc);
        gbc.gridx = 1;
        add(backBtn, gbc);

        bookBtn.addActionListener(e -> handleBooking());
        backBtn.addActionListener(e -> app.showCard(AppFrame.CARD_MENU));
    }

    private int addRow(GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridx = 0; gbc.gridy = row;
        add(new JLabel(label), gbc);
        gbc.gridx = 1;
        add(field, gbc);
        return row + 1;
    }

    private void lookupTrainName() {
        String numText = trainNumberField.getText().trim();
        if (numText.isEmpty()) {
            trainNameField.setText("");
            return;
        }
        if (!numText.matches("\\d+")) {
            trainNameField.setText("");
            return; // not numeric yet; validation on submit will flag it
        }
        int num = Integer.parseInt(numText);
        String name = DBHelper.getTrainName(num);
        trainNameField.setText(name != null ? name : "Unknown train number");
    }

    private void handleBooking() {
        String passengerName = passengerNameField.getText().trim();
        String trainNumberText = trainNumberField.getText().trim();
        String classType = (String) classTypeBox.getSelectedItem();
        String dateText = dateField.getText().trim();
        String source = sourceField.getText().trim();
        String destination = destinationField.getText().trim();

        // --- Validation -----------------------------------------------------
        if (passengerName.isEmpty() || trainNumberText.isEmpty() || dateText.isEmpty()
                || source.isEmpty() || destination.isEmpty()) {
            JOptionPane.showMessageDialog(this, "All fields are required.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!trainNumberText.matches("\\d+")) {
            JOptionPane.showMessageDialog(this, "Train number must be numeric.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int trainNumber = Integer.parseInt(trainNumberText);

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setLenient(false);
        try {
            sdf.parse(dateText);
        } catch (ParseException ex) {
            JOptionPane.showMessageDialog(this,
                    "Date of journey must be a valid date in yyyy-MM-dd format.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String trainName = DBHelper.getTrainName(trainNumber);
        if (trainName == null) {
            JOptionPane.showMessageDialog(this,
                    "No train found with number " + trainNumber + ".\n" +
                            "Try one of the demo numbers: 12001, 12002, 12951, 16031, 22691.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // --- Save to database -------------------------------------------
        String pnr = DBHelper.bookTicket(passengerName, trainNumber, trainName,
                classType, dateText, source, destination);

        if (pnr == null) {
            return; // DBHelper already showed an error dialog
        }

        String details = String.format(
                "Booking Confirmed!%n%n" +
                "PNR: %s%n" +
                "Passenger: %s%n" +
                "Train: %d - %s%n" +
                "Class: %s%n" +
                "Date of Journey: %s%n" +
                "From: %s%n" +
                "To: %s",
                pnr, passengerName, trainNumber, trainName, classType, dateText, source, destination);

        JOptionPane.showMessageDialog(this, details, "Reservation Successful",
                JOptionPane.INFORMATION_MESSAGE);

        resetForm();
    }

    /** Clears all fields; called each time this screen is shown. */
    void resetForm() {
        passengerNameField.setText("");
        trainNumberField.setText("");
        trainNameField.setText("");
        classTypeBox.setSelectedIndex(0);
        dateField.setText("");
        sourceField.setText("");
        destinationField.setText("");
    }
}


class CancellationPanel extends JPanel {

    private final JTextField pnrField = new JTextField(18);
    private final JTextArea detailsArea = new JTextArea(9, 30);
    private final JButton cancelBtn = new JButton("Confirm Cancellation");

    private Reservation currentReservation; // result of the last successful fetch

    CancellationPanel(AppFrame app) {
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(20, 20, 20, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("Cancel a Ticket");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 3;
        add(title, gbc);
        gbc.gridwidth = 1;

        gbc.gridy = 1;
        gbc.gridx = 0; add(new JLabel("PNR Number:"), gbc);
        gbc.gridx = 1; add(pnrField, gbc);
        JButton fetchBtn = new JButton("Fetch");
        gbc.gridx = 2; add(fetchBtn, gbc);

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setBorder(BorderFactory.createTitledBorder("Booking Details"));
        JScrollPane scrollPane = new JScrollPane(detailsArea);
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 3;
        gbc.fill = GridBagConstraints.BOTH;
        add(scrollPane, gbc);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridwidth = 1;

        cancelBtn.setEnabled(false);
        JButton backBtn = new JButton("Back to Menu");

        gbc.gridx = 0; gbc.gridy = 3;
        add(cancelBtn, gbc);
        gbc.gridx = 1;
        add(backBtn, gbc);

        fetchBtn.addActionListener(e -> handleFetch());
        pnrField.addActionListener(e -> handleFetch()); // Enter key shortcut
        cancelBtn.addActionListener(e -> handleCancel());
        backBtn.addActionListener(e -> app.showCard(AppFrame.CARD_MENU));
    }

    private void handleFetch() {
        String pnr = pnrField.getText().trim();
        currentReservation = null;
        cancelBtn.setEnabled(false);

        if (pnr.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a PNR number.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Reservation r = DBHelper.fetchReservation(pnr);
        if (r == null) {
            detailsArea.setText("No booking found for PNR: " + pnr);
            return;
        }

        currentReservation = r;
        detailsArea.setText(String.format(
                "PNR: %s%n" +
                "Passenger: %s%n" +
                "Train: %d - %s%n" +
                "Class: %s%n" +
                "Date of Journey: %s%n" +
                "From: %s%n" +
                "To: %s%n" +
                "Booked On: %s",
                r.pnr, r.passengerName, r.trainNumber, r.trainName, r.classType,
                r.journeyDate, r.source, r.destination, r.bookingTime));

        cancelBtn.setEnabled(true);
    }

    private void handleCancel() {
        if (currentReservation == null) return;

        int choice = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to cancel booking " + currentReservation.pnr + "?",
                "Confirm Cancellation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (choice != JOptionPane.YES_OPTION) return;

        boolean removed = DBHelper.cancelReservation(currentReservation.pnr);
        if (removed) {
            JOptionPane.showMessageDialog(this, "Booking cancelled successfully.",
                    "Cancelled", JOptionPane.INFORMATION_MESSAGE);
            resetForm();
        } else {
            JOptionPane.showMessageDialog(this,
                    "Could not cancel the booking. It may have already been removed.",
                    "Cancellation Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Clears all fields; called each time this screen is shown. */
    void resetForm() {
        pnrField.setText("");
        detailsArea.setText("");
        currentReservation = null;
        cancelBtn.setEnabled(false);
    }
}
