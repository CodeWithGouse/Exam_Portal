public class Question {
  String prompt;
  String[] choices;
  int correct;

  public Question(String prompt, String[] choices, int correct) {
    this.prompt = prompt;
    this.choices = choices;
    this.correct = correct;
  }

  String label(int index) {
    if (index == -1) return "Unanswered";
    return "ABCD".charAt(index) + ". " + choices[index];
  }
}
