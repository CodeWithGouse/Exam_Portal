import java.sql.*;
import java.util.*;

public class ExamDAO {

  public List<Question> questions(int exam) throws SQLException {
    List<Question> list = new ArrayList<>();
    String sql = "SELECT prompt,a,b,c,d,correct FROM questions WHERE exam_id=?";
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, exam);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          String[] options = {
            rs.getString("a"), rs.getString("b"), rs.getString("c"), rs.getString("d")
          };
          int key = "ABCD".indexOf(rs.getString("correct"));
          list.add(new Question(rs.getString("prompt"), options, key));
        }
      }
    }
    Collections.shuffle(list);
    return list;
  }

  public List<Object[]> subjects() throws SQLException {
    List<Object[]> list = new ArrayList<>();
    try (Connection conn = DBConnection.getConnection();
        Statement st = conn.createStatement();
        ResultSet rs = st.executeQuery("SELECT id,title FROM subjects ORDER BY id")) {
      while (rs.next()) list.add(new Object[] {rs.getInt("id"), rs.getString("title")});
    }
    return list;
  }

  public void addSubject(String title) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement("INSERT INTO subjects(title) VALUES(?)")) {
      ps.setString(1, title);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public void rename(int id, String title) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement("UPDATE subjects SET title=? WHERE id=?")) {
      ps.setString(1, title);
      ps.setInt(2, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public void removeSubject(int id) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement("DELETE FROM subjects WHERE id=?")) {
      ps.setInt(1, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public List<Object[]> exams(boolean publishedOnly) throws SQLException {
    String sql =
        "SELECT e.id,s.title,e.title,e.minutes_allowed,e.pass_percent,e.published, (SELECT COUNT(*)"
            + " FROM questions WHERE exam_id=e.id) FROM exams e JOIN subjects s ON"
            + " e.subject_id=s.id";
    if (publishedOnly)
      sql += " WHERE e.published=1 AND EXISTS(SELECT 1 FROM questions WHERE exam_id=e.id)";

    List<Object[]> list = new ArrayList<>();
    try (Connection conn = DBConnection.getConnection();
        Statement st = conn.createStatement();
        ResultSet rs = st.executeQuery(sql + " ORDER BY e.id")) {
      while (rs.next())
        list.add(
            new Object[] {
              rs.getInt(1),
              rs.getString(2),
              rs.getString(3),
              rs.getInt(4),
              rs.getInt(5),
              rs.getBoolean(6),
              rs.getInt(7)
            });
    }
    return list;
  }

  public void saveExam(int id, int subject, String title, int minutes, int pass, boolean live)
      throws SQLException {
    String sql =
        "INSERT INTO exams(subject_id,title,minutes_allowed,pass_percent,published)"
            + " VALUES(?,?,?,?,?)";
    if (id != 0)
      sql =
          "UPDATE exams SET subject_id=?,title=?,minutes_allowed=?,pass_percent=?,published=? WHERE"
              + " id=?";
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, subject);
      ps.setString(2, title);
      ps.setInt(3, minutes);
      ps.setInt(4, pass);
      ps.setBoolean(5, live);
      if (id != 0) ps.setInt(6, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public void toggle(int id) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps =
            conn.prepareStatement("UPDATE exams SET published=NOT published WHERE id=?")) {
      ps.setInt(1, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public void removeExam(int id) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement("DELETE FROM exams WHERE id=?")) {
      ps.setInt(1, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public List<Object[]> questionBank(int exam) throws SQLException {
    List<Object[]> list = new ArrayList<>();
    String sql = "SELECT id,prompt,a,b,c,d,correct FROM questions WHERE exam_id=?";
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setInt(1, exam);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next())
          list.add(
              new Object[] {
                rs.getInt(1),
                rs.getString(2),
                rs.getString(3),
                rs.getString(4),
                rs.getString(5),
                rs.getString(6),
                rs.getString(7)
              });
      }
    }
    return list;
  }

  public void removeQuestion(int exam, int id) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps =
            conn.prepareStatement("DELETE FROM questions WHERE exam_id=? AND id=?")) {
      ps.setInt(1, exam);
      ps.setInt(2, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }

  public void saveQuestion(int exam, int id, String prompt, String[] options, String key)
      throws SQLException {
    String sql = "INSERT INTO questions(prompt,a,b,c,d,correct,exam_id) VALUES(?,?,?,?,?,?,?)";
    if (id != 0)
      sql = "UPDATE questions SET prompt=?,a=?,b=?,c=?,d=?,correct=? WHERE exam_id=? AND id=?";
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setString(1, prompt);
      ps.setString(2, options[0]);
      ps.setString(3, options[1]);
      ps.setString(4, options[2]);
      ps.setString(5, options[3]);
      ps.setString(6, key);
      ps.setInt(7, exam);
      if (id != 0) ps.setInt(8, id);
      if (ps.executeUpdate() == 0) throw new SQLException("No matching record. Check the ID.");
    }
  }
}
