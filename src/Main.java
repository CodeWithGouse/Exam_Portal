import java.io.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

public final class Main {
  private final Scanner input = new Scanner(System.in);

  private UserDAO users;
  private ExamDAO tests;
  private ResultDAO scores;
  private User user;

  private static void out(String text) {
    System.out.println(text);
  }

  // Read the full line so names and questions can contain spaces.
  private String ask(String prompt) throws IOException {
    System.out.print(prompt + " > ");
    System.out.flush();
    if (!input.hasNextLine()) throw new EOFException();
    return input.nextLine();
  }

  private String value(String prompt) throws IOException {
    while (true) {
      String s = ask(prompt).trim();
      if (!s.isEmpty()) return s;
      out("Please enter a value.");
    }
  }

  private int number(String prompt, int low, int high) throws IOException {
    while (true) {
      try {
        int n = Integer.parseInt(value(prompt));
        if (n >= low && n <= high) return n;
      } catch (NumberFormatException ignored) {
      }
      out("Enter a whole number from " + low + " to " + high + ".");
    }
  }

  private int id(String label) throws IOException {
    return number(label + " ID", 1, Integer.MAX_VALUE);
  }

  private boolean yes(String prompt) throws IOException {
    return ask(prompt + " [y/N]").trim().equalsIgnoreCase("y");
  }

  public static void main(String[] args) {
    Main app = new Main();
    try {
      app.start();
    } catch (EOFException e) {
      out("\nConsole closed.");
    } catch (Exception e) {
      out("Stopped: " + e.getMessage());
    }
  }

  // Run the supplied SQL scripts on the same connection so sample IDs stay available.
  private void setup() throws Exception {
    try (Connection conn = DBConnection.getConnection();
        Statement st = conn.createStatement()) {
      runScript(st, "schema.sql");
      try (ResultSet rs =
          st.executeQuery(
              "SELECT (SELECT COUNT(*) FROM subjects)+(SELECT COUNT(*) FROM portal_users)")) {
        rs.next();
        if (rs.getInt(1) > 0) return;
      }
      conn.setAutoCommit(false);
      try {
        runScript(st, "sample.sql");
        conn.commit();
      } catch (Exception e) {
        conn.rollback();
        throw e;
      }
    }
  }

  private void runScript(Statement st, String file) throws Exception {
    try (InputStream in = Main.class.getResourceAsStream("/" + file)) {
      if (in == null)
        throw new IOException("Missing " + file + ". Add database as a source folder.");
      String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
      for (String command : sql.split(";")) if (!command.isBlank()) st.execute(command);
    }
  }

  private void start() throws Exception {
    users = new UserDAO();
    tests = new ExamDAO();
    scores = new ResultDAO();
    setup();
    System.out.println("--- Examination Portal ---");
    while (users.firstRun()) {
      out("Create the first administrator");
      try {
        register(true);
      } catch (IllegalArgumentException e) {
        out(e.getMessage());
      }
    }
    while (true) {
      try {
        if (user == null) {
          out("\n1. Sign in\n2. Register student\n0. Exit");
          int choice = number("Choose an option", 0, 2);
          switch (choice) {
            case 1:
              user = users.login(value("Email"), ask("Password"));
              break;
            case 2:
              register(false);
              break;
            case 0:
              out("Goodbye.");
              return;
          }
        } else if (user.admin) admin();
        else student();
      } catch (EOFException e) {
        return;
      } catch (Exception e) {
        out("Please check: " + e.getMessage());
      }
    }
  }

  private void register(boolean admin) throws Exception {
    users.register(value("Full name"), value("Email"), ask("Password (8+ characters)"), admin);
    out("Account created. Sign in using your email.");
  }

  private static void show(String header, List<Object[]> rows) {
    out("\n" + header);
    if (rows.isEmpty()) out("No records.");
    for (Object[] row : rows) out(join(row));
  }

  private static String join(Object[] row) {
    StringJoiner s = new StringJoiner(" | ");
    for (Object item : row) s.add(String.valueOf(item));
    return s.toString();
  }

