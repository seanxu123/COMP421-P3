import java.sql.*;
import java.util.Scanner;

public class B2GymApp {
    // Database credentials
    private static final String url = "";
    private static final String user = "";
    private static final String password = "";

    public static void main(String[] args) {
        Connection con = null;
        Scanner sc = new Scanner(System.in);

        try {
            // Load the Driver and Establish Connection
            DriverManager.registerDriver(new com.ibm.db2.jcc.DB2Driver());
            con = DriverManager.getConnection(url, user, password);
            System.out.println("Connected to DB2 database COMP421 successfully.");

            boolean running = true;
            while (running) {
                printMenu();
                int choice = getIntInput(sc, "Please Enter Your Option (1-6): ");

                switch (choice) {
                    case 1:
                        featureOne(con, sc);
                        break;
                    case 2:
                        featureTwo(con, sc);
                        break;
//                    case 3:
//                        featureThree(con, sc);
//                        break;
//                    case 4:
//                        featureFour(con, sc);
//                        break;
//                    case 5:
//                        featureFive(con, sc);
//                        break;
                    case 6:
                        running = false;
                        System.out.println("Terminating application...");
                        break;
                    default:
                        System.out.println("Invalid option. Try again.");
                }
            }

        } catch (SQLException e) {
            System.err.println("Database Error: " + e.getMessage());
            System.err.println("SQLState: " + e.getSQLState());
        } finally {
            // Ensure connection closes even if an error occurs
            try {
                if (con != null) con.close();
                if (sc != null) sc.close();
                System.out.println("Connection closed.");
            } catch (SQLException e) {
                System.err.println("Error closing connection: " + e.getMessage());
            }
        }
    }

    private static void printMenu() {
        System.out.println("\n--- McGill B2 Gym Management Main Menu ---");
        System.out.println("1. Look Up Member Transactions");
        System.out.println("2. Enroll Member in Service (Sub-menu example)");
        System.out.println("3. Process Equipment Maintenance");
        System.out.println("4. Add New Staff Member");
        System.out.println("5. Run Monthly VIP Audit");
        System.out.println("6. Quit");
    }

    // --- SKELETON METHODS FOR YOUR TEAMMATE ---

    private static void featureOne(Connection con, Scanner sc) throws SQLException {
        System.out.print("Enter Member ID: ");
        int mID = sc.nextInt();
        // Teammate will implement PreparedStatement here
        System.out.println("Feature 1 executed for Member: " + mID);
    }

    private static void featureTwo(Connection con, Scanner sc) throws SQLException {
        // Example of the "Sub-menu created from a database query" requirement
        System.out.println("Available Services:");
        // 1. Teammate: SELECT sku, name FROM Offerings WHERE category = 'Service'
        // 2. Print options
        // 3. Prompt user for selection
        System.out.println("Feature 2 (Sub-menu) logic goes here.");
    }

    // ... featureThree, featureFour, featureFive follow the same pattern ...

    // Handle non-integer menu inputs without crashing
    private static int getIntInput(Scanner sc, String prompt) {
        System.out.print(prompt);
        while (!sc.hasNextInt()) {
            System.out.println("Error: Input is not an integer. Please Enter Your Option (1-6):");
            sc.next();
        }
        return sc.nextInt();
    }
}