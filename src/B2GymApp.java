import java.sql.*;
import java.sql.Date;
import java.util.Scanner;
import java.util.*;
public class B2GymApp {
    private static final String URL      = "jdbc:db2://winter2026-comp421.cs.mcgill.ca:50000/COMP421";
    private static final String USER     = System.getenv("SOCSUSER");
    private static final String PASSWORD = System.getenv("SOCSPASSWD");

    public static void main(String[] args) {
        Connection con = null;
        Scanner sc = new Scanner(System.in);
        try {
            DriverManager.registerDriver(new com.ibm.db2.jcc.DB2Driver());
            con = DriverManager.getConnection(URL, USER, PASSWORD);
            con.setAutoCommit(false);
            System.out.println("Connected to DB2 database COMP421 successfully.");

            boolean running = true;
            while (running) {
                printMenu();
                int choice = getIntInput(sc, "Please Enter Your Option (1-6): ");
                switch (choice) {
                    case 1:
                        lookupMemberTransactions(con, sc);
                        break;
                    case 2:
                        enrollMemberInService(con, sc);
                        break;
                    case 3:
                        logEquipmentMaintenance(con, sc);
                        break;
                    case 4:
                        addNewStaffMember(con, sc);
                        break;
                    case 5:
                        executeMonthlyVIPAudit(con, sc);
                        break;
                    case 6:
                        running = false;
                        System.out.println("Terminating application...");
                        break;
                    default:
                        System.out.println("Invalid option. Please enter 1-6.");
                }
            }

        } catch (SQLException e) {
            System.err.println("\n Database Message: " + e.getMessage());
            System.err.println("SQLState: " + e.getSQLState());
        } finally {
            try {
                if (con != null && !con.isClosed()) {
                    con.rollback();
                    con.close();
                }
                if (sc != null) sc.close();
                System.out.println("Connection closed.");
            } catch (SQLException e) {
                System.err.println("Error closing connection: " + e.getMessage());
            }
        }
    }

    private static void printMenu() {
        System.out.println("\n--- McGill B2 Gym Management System ---");
        System.out.println("1. Look Up Member Transactions");
        System.out.println("2. Enroll Member in a Service");
        System.out.println("3. Process Equipment Maintenance Log");
        System.out.println("4. Add New Staff Member");
        System.out.println("5. Run Monthly VIP Audit");
        System.out.println("6. Quit");
    }

    private static void lookupMemberTransactions(Connection con, Scanner sc) throws SQLException {
        System.out.println("\n--- Feature 1: Look Up Member Transactions ---");
        int mID = getIntInput(sc, "Enter Member ID: ");

        // Statement 1: verify the member exists
        String memberSql = "SELECT firstName, lastName, email FROM Members WHERE mID = ?";
        try (PreparedStatement ps = con.prepareStatement(memberSql)) {
            ps.setInt(1, mID);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                System.out.println("No member found with ID " + mID + ".");
                return;
            }
            System.out.printf("\nMember: %s %s  |  Email: %s%n",
                    rs.getString("firstName"), rs.getString("lastName"),
                    rs.getString("email"));
        }

        // Statement 2: list all transactions
        String txSql =
                "SELECT tID, dateTime, totalAmount " +
                        "FROM Transactions " +
                        "WHERE mID = ? " +
                        "ORDER BY dateTime DESC";
        try (PreparedStatement ps = con.prepareStatement(txSql)) {
            ps.setInt(1, mID);
            ResultSet rs = ps.executeQuery();
            System.out.printf("%-10s %-25s %-12s%n", "TxID", "Date/Time", "Amount ($)");
            System.out.println("-".repeat(50));
            boolean any = false;
            while (rs.next()) {
                any = true;
                System.out.printf("%-10d %-25s %-12.2f%n",
                        rs.getInt("tID"),
                        rs.getString("dateTime"),
                        rs.getDouble("totalAmount"));
            }
            if (!any) System.out.println("  (no transactions found)");
        }

