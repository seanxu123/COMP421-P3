import java.sql.*;

public class TestConn {
    private static final String url = "";
    private static final String user = "";
    private static final String password = "";

    public static void main(String[] args) {
        try (Connection con = DriverManager.getConnection(url, user, password)) {
            System.out.println("Connection Success! You are ready to code.");
        } catch (SQLException e) {
            System.out.println("Connection Failed!");
            e.printStackTrace();
        }
    }
}