/*


 *  HOW TO RUN
 *  1. Compile:
 *       javac ExamSystem.java
 *
 *  2. Run:
 *       java ExamSystem
 *
 *  3. Demo login  ->  username: student   password: pass123
 *
 *  KEY COMPONENTS USED
 *  --------------------
 *  - CardLayout            : switches between Login / Profile / Exam / Result screens
 *  - javax.swing.Timer     : drives the 30-minute countdown (fires once per second)
 *  - ButtonGroup+JRadioButton : the 4 MCQ options per question
 *  - WindowListener        : intercepts the window's close ("X") button during
 *                            an active exam and asks for confirmation
 */

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;


public class ExamSystem {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(AppFrame::new);
    }
}


class User {
    String username;
    String displayName;
    String password;

    User(String username, String displayName, String password) {
        this.username = username;
        this.displayName = displayName;
        this.password = password;
    }
}

class UserStore {
    // In-memory "database" of users. In a real app this would be a real DB.
    private static final java.util.Map<String, User> USERS = new java.util.HashMap<>();

    static {
        USERS.put("student", new User("student", "Student", "pass123"));
        USERS.put("admin", new User("admin", "Admin", "admin123"));
    }

    static User validateLogin(String username, String password) {
        User u = USERS.get(username);
        if (u != null && u.password.equals(password)) {
            return u;
        }
        return null;
    }

    static void updateProfile(User user, String newDisplayName, String newPassword) {
        user.displayName = newDisplayName;
        user.password = newPassword;
        // USERS map already holds a reference to the same User object, so
        // no extra put() is needed — the in-memory record is updated in place.
    }
}


class Question {
    String text;
    String[] options; // exactly 4
    int correctIndex; // 0-3

    Question(String text, String[] options, int correctIndex) {
        this.text = text;
        this.options = options;
        this.correctIndex = correctIndex;
    }
}

class QuestionBank {
    static List<Question> getQuestions() {
        List<Question> qs = new ArrayList<>();
        qs.add(new Question("Which keyword is used to inherit a class in Java?",
                new String[]{"implements", "extends", "inherits", "super"}, 1));
        qs.add(new Question("Which collection class allows duplicate elements and maintains insertion order?",
                new String[]{"HashSet", "TreeSet", "ArrayList", "HashMap"}, 2));
        qs.add(new Question("What is the default value of a boolean instance variable in Java?",
                new String[]{"true", "false", "0", "null"}, 1));
        qs.add(new Question("Which of these is NOT a Java primitive type?",
                new String[]{"int", "float", "String", "char"}, 2));
        qs.add(new Question("Which layout manager arranges components in a grid of rows and columns?",
                new String[]{"BorderLayout", "FlowLayout", "GridLayout", "CardLayout"}, 2));
        qs.add(new Question("Which keyword prevents a class from being subclassed?",
                new String[]{"static", "final", "private", "abstract"}, 1));
        qs.add(new Question("Which JDBC interface is used to prevent SQL injection?",
                new String[]{"Statement", "PreparedStatement", "ResultSet", "CallableStatement"}, 1));
        qs.add(new Question("What does JVM stand for?",
                new String[]{"Java Virtual Machine", "Java Verified Method", "Java Virtual Method", "Joint Virtual Machine"}, 0));
        qs.add(new Question("Which exception is thrown when dividing an integer by zero?",
                new String[]{"NullPointerException", "ArithmeticException", "NumberFormatException", "IOException"}, 1));
        qs.add(new Question("Which Swing class is used for a dropdown selection list?",
                new String[]{"JList", "JComboBox", "JMenu", "JTree"}, 1));
        return qs;
    }
}


class AppFrame extends JFrame {

    static final String CARD_LOGIN = "LOGIN";
    static final String CARD_PROFILE = "PROFILE";
    static final String CARD_EXAM = "EXAM";
    static final String CARD_RESULT = "RESULT";

    static final int EXAM_DURATION_SECONDS = 30 * 60; // 30 minutes

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardPanel = new JPanel(cardLayout);