        // Statement 3: lifetime total
        String totalSql =
                "SELECT COALESCE(SUM(totalAmount), 0) AS grandTotal " +
                        "FROM Transactions WHERE mID = ?";
        try (PreparedStatement ps = con.prepareStatement(totalSql)) {
            ps.setInt(1, mID);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                System.out.printf("%nLifetime Total Spent: $%.2f%n",
                        rs.getDouble("grandTotal"));
            }
        }
    }

    private static void enrollMemberInService(Connection con, Scanner sc) throws SQLException {
        System.out.println("\n--- Feature 2: Enroll Member in a Service ---");
        int mID = getIntInput(sc, "Enter Member ID: ");

        // Verify member exists
        String checkMember = "SELECT firstName FROM Members WHERE mID = ?";
        try (PreparedStatement ps = con.prepareStatement(checkMember)) {
            ps.setInt(1, mID);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                System.out.println("Member ID " + mID + " not found.");
                return;
            }
            System.out.println("Member found: " + rs.getString("firstName"));
        }

        // Sub-menu of available services
        String servicesSql =
                "SELECT o.sku, o.name, o.basePrice, o.category " +
                        "FROM Offerings o " +
                        "JOIN Services s ON o.sku = s.sku " +
                        "ORDER BY o.category, o.name";

        System.out.println("\nAvailable Services:");
        System.out.printf("%-6s %-30s %-12s %-15s%n", "No.", "Name", "Price ($)", "Category");
        System.out.println("-".repeat(66));

        List<String> skus  = new ArrayList<>();
        List<Double> prices = new ArrayList<>();

        try (PreparedStatement ps = con.prepareStatement(servicesSql);
             ResultSet rs = ps.executeQuery()) {
            int idx = 1;
            while (rs.next()) {
                skus.add(rs.getString("sku"));
                prices.add(rs.getDouble("basePrice"));
                System.out.printf("%-6d %-30s %-12.2f %-15s%n",
                        idx++,
                        rs.getString("name"),
                        rs.getDouble("basePrice"),
                        rs.getString("category"));
            }
        }

        if (skus.isEmpty()) {
            System.out.println("No services currently available.");
            return;
        }

        int serviceChoice = getIntInput(sc,
                "Select a service (1-" + skus.size() + ") or 0 to cancel: ");
        if (serviceChoice < 1 || serviceChoice > skus.size()) {
            System.out.println("Cancelled.");
            return;
        }

        String chosenSku   = skus.get(serviceChoice - 1);
        double chosenPrice = prices.get(serviceChoice - 1);

        // Verify admin exists
        int adminID = getIntInput(sc, "Enter Admin Staff ID processing this transaction: ");
        String checkAdmin =
                "SELECT s.sID FROM Staff s JOIN Admins a ON s.sID = a.sID WHERE s.sID = ?";
        try (PreparedStatement ps = con.prepareStatement(checkAdmin)) {
            ps.setInt(1, adminID);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                System.out.println("Staff ID " + adminID + " is not a valid Admin.");
                return;
            }
        }

        // Auto-generate Transaction ID
        int newTxID = 1;
        String getMaxID = "SELECT COALESCE(MAX(tID), 0) + 1 AS nextID FROM Transactions";
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(getMaxID)) {
            if (rs.next()) newTxID = rs.getInt("nextID");
        }

        // Insert new Transaction
        String insertTx =
                "INSERT INTO Transactions (tID, dateTime, totalAmount, mID, admin_sID) " +
                        "VALUES (?, CURRENT TIMESTAMP, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(insertTx)) {
            ps.setInt(1, newTxID);
            ps.setDouble(2, chosenPrice);
            ps.setInt(3, mID);
            ps.setInt(4, adminID);
            ps.executeUpdate();
        }

        // Link transaction to the Offering
        String insertContains = "INSERT INTO Contains (tID, sku, quantity) VALUES (?, ?, 1)";
        try (PreparedStatement ps = con.prepareStatement(insertContains)) {
            ps.setInt(1, newTxID);
            ps.setString(2, chosenSku);
            ps.executeUpdate();
        }

        con.commit();
        System.out.printf("%nSuccess! Member %d enrolled in service SKU '%s' (Transaction ID: %d, Amount: $%.2f).%n",
                mID, chosenSku, newTxID, chosenPrice);
    }

    private static void logEquipmentMaintenance(Connection con, Scanner sc) throws SQLException {
        System.out.println("\n--- Feature 3: Process Equipment Maintenance Log ---");

        // List all equipment so user can see serial numbers
        String listSql = "SELECT serialNumber, machineType, status FROM Equipment ORDER BY machineType";
        System.out.printf("%-15s %-25s %-20s%n", "Serial Number", "Machine Type", "Status");
        System.out.println("-".repeat(62));
        try (PreparedStatement ps = con.prepareStatement(listSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                System.out.printf("%-15s %-25s %-20s%n",
                        rs.getString("serialNumber"),
                        rs.getString("machineType"),
                        rs.getString("status"));
            }
        }

        sc.nextLine();
        System.out.print("\nEnter Serial Number of equipment: ");
        String serial = sc.nextLine().trim();

        // Verify equipment exists
        String checkEq = "SELECT machineType FROM Equipment WHERE serialNumber = ?";
        try (PreparedStatement ps = con.prepareStatement(checkEq)) {
            ps.setString(1, serial);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                System.out.println("Equipment with serial '" + serial + "' not found.");
                return;
            }
            System.out.println("Equipment: " + rs.getString("machineType"));
        }

        // Verify admin exists
        int adminID = getIntInput(sc, "Enter Admin Staff ID performing maintenance: ");
        String checkAdmin =
                "SELECT s.sID FROM Staff s JOIN Admins a ON s.sID = a.sID WHERE s.sID = ?";
        try (PreparedStatement ps = con.prepareStatement(checkAdmin)) {
            ps.setInt(1, adminID);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                System.out.println("Staff ID " + adminID + " is not a valid Admin.");
                return;
            }
        }

        sc.nextLine();
        System.out.print("Enter maintenance notes: ");
        String notes = sc.nextLine().trim();

        // Statement 1: insert maintenance record
        String insertMaint =
                "INSERT INTO Maintains (admin_sID, serialNumber, maintenanceDate, notes) " +
                        "VALUES (?, ?, CURRENT TIMESTAMP, ?)";
        try (PreparedStatement ps = con.prepareStatement(insertMaint)) {
            ps.setInt(1, adminID);
            ps.setString(2, serial);
            ps.setString(3, notes);
            ps.executeUpdate();
        }

        // Statement 2: update equipment status
        String updateStatus =
                "UPDATE Equipment SET status = 'Under Maintenance' WHERE serialNumber = ?";
        try (PreparedStatement ps = con.prepareStatement(updateStatus)) {
            ps.setString(1, serial);
            ps.executeUpdate();
        }

        con.commit();
        System.out.println("Maintenance log recorded and equipment status updated to 'Under Maintenance'.");
    }


    private static void addNewStaffMember(Connection con, Scanner sc) throws SQLException {
        System.out.println("\n--- Feature 4: Add New Staff Member ---");

        sc.nextLine();
        System.out.print("First Name: ");
        String firstName = sc.nextLine().trim();
        System.out.print("Last Name: ");
        String lastName = sc.nextLine().trim();

        double salary = getDoubleInput(sc, "Salary: ");
        sc.nextLine();

        System.out.print("Hire Date (YYYY-MM-DD): ");
        String hireDateStr = sc.nextLine().trim();
        java.sql.Date hireDate;
        try {
            hireDate = Date.valueOf(hireDateStr);
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid date format. Use YYYY-MM-DD.");
            return;
        }

        System.out.println("\nRole:");
        System.out.println("  1. Trainer");
        System.out.println("  2. Admin");
        int roleChoice = getIntInput(sc, "Select role (1 or 2): ");
        if (roleChoice != 1 && roleChoice != 2) {
            System.out.println("Invalid role selection.");
            return;
        }

        // Auto-generate Staff ID
        int newSID = 1;
        String getMaxSID = "SELECT COALESCE(MAX(sID), 0) + 1 AS nextID FROM Staff";
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(getMaxSID)) {
            if (rs.next()) newSID = rs.getInt("nextID");
        }

        // Insert into Staff
        String insertStaff =
                "INSERT INTO Staff (sID, firstName, lastName, salary, hireDate) " +
                        "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(insertStaff)) {
            ps.setInt(1, newSID);
            ps.setString(2, firstName);
            ps.setString(3, lastName);
            ps.setDouble(4, salary);
            ps.setDate(5, hireDate);
            ps.executeUpdate();
        }

        if (roleChoice == 1) {
            sc.nextLine();
            System.out.print("Expertise area: ");
            String expertise = sc.nextLine().trim();
            int certLevel = getIntInput(sc, "Certification Level (integer): ");

            String insertTrainer =
                    "INSERT INTO Trainers (sID, expertise, certificationLevel) VALUES (?, ?, ?)";
            try (PreparedStatement ps = con.prepareStatement(insertTrainer)) {
                ps.setInt(1, newSID);
                ps.setString(2, expertise);
                ps.setInt(3, certLevel);
                ps.executeUpdate();
            }
            System.out.printf("%nTrainer '%s %s' added with Staff ID %d.%n",
                    firstName, lastName, newSID);
        } else {
            sc.nextLine();
            System.out.print("Office Location: ");
            String officeLocation = sc.nextLine().trim();
            System.out.print("Access Level (e.g., L1, L2): ");
            String accessLevel = sc.nextLine().trim();

            String insertAdmin =
                    "INSERT INTO Admins (sID, officeLocation, accessLevel) VALUES (?, ?, ?)";
            try (PreparedStatement ps = con.prepareStatement(insertAdmin)) {
                ps.setInt(1, newSID);
                ps.setString(2, officeLocation);
                ps.setString(3, accessLevel);
                ps.executeUpdate();
            }
            System.out.printf("%nAdmin '%s %s' added with Staff ID %d.%n",
                    firstName, lastName, newSID);
        }

        con.commit();
    }

    private static void executeMonthlyVIPAudit(Connection con, Scanner sc) throws SQLException {
        System.out.println("\n--- Feature 5: Run Monthly VIP Audit ---");
        System.out.println("Promoting members whose total spending exceeds a threshold...");

        double threshold = getDoubleInput(sc, "Enter spending threshold ($): ");

        // Call the stored procedure
        String callSql = "CALL PROMOTE_HIGH_SPENDERS(?)";
        try (CallableStatement cs = con.prepareCall(callSql)) {
            cs.setDouble(1, threshold);
            cs.execute();
            System.out.println("Stored procedure executed successfully.");
        }

        con.commit();

    // Display resulting VIP Members table matching the threshold
        System.out.println("\nVIP Members meeting the $" + threshold + " threshold:");
        String selectVip =
                "SELECT v.mID, m.firstName, m.lastName, v.totalSpent, v.rewardPoints, v.promotionDate " +
                        "FROM VIP_Members v " +
                        "JOIN Members m ON v.mID = m.mID " +
                        "WHERE v.totalSpent >= ? " +
                        "ORDER BY v.totalSpent DESC";

        try (PreparedStatement ps = con.prepareStatement(selectVip)) {
            ps.setDouble(1, threshold);
            try (ResultSet rs = ps.executeQuery()) {
                System.out.printf("%-6s %-20s %-12s %-10s %-14s%n",
                        "mID", "Name", "Total Spent", "Points", "Promotion Date");
                System.out.println("-".repeat(65));
                boolean any = false;
                while (rs.next()) {
                    any = true;
                    System.out.printf("%-6d %-20s $%-11.2f %-10d %-14s%n",
                            rs.getInt("mID"),
                            rs.getString("firstName") + " " + rs.getString("lastName"),
                            rs.getDouble("totalSpent"),
                            rs.getInt("rewardPoints"),
                            rs.getString("promotionDate"));
                }
                if (!any) System.out.println("  (no VIP members meet the threshold)");
            }
        }
    }

    private static int getIntInput(Scanner sc, String prompt) {
        System.out.print(prompt);
        while (!sc.hasNextInt()) {
            System.out.print("Invalid input — please enter an integer: ");
            sc.next();
        }
        return sc.nextInt();
    }

    private static double getDoubleInput(Scanner sc, String prompt) {
        System.out.print(prompt);
        while (!sc.hasNextDouble()) {
            System.out.print("Invalid input — please enter a number: ");
            sc.next();
        }
        return sc.nextDouble();
    }
}