  // Each case calls one method and then returns to the main loop.
  private void admin() throws Exception {
    out("\nADMIN | " + user.name);
    out("1 Students   2 Subjects   3 Exams   4 Questions   5 Results   6 Performance   0 Sign out");
    int choice = number("Choice", 0, 6);
    if (choice == 0) user = null;
    else if (choice == 1) students();
    else if (choice == 2) subjects();
    else if (choice == 3) exams();
    else if (choice == 4) questions();
    else if (choice == 5) results();
    else performance();
  }

  private void students() throws Exception {
    show("ID | Student | Email | Enabled", users.students());
    int op = number("1 Add  2 Edit  3 Toggle login  0 Back", 0, 3);
    if (op == 0) return;
    if (op == 1) register(false);
    if (op == 2) users.edit(id("Student"), value("Name"), value("Email"));
    if (op == 3) users.toggle(id("Student"));
    out("Saved.");
  }

  private void listSubjects() throws Exception {
    show("ID | Subject", tests.subjects());
  }

  private void subjects() throws Exception {
    listSubjects();
    int op = number("1 Add  2 Rename  3 Delete  0 Back", 0, 3);
    if (op == 0) return;
    if (op == 1) tests.addSubject(value("Title"));
    if (op == 2) tests.rename(id("Subject"), value("New title"));
    if (op == 3) {
      int subject = id("Subject");
      if (!yes("Delete subject?")) return;
      tests.removeSubject(subject);
    }
    out("Saved.");
  }

  private List<Object[]> listExams(boolean live) throws Exception {
    List<Object[]> rows = tests.exams(live);
    show("ID | Subject | Exam | Minutes | Pass % | Published | Questions", rows);
    return rows;
  }

  private void exams() throws Exception {
    listExams(false);
    int op = number("1 Add  2 Edit  3 Publish/unpublish  4 Delete  0 Back", 0, 4);
    if (op == 0) return;
    int exam = op == 1 ? 0 : id("Exam");
    if (op == 4) {
      if (!yes("Delete exam and its questions?")) return;
      tests.removeExam(exam);
    } else if (op == 3) tests.toggle(exam);
    else {
      listSubjects();
      int subject = id("Subject");
      String title = value("Exam title");
      int minutes = number("Duration in minutes", 1, 180), pass = number("Pass percentage", 0, 100);
      boolean live = yes("Publish exam?");
      tests.saveExam(exam, subject, title, minutes, pass, live);
    }
    out("Saved.");
  }

  private void questions() throws Exception {
    if (listExams(false).isEmpty()) return;
    int exam = id("Exam");
    show("ID | Question | A | B | C | D | Key", tests.questionBank(exam));
    int op = number("1 Add  2 Edit  3 Delete  0 Back", 0, 3);
    if (op == 0) return;
    int q = op == 1 ? 0 : id("Question");
    if (op == 3) {
      if (!yes("Delete question?")) return;
      tests.removeQuestion(exam, q);
    } else {
      String prompt = value("Question");
      String[] options = {value("A"), value("B"), value("C"), value("D")};
      String key;
      do {
        key = value("Correct option A-D").toUpperCase(Locale.ROOT);
      } while (!key.matches("[A-D]"));
      tests.saveQuestion(exam, q, prompt, options, key);
    }
    out("Saved.");
  }

  private void student() throws Exception {
    out("\nSTUDENT | " + user.name);
    out("1 Take exam   2 Results   3 Performance   0 Sign out");
    int choice = number("Choice", 0, 3);
    if (choice == 0) user = null;
    else if (choice == 1) takeExam();
    else if (choice == 2) results();
    else performance();
  }

  // Only accept an ID that was included in the displayed list.
  private static Object[] select(List<Object[]> rows, int key) {
    for (Object[] row : rows) if ((int) row[0] == key) return row;
    throw new IllegalArgumentException("Select an ID from this list.");
  }