    // ---- shared session state ----
    User currentUser;
    List<Question> questions;
    int[] selectedAnswers;      // index of chosen option per question, -1 = unanswered
    int currentQuestionIndex;
    long examStartTimeMillis;
    boolean examActive = false; // true only while the exam screen is live (used by the close-button guard)

    private LoginPanel loginPanel;
    private ProfilePanel profilePanel;
    private ExamPanel examPanel;
    private ResultPanel resultPanel;

    AppFrame() {
        super("Online Examination System");

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(720, 540);
        setMinimumSize(new Dimension(600, 480));
        setLocationRelativeTo(null);

        loginPanel = new LoginPanel(this);
        profilePanel = new ProfilePanel(this);
        examPanel = new ExamPanel(this);
        resultPanel = new ResultPanel(this);

        cardPanel.add(loginPanel, CARD_LOGIN);
        cardPanel.add(profilePanel, CARD_PROFILE);
        cardPanel.add(examPanel, CARD_EXAM);
        cardPanel.add(resultPanel, CARD_RESULT);

        add(cardPanel);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (examActive) {
                    int choice = JOptionPane.showConfirmDialog(AppFrame.this,
                            "An exam is in progress. Are you sure you want to quit?\n" +
                                    "Your progress will be lost.",
                            "Quit Exam?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (choice == JOptionPane.YES_OPTION) {
                        examPanel.stopTimer();
                        System.exit(0);
                    }
                    // else: do nothing, keep the exam open
                } else {
                    System.exit(0);
                }
            }
        });

        showCard(CARD_LOGIN);
        setVisible(true);
    }

    void showCard(String name) {
        cardLayout.show(cardPanel, name);
    }

    /** Called after a successful login. */
    void onLoginSuccess(User user) {
        this.currentUser = user;
        profilePanel.refreshForUser(user);
        showCard(CARD_PROFILE);
    }

    /** Called when the user is done with (or skips) the profile screen. */
    void startExam() {
        questions = QuestionBank.getQuestions();
        selectedAnswers = new int[questions.size()];
        for (int i = 0; i < selectedAnswers.length; i++) selectedAnswers[i] = -1;
        currentQuestionIndex = 0;
        examStartTimeMillis = System.currentTimeMillis();
        examActive = true;
        examPanel.beginExam();
        showCard(CARD_EXAM);
    }

    /** Called by ExamPanel once the exam is submitted (manually or via timeout). */
    void finishExam(boolean autoSubmitted) {
        examActive = false;
        long elapsedMillis = System.currentTimeMillis() - examStartTimeMillis;
        resultPanel.showResult(elapsedMillis, autoSubmitted);
        showCard(CARD_RESULT);
    }

    /** Called from the result screen's Logout button. */
    void logout() {
        currentUser = null;
        questions = null;
        selectedAnswers = null;
        showCard(CARD_LOGIN);
    }
}


class LoginPanel extends JPanel {

    private final JTextField usernameField = new JTextField(16);
    private final JPasswordField passwordField = new JPasswordField(16);

    LoginPanel(AppFrame app) {
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(20, 20, 20, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Online Examination System - Login");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        add(title, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 0; gbc.gridy = 1;
        add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        add(passwordField, gbc);

        JButton loginBtn = new JButton("Login");
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        add(loginBtn, gbc);

        JLabel hint = new JLabel("(demo login  ->  student / pass123)");
        hint.setFont(hint.getFont().deriveFont(Font.ITALIC, 11f));
        gbc.gridy = 4;
        add(hint, gbc);

        ActionListener doLogin = e -> {
            String user = usernameField.getText().trim();
            String pass = new String(passwordField.getPassword());

            if (user.isEmpty() || pass.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Username and password are required.",
                        "Validation Error", JOptionPane.WARNING_MESSAGE);
                return;
            }

            User u = UserStore.validateLogin(user, pass);
            if (u != null) {
                passwordField.setText("");
                app.onLoginSuccess(u);
            } else {
                JOptionPane.showMessageDialog(this, "Access denied: invalid username or password.",
                        "Login Failed", JOptionPane.ERROR_MESSAGE);
                passwordField.setText("");
            }
        };

        loginBtn.addActionListener(doLogin);
        passwordField.addActionListener(doLogin);
    }
}


