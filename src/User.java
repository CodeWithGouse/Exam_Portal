// The person who is currently signed in.
public class User {
  int id;
  String name;
  boolean admin;

  public User(int id, String name, boolean admin) {
    this.id = id;
    this.name = name;
    this.admin = admin;
  }
}
