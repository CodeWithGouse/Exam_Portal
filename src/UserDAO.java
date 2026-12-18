import java.security.*;
import java.sql.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class UserDAO {
  public boolean firstRun() throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        Statement st = conn.createStatement();
        ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM portal_users WHERE admin_flag=1")) {
      rs.next();
      return rs.getInt(1) == 0;
    }
  }

  static String email(String value) {
    String s = value.trim().toLowerCase(Locale.ROOT);
    if (!s.matches("[a-z0-9._+%-]+@[a-z0-9.-]+[.][a-z]{2,}") || s.length() > 180)
      throw new IllegalArgumentException("Enter a valid email address.");
    return s;
  }

  public void register(String name, String address, String password, boolean admin)
      throws Exception {
    if (name.isBlank() || password.length() < 8 || password.isBlank())
      throw new IllegalArgumentException(
          "Enter your name and a password of at least 8 characters.");
    if (admin && !firstRun()) throw new IllegalStateException("Administrator already configured.");
    byte[] salt = new byte[16];
    new SecureRandom().nextBytes(salt);
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps =
            conn.prepareStatement(
                "INSERT INTO portal_users(full_name,email,secret,admin_flag) VALUES(?,?,?,?)")) {
      ps.setString(1, name.trim());
      ps.setString(2, email(address));
      ps.setString(3, hash(password, salt));
      ps.setBoolean(4, admin);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public User login(String address, String password) throws Exception {
    String sql = "SELECT * FROM portal_users WHERE email=? AND active=1";
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement statement = conn.prepareStatement(sql)) {
      statement.setString(1, email(address));
      try (ResultSet result = statement.executeQuery()) {
        if (result.next()) {
          String saved = result.getString("secret");
          if (matches(password, saved)) {
            return new User(
                result.getInt("id"),
                result.getString("full_name"),
                result.getBoolean("admin_flag"));
          }
        }
      }
    }
    throw new IllegalArgumentException(
        "Check your email and password or ask the admin to enable your account.");
  }

  static boolean matches(String password, String saved) throws Exception {
    byte[] salt = HexFormat.of().parseHex(saved.substring(0, 32));
    String check = hash(password, salt);
    return MessageDigest.isEqual(check.getBytes(), saved.getBytes());
  }

  static String hash(String password, byte[] salt) throws Exception {
    PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 600000, 256);
    try {
      byte[] key =
          SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      return HexFormat.of().formatHex(salt) + ":" + HexFormat.of().formatHex(key);
    } finally {
      spec.clearPassword();
    }
  }

  public List<Object[]> students() throws SQLException {
    List<Object[]> list = new ArrayList<>();
    try (Connection conn = DBConnection.getConnection();
        Statement st = conn.createStatement();
        ResultSet rs =
            st.executeQuery(
                "SELECT id,full_name,email,active FROM portal_users WHERE admin_flag=0")) {
      while (rs.next())
        list.add(
            new Object[] {
              rs.getInt("id"),
              rs.getString("full_name"),
              rs.getString("email"),
              rs.getBoolean("active")
            });
    }
    return list;
  }

  public void edit(int id, String name, String address) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps =
            conn.prepareStatement(
                "UPDATE portal_users SET full_name=?,email=? WHERE id=? AND admin_flag=0")) {
      ps.setString(1, name);
      ps.setString(2, email(address));
      ps.setInt(3, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public void toggle(int id) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps =
            conn.prepareStatement(
                "UPDATE portal_users SET active=NOT active WHERE id=? AND admin_flag=0")) {
      ps.setInt(1, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }
}
