import java.sql.*;

public class DBConnection {
  private static final String URL =
      "jdbc:mysql://localhost:3306/examination_portal?createDatabaseIfNotExist=true";
  private static final String USER = "root";
  private static final String PASSWORD = ""; // Enter your local MySQL password here.

  public static Connection getConnection() throws SQLException {
    try {
      Class.forName("com.mysql.cj.jdbc.Driver");
      return DriverManager.getConnection(URL, USER, PASSWORD);
    } catch (ClassNotFoundException e) {
      throw new SQLException("Add mysql-connector-j.jar to the Eclipse build path.", e);
    }
  }
}