class ProfilePanel extends JPanel {

    private final JTextField displayNameField = new JTextField(18);
    private final JPasswordField newPasswordField = new JPasswordField(18);
    private final JPasswordField confirmPasswordField = new JPasswordField(18);
    private User user;

    ProfilePanel(AppFrame app) {
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(20, 20, 20, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Update Your Profile");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        add(title, gbc);

        JLabel subtitle = new JLabel("You can change your display name and password before starting.");
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 12f));
        gbc.gridy = 1;
        add(subtitle, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 0; gbc.gridy = 2; gbc.anchor = GridBagConstraints.WEST;
        add(new JLabel("Display Name:"), gbc);
        gbc.gridx = 1;
        add(displayNameField, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        add(new JLabel("New Password:"), gbc);
        gbc.gridx = 1;
        add(newPasswordField, gbc);

        gbc.gridx = 0; gbc.gridy = 4;
        add(new JLabel("Confirm Password:"), gbc);
        gbc.gridx = 1;
        add(confirmPasswordField, gbc);

        JLabel passHint = new JLabel("(leave both password fields blank to keep your current password)");
        passHint.setFont(passHint.getFont().deriveFont(Font.ITALIC, 11f));
        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2;
        add(passHint, gbc);

        JButton saveBtn = new JButton("Save Changes");
        JButton startBtn = new JButton("Start Exam ->");

        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = 6; gbc.anchor = GridBagConstraints.CENTER;
        add(saveBtn, gbc);
        gbc.gridx = 1;
        add(startBtn, gbc);

        saveBtn.addActionListener(e -> handleSave());
        startBtn.addActionListener(e -> {
            // Save silently if the user typed changes but forgot to click Save.
            if (!validateAndApply(false)) return;
            app.startExam();
        });
    }

    /** Populates the form with the freshly-logged-in user's current values. */
    void refreshForUser(User u) {
        this.user = u;
        displayNameField.setText(u.displayName);
        newPasswordField.setText("");
        confirmPasswordField.setText("");
    }

    private void handleSave() {
        if (validateAndApply(true)) {
            JOptionPane.showMessageDialog(this, "Profile updated successfully.",
                    "Saved", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    /** Validates the form and applies changes to the user record. Returns true on success. */
    private boolean validateAndApply(boolean showEmptyNameError) {
        String newName = displayNameField.getText().trim();
        String newPass = new String(newPasswordField.getPassword());
        String confirmPass = new String(confirmPasswordField.getPassword());

        if (newName.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Display name cannot be empty.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        if (!newPass.isEmpty() || !confirmPass.isEmpty()) {
            if (!newPass.equals(confirmPass)) {
                JOptionPane.showMessageDialog(this, "Passwords do not match.",
                        "Validation Error", JOptionPane.WARNING_MESSAGE);
                return false;
            }
            if (newPass.length() < 4) {
                JOptionPane.showMessageDialog(this, "Password must be at least 4 characters.",
                        "Validation Error", JOptionPane.WARNING_MESSAGE);
                return false;
            }
            UserStore.updateProfile(user, newName, newPass);
        } else {
            UserStore.updateProfile(user, newName, user.password); // keep existing password
        }

        newPasswordField.setText("");
        confirmPasswordField.setText("");
        return true;
    }
}


class ExamPanel extends JPanel {

    private final AppFrame app;

    private final JLabel timerLabel = new JLabel();
    private final JLabel progressLabel = new JLabel();
    private final JTextArea questionText = new JTextArea();
    private final JRadioButton[] optionButtons = new JRadioButton[4];
    private final ButtonGroup optionGroup = new ButtonGroup();
    private final JButton prevBtn = new JButton("<< Previous");
    private final JButton nextBtn = new JButton("Next >>");
    private final JButton submitBtn = new JButton("Submit Exam");

    private javax.swing.Timer countdownTimer;
    private int remainingSeconds;

    ExamPanel(AppFrame app) {
        this.app = app;
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(15, 15, 15, 15));

        // ---- top bar: progress + timer ----
        JPanel topBar = new JPanel(new BorderLayout());
        progressLabel.setFont(progressLabel.getFont().deriveFont(Font.BOLD, 14f));
        timerLabel.setFont(timerLabel.getFont().deriveFont(Font.BOLD, 16f));
        timerLabel.setForeground(new Color(0xB00020));
        topBar.add(progressLabel, BorderLayout.WEST);
        topBar.add(timerLabel, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        // ---- center: question + options ----
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));

        questionText.setEditable(false);
        questionText.setLineWrap(true);
        questionText.setWrapStyleWord(true);
        questionText.setFont(questionText.getFont().deriveFont(Font.PLAIN, 15f));
        questionText.setOpaque(false);
        questionText.setAlignmentX(Component.LEFT_ALIGNMENT);
        centerPanel.add(questionText);
        centerPanel.add(Box.createVerticalStrut(15));

        for (int i = 0; i < 4; i++) {
            optionButtons[i] = new JRadioButton();
            optionButtons[i].setFont(optionButtons[i].getFont().deriveFont(Font.PLAIN, 14f));
            optionButtons[i].setAlignmentX(Component.LEFT_ALIGNMENT);
            optionGroup.add(optionButtons[i]);
            centerPanel.add(optionButtons[i]);
            centerPanel.add(Box.createVerticalStrut(8));

            final int idx = i;
            optionButtons[i].addActionListener(e -> app.selectedAnswers[app.currentQuestionIndex] = idx);
        }

        JScrollPane scrollPane = new JScrollPane(centerPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        add(scrollPane, BorderLayout.CENTER);

        // ---- bottom bar: navigation + submit ----
        JPanel bottomBar = new JPanel(new BorderLayout());
        JPanel navPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        navPanel.add(prevBtn);
        navPanel.add(nextBtn);
        bottomBar.add(navPanel, BorderLayout.WEST);

        JPanel submitPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        submitPanel.add(submitBtn);
        bottomBar.add(submitPanel, BorderLayout.EAST);

        add(bottomBar, BorderLayout.SOUTH);

        prevBtn.addActionListener(e -> {
            if (app.currentQuestionIndex > 0) {
                app.currentQuestionIndex--;
                displayCurrentQuestion();
            }
        });

        nextBtn.addActionListener(e -> {
            if (app.currentQuestionIndex < app.questions.size() - 1) {
                app.currentQuestionIndex++;
                displayCurrentQuestion();
            }
        });

        submitBtn.addActionListener(e -> {
            int answered = countAnswered();
            int total = app.questions.size();
            String msg = "Are you sure you want to submit the exam?\n" +
                    "You have answered " + answered + " out of " + total + " question(s).";
            int choice = JOptionPane.showConfirmDialog(this, msg, "Confirm Submission",
                    JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (choice == JOptionPane.YES_OPTION) {
                stopTimer();
                app.finishExam(false);
            }
        });
    }

    /** Called by AppFrame right before the exam card is shown. */
    void beginExam() {
        remainingSeconds = AppFrame.EXAM_DURATION_SECONDS;
        updateTimerLabel();
        displayCurrentQuestion();

        countdownTimer = new javax.swing.Timer(1000, e -> {
            remainingSeconds--;
            updateTimerLabel();
            if (remainingSeconds <= 0) {
                stopTimer();
                JOptionPane.showMessageDialog(this,
                        "Time's up! Your exam is being submitted automatically.",
                        "Time Expired", JOptionPane.INFORMATION_MESSAGE);
                app.finishExam(true);
            }
        });
        countdownTimer.start();
    }

    void stopTimer() {
        if (countdownTimer != null) {
            countdownTimer.stop();
        }
    }

    private void updateTimerLabel() {
        int mins = Math.max(remainingSeconds, 0) / 60;
        int secs = Math.max(remainingSeconds, 0) % 60;
        timerLabel.setText(String.format("Time Left: %02d:%02d", mins, secs));
        if (remainingSeconds <= 60) {
            timerLabel.setForeground(new Color(0xB00020)); // stays red; could flash if desired
        }
    }

    private void displayCurrentQuestion() {
        int idx = app.currentQuestionIndex;
        Question q = app.questions.get(idx);

        progressLabel.setText("Question " + (idx + 1) + " of " + app.questions.size());
        questionText.setText((idx + 1) + ". " + q.text);

        optionGroup.clearSelection();
        for (int i = 0; i < 4; i++) {
            optionButtons[i].setText(q.options[i]);
            optionButtons[i].setSelected(app.selectedAnswers[idx] == i);
        }

        prevBtn.setEnabled(idx > 0);
        nextBtn.setEnabled(idx < app.questions.size() - 1);
    }

    private int countAnswered() {
        int count = 0;
        for (int a : app.selectedAnswers) if (a != -1) count++;
        return count;
    }
}


class ResultPanel extends JPanel {

    private final AppFrame app;
    private final JLabel scoreLabel = new JLabel();
    private final JLabel timeLabel = new JLabel();
    private final JLabel autoSubmitLabel = new JLabel();
    private final JTextArea breakdownArea = new JTextArea();

    ResultPanel(AppFrame app) {
        this.app = app;
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Exam Result");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        scoreLabel.setFont(scoreLabel.getFont().deriveFont(Font.BOLD, 16f));
        scoreLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        timeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        autoSubmitLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        autoSubmitLabel.setFont(autoSubmitLabel.getFont().deriveFont(Font.ITALIC, 12f));
        autoSubmitLabel.setForeground(new Color(0xB00020));

        header.add(title);
        header.add(Box.createVerticalStrut(10));
        header.add(scoreLabel);
        header.add(timeLabel);
        header.add(autoSubmitLabel);

        add(header, BorderLayout.NORTH);

        breakdownArea.setEditable(false);
        breakdownArea.setLineWrap(true);
        breakdownArea.setWrapStyleWord(true);
        breakdownArea.setBorder(BorderFactory.createTitledBorder("Question-by-Question Breakdown"));
        add(new JScrollPane(breakdownArea), BorderLayout.CENTER);

        JButton logoutBtn = new JButton("Logout");
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        footer.add(logoutBtn);
        add(footer, BorderLayout.SOUTH);

        logoutBtn.addActionListener(e -> app.logout());
    }

    void showResult(long elapsedMillis, boolean autoSubmitted) {
        List<Question> questions = app.questions;
        int[] answers = app.selectedAnswers;
        int correct = 0;

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            int chosen = answers[i];
            boolean isCorrect = chosen == q.correctIndex;
            if (isCorrect) correct++;

            sb.append("Q").append(i + 1).append(": ").append(q.text).append("\n");
            sb.append("   Your answer: ")
                    .append(chosen == -1 ? "(not answered)" : q.options[chosen])
                    .append("\n");
            sb.append("   Correct answer: ").append(q.options[q.correctIndex]).append("\n");
            sb.append("   Result: ").append(isCorrect ? "CORRECT" : "INCORRECT").append("\n\n");
        }

        breakdownArea.setText(sb.toString());
        breakdownArea.setCaretPosition(0);

        scoreLabel.setText("Score: " + correct + " out of " + questions.size());

        long totalSeconds = elapsedMillis / 1000;
        long mins = totalSeconds / 60;
        long secs = totalSeconds % 60;
        timeLabel.setText(String.format("Time Taken: %02d:%02d", mins, secs));

        autoSubmitLabel.setText(autoSubmitted
                ? "(Exam was auto-submitted because time ran out)"
                : " ");
    }
}