  private void takeExam() throws Exception {
    List<Object[]> exams = listExams(true);
    if (exams.isEmpty()) return;
    int exam = number("Exam ID or 0 to return", 0, Integer.MAX_VALUE);
    if (exam == 0) return;
    Object[] row = select(exams, exam);
    List<Question> questions = tests.questions(exam);
    if (questions.isEmpty() || !yes("Start " + row[2] + " for " + row[3] + " minutes?")) return;
    int[] answers = new int[questions.size()];
    // A = 0, B = 1, C = 2, D = 3. Start with every question unanswered.
    Arrays.fill(answers, -1);
    int pass = (int) row[4];
    int index = 0;
    long end = System.currentTimeMillis() + (int) row[3] * 60000L;
    AnswerReader reader = null;
    out("A-D answers and advances. P previous, N next, S submit. Blank answers score zero.");
    while (true) {
      Question q = questions.get(index);
      long left = Math.max(0, end - System.currentTimeMillis() + 999) / 1000;
      if (left == 0) break;
      System.out.printf(
          "%nQuestion %d/%d | %02d:%02d left | %s%n%s%n",
          index + 1, questions.size(), left / 60, left % 60, q.label(answers[index]), q.prompt);
      for (int i = 0; i < 4; i++) out(q.label(i));
      System.out.print("A-D / P / N / S > ");
      System.out.flush();
      reader = new AnswerReader();
      reader.start();
      reader.join(Math.max(1, end - System.currentTimeMillis()));
      if (reader.isAlive() || System.currentTimeMillis() >= end) break;
      if (reader.answer == null) throw new EOFException();
      String choice = reader.answer.trim().toUpperCase();
      if (choice.equals("S")) break;
      if (choice.equals("P")) index = Math.max(0, index - 1);
      else if (choice.equals("N")) index = Math.min(index + 1, answers.length - 1);
      else if (choice.matches("[A-D]")) {
        answers[index] = "ABCD".indexOf(choice);
        if (index + 1 < answers.length) index++;
        else out("Last answer recorded. Enter S to submit or P to review.");
      } else out("Invalid choice.");
    }
    if (System.currentTimeMillis() >= end) out("\nTime expired. Submitting automatically.");
    try {
      int score = scores.submit(user, exam, pass, questions, answers);
      System.out.printf(
          "Score: %d/%d (%.2f%%) | %s%n",
          score,
          answers.length,
          100.0 * score / answers.length,
          score * 100 >= pass * answers.length ? "PASS" : "FAIL");
    } finally {
      if (reader != null && reader.isAlive()) {
        out("Press Enter to continue.");
        reader.join();
      }
    }
  }

  private void results() throws Exception {
    List<Object[]> rows = scores.history(user);
    String header = "Attempt | Student | Subject | Exam | Submitted | Points | Total | % | Result";
    show(header, rows);
    if (rows.isEmpty()) return;
    int op = number("1 Review answers  2 Email draft  3 CSV  0 Back", 0, 3);
    if (op == 0) return;
    if (op == 3) {
      ResultDAO.csv(header, rows);
      return;
    }
    int attempt = id("Attempt");
    Object[] row = select(rows, attempt);
    if (op == 1) show("No. | Question | Submitted | Correct", scores.answers(attempt, user));
    else {
      String body =
          String.format(
              "Exam: %s (%s)%nDate: %s%nScore: %s/%s (%s%%)%nResult: %s",
              row[3], row[2], row[4], row[5], row[6], row[7], row[8]);
      String uri =
          "mailto:"
              + row[1]
              + "?subject=ExamIQ%20result&body="
              + URLEncoder.encode(body, StandardCharsets.UTF_8).replace("+", "%20");
      out(
          "Paste this link into a browser address bar to open a draft in your mail client. Review"
              + " and send it there.\n"
              + uri);
    }
  }

  private void performance() throws Exception {
    List<Object[]> stats = scores.stats(user);
    String header =
        "Student | Subject | Exam | Attempts | Points | Possible | Average % | Min % | Max %";
    show(header, stats);
    if (stats.isEmpty()) return;
    show("Subject | Attempts | Points | Possible | Average % | Min % | Max %", scores.totals(user));
    switch (number("1 CSV  2 Export graph  0 Back", 0, 2)) {
      case 1:
        ResultDAO.csv(header, stats);
        break;
      case 2:
        ResultDAO.graph(stats);
        break;
    }
  }

  // Only exam input needs a time limit. A separate reader lets the score be
  // saved on time even if the student has not pressed Enter.
  private class AnswerReader extends Thread {
    String answer;

    public void run() {
      if (input.hasNextLine()) answer = input.nextLine();
    }
  }
}
