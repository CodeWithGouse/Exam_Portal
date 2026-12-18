import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

public class ResultDAO {
  public int submit(User user, int exam, int pass, List<Question> list, int[] answers)
      throws Exception {
    if (user.admin || list.isEmpty() || answers.length != list.size())
      throw new IllegalArgumentException("Invalid attempt.");
    int score = 0;
    for (int i = 0; i < answers.length; i++) {
      Question question = list.get(i);
      if (answers[i] == question.correct) {
        score++;
      }
    }
    // Save the attempt and all answers together, or undo the entire save.

    try (Connection conn = DBConnection.getConnection()) {
      conn.setAutoCommit(false);
      String sql =
          "INSERT INTO attempts(student_id,exam_id,points,total,pass_percent) VALUES(?,?,?,?,?)";
      try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
        ps.setInt(1, user.id);
        ps.setInt(2, exam);
        ps.setInt(3, score);
        ps.setInt(4, list.size());
        ps.setInt(5, pass);
        ps.executeUpdate();
        int attempt;
        try (ResultSet rs = ps.getGeneratedKeys()) {
          if (!rs.next()) throw new SQLException("Unable to get attempt ID.");
          attempt = rs.getInt(1);
        }
        try (PreparedStatement answer =
            conn.prepareStatement("INSERT INTO responses VALUES(?,?,?,?,?)")) {
          for (int i = 0; i < list.size(); i++) {
            Question q = list.get(i);
            answer.setInt(1, attempt);
            answer.setInt(2, i + 1);
            answer.setString(3, q.prompt);
            answer.setString(4, q.label(answers[i]));
            answer.setString(5, q.label(q.correct));
            answer.executeUpdate();
          }
        }
        conn.commit();
      } catch (Exception ex) {
        conn.rollback();
        throw ex;
      }
    }
    return score;
  }

  private List<Object[]> report(String sql, int... ids) throws SQLException {
    try (Connection conn = DBConnection.getConnection();
        PreparedStatement ps = conn.prepareStatement(sql)) {
      for (int i = 0; i < ids.length; i++) ps.setInt(i + 1, ids[i]);
      try (ResultSet rs = ps.executeQuery()) {
        List<Object[]> rows = new ArrayList<>();
        int columns = rs.getMetaData().getColumnCount();
        while (rs.next()) {
          Object[] row = new Object[columns];
          for (int i = 0; i < columns; i++) row[i] = rs.getObject(i + 1);
          rows.add(row);
        }
        return rows;
      }
    }
  }

  static final String JOINS =
      " FROM attempts t JOIN exams e ON e.id=t.exam_id JOIN subjects s ON s.id=e.subject_id JOIN"
          + " portal_users u ON u.id=t.student_id ";

  public List<Object[]> stats(User user) throws SQLException {
    String fields =
        "SELECT"
            + " u.email,s.title,e.title,COUNT(*),SUM(t.points),SUM(t.total),ROUND(AVG(t.pct),2),MIN(t.pct),MAX(t.pct)";
    String group = " GROUP BY u.email,s.title,e.title ORDER BY 1,2,3";
    return user.admin
        ? report(fields + JOINS + group)
        : report(fields + JOINS + " WHERE t.student_id=?" + group, user.id);
  }

  public List<Object[]> history(User user) throws SQLException {
    String sql =
        "SELECT"
            + " t.id,u.email,s.title,e.title,t.submitted,t.points,t.total,t.pct,IF(t.points*100>=t.pass_percent*t.total,'Pass','Fail')"
            + JOINS;
    if (user.admin) return report(sql + " ORDER BY t.id DESC");
    return report(sql + " WHERE t.student_id=? ORDER BY t.id DESC", user.id);
  }

  public List<Object[]> answers(int id, User user) throws SQLException {
    String sql =
        "SELECT position_no,prompt,chosen,expected FROM responses JOIN attempts ON"
            + " attempts.id=attempt_id WHERE attempt_id=?";
    if (user.admin) return report(sql + " ORDER BY position_no", id);
    return report(sql + " AND student_id=? ORDER BY position_no", id, user.id);
  }

  public List<Object[]> totals(User user) throws SQLException {
    String sql =
        "SELECT"
            + " s.title,COUNT(*),SUM(t.points),SUM(t.total),ROUND(AVG(t.pct),2),MIN(t.pct),MAX(t.pct)"
            + JOINS;
    if (user.admin) return report(sql + " GROUP BY s.title");
    return report(sql + " WHERE t.student_id=? GROUP BY s.title", user.id);
  }

  private static Path export(String type) throws IOException {
    Path dir = Files.createDirectories(Path.of("reports")).toAbsolutePath();
    return Files.createTempFile(dir, "ExamIQ-", type);
  }

  static void csv(String header, List<Object[]> rows) throws IOException {
    Path file = export(".csv");
    try (BufferedWriter writer = Files.newBufferedWriter(file)) {
      writer.write(header.replace(" | ", ","));
      writer.newLine();
      for (Object[] row : rows) {
        StringJoiner line = new StringJoiner(",");
        for (Object item : row) {
          String s = String.valueOf(item);
          if (s.stripLeading().matches("(?s)^[=+@-].*")) s = "'" + s;
          line.add("\"" + s.replace("\"", "\"\"") + "\"");
        }
        writer.write(line.toString());
        writer.newLine();
      }
    }
    System.out.println("Saved " + file);
  }

  static void graph(List<Object[]> rows) throws IOException {
    Path file = export(".svg");
    try (BufferedWriter w = Files.newBufferedWriter(file)) {
      w.write(
          "<svg xmlns='http://www.w3.org/2000/svg' width='900' height='"
              + (90 + rows.size() * 95)
              + "' font-family='sans-serif' fill='#193454'>");
      w.write(
          "<rect width='100%' height='100%' fill='white'/><text x='30' y='42' font-size='24'>ExamIQ"
              + " | Average score by exam</text>");
      int y = 85;
      for (Object[] r : rows) {
        String title = (r[0] + " / " + r[1] + " / " + r[2]);
        if (title.length() > 94) title = title.substring(0, 91) + "...";
        title = title.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        w.write("<text x='30' y='" + y + "'>" + title + "</text>");
        w.write("<rect x='30' y='" + (y + 12) + "' width='740' height='22' fill='#e5edf7'/>");
        w.write(
            "<rect x='30' y='"
                + (y + 12)
                + "' width='"
                + (7.4 * Double.parseDouble(r[6].toString()))
                + "' height='22' fill='#147a77'/>");
        w.write("<text x='785' y='" + (y + 30) + "'>" + r[6] + "%</text>");
        y += 95;
      }
      w.write("</svg>");
    }
    System.out.println("Open this graph in a browser: " + file);
  }
}
