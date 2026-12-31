package view.performance;

import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.performance.PerformanceController;
import interface_adapter.performance.PerformanceState;
import interface_adapter.performance.PerformanceViewModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import view.common.AppStyle;
import view.common.CardPanel;
import view.common.CompareTable;
import view.common.CurrentCardPanel;
import view.common.EmptyState;
import view.common.LineIcon;
import view.common.NavIcon;
import view.common.PageHeader;
import view.common.RoundedLabel;
import view.common.SessionTask;
import view.common.SplitPage;
import view.common.StyledButton;

/**
 * The Performance vs. Benchmark &amp; Inflation screen (UC4).
 *
 * <p>Layout, top to bottom: a header; a form to choose a benchmark and date range; then the
 * results: three cards (your return, the benchmark's return, inflation), a verdict with a
 * one-sentence summary, and a line chart.
 *
 * <p>Like every View, it only reads input, calls the controller, and displays the state in its
 * ViewModel. It uses the shared look in {@code view.common} so it matches the dashboard.
 *
 * <p>Accessibility: every result is shown as text; the verdicts say "Beat" or "Trailed" in words,
 * not only with colour; the chart lines also differ in style (inflation is dashed).
 */
public class PerformanceView extends JPanel {
  /** Benchmarks the user can pick: what is shown, and the symbol sent to the use case. */
  private static final String[] BENCHMARK_NAMES = {"S&P 500 (SPY)", "S&P/TSX 60 (XIU)"};

  private static final String[] BENCHMARK_SYMBOLS = {"SPY", "XIU"};

  private static final String RESULTS_CARD = "results";
  private static final String EMPTY_CARD = "empty";
  private static final String NO_RESULTS =
      "Choose a benchmark and a date range, then press Compare.";
  private static final String QUESTION = "Are you beating the market?";
  private static final String SUBTITLE = "Your returns next to a market index and inflation";
  private static final String LOGGED_OUT = "Log in to compare your portfolio's performance.";

  private final PerformanceController controller;
  private final PerformanceViewModel viewModel;
  private final LoggedInViewModel loggedInViewModel;
  private final SessionTask marketTask;

  private final JLabel userLabel = new JLabel(" ");
  private final PageHeader header = new PageHeader(QUESTION, SUBTITLE, userLabel);

  private final JComboBox<String> benchmarkBox = new JComboBox<>(BENCHMARK_NAMES);
  private final JTextField startField = new JTextField(9);
  private final JTextField endField = new JTextField(9);
  private final JButton compareButton = new StyledButton("Compare", true);
  private final JLabel messageLabel = RoundedLabel.banner();

  private final JLabel portfolioReturnLabel = new JLabel("-");
  private final JLabel portfolioRealLabel = new JLabel(" ");
  private final JLabel benchmarkTitleLabel = AppStyle.caption("Benchmark");
  private final JLabel benchmarkReturnLabel = new JLabel("-");
  private final JLabel benchmarkRealLabel = new JLabel(" ");
  private final JLabel inflationLabel = new JLabel("-");
  private final JLabel benchmarkBadge = RoundedLabel.badge();
  private final JLabel inflationBadge = RoundedLabel.badge();
  private final JTextArea summaryText = AppStyle.paragraph("", AppStyle.BASE.deriveFont(16f));
  private final CardPanel returns = new CardPanel(new BorderLayout(0, 6));
  private final JLabel dateRangeLabel = new JLabel(" ");
  private final JLabel benchmarkLegend = new JLabel("Benchmark");
  private final ReturnChart chart = new ReturnChart();

  private final JLabel emptyLabel = new JLabel(NO_RESULTS);
  private final Map<JButton, Supplier<LocalDate>> rangeChips = new LinkedHashMap<>();
  private final CardLayout resultCards = new CardLayout();
  private final JPanel resultArea = new CurrentCardPanel(resultCards);

  /**
   * Creates the performance screen.
   *
   * @param controller starts the performance comparison use case
   * @param viewModel holds what this screen displays
   * @param loggedInViewModel says who is logged in
   */
  public PerformanceView(
      PerformanceController controller,
      PerformanceViewModel viewModel,
      LoggedInViewModel loggedInViewModel) {
    super(new BorderLayout());
    this.controller = controller;
    this.viewModel = viewModel;
    this.loggedInViewModel = loggedInViewModel;
    marketTask = new SessionTask(loggedInViewModel);

    setOpaque(false);
    nameComponents();
    JPanel banner = new JPanel(new GridBagLayout());
    banner.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.insets = new Insets(4, SplitPage.EDGE, 6, SplitPage.EDGE);
    messageLabel.setVisible(false);
    banner.add(messageLabel, c);
    add(banner, BorderLayout.NORTH);
    buildReturns();
    add(
        new SplitPage(buildMain(), List.of(buildForm(), returns)).inScrollPane(),
        BorderLayout.CENTER);

    compareButton.addActionListener(e -> compare());
    AppStyle.onTextChange(startField, this::markRange);
    AppStyle.onTextChange(endField, this::markRange);
    startField.addActionListener(e -> compare());
    endField.addActionListener(e -> compare());
    viewModel.addPropertyChangeListener(
        e -> marketTask.publishForOwner(() -> show((PerformanceState) e.getNewValue())));
    loggedInViewModel.addPropertyChangeListener(
        e -> onEdt(() -> sessionChanged((LoggedInState) e.getNewValue())));

    resetForm();
    sessionChanged(loggedInViewModel.getState());
  }

  /** Keeps provider and repository requests off Swing's event thread in the integrated app. */
  public void enableBackgroundMarketData() {
    marketTask.enableBackground();
  }

  // ---- actions ----

  /** Reads the form and asks the controller to compare. */
  private void compare() {
    if (marketTask.isRunning()) {
      return;
    }
    String username = loggedInViewModel.getState().getUsername();
    if (username.isEmpty()) {
      showError("Please log in to compare your performance.");
      return;
    }
    final LocalDate start = readDate(startField);
    final LocalDate end = readDate(endField);
    if (start == null || end == null) {
      JTextField wrong = start == null ? startField : endField;
      AppStyle.setInvalid(wrong, true);
      wrong.requestFocusInWindow();
      showError("Dates must look like 2026-11-29 (year-month-day).");
      return;
    }
    String benchmark = BENCHMARK_SYMBOLS[benchmarkBox.getSelectedIndex()];
    marketTask.run(
        () -> controller.execute(username, start, end, benchmark),
        busy -> {
          compareButton.setEnabled(!busy);
          compareButton.setText(busy ? "Comparing..." : "Compare");
        },
        () -> showError("Unable to compare portfolio performance."));
  }

  /** Returns the date typed into a field, or null if it is not one. */
  private static LocalDate readDate(JTextField field) {
    try {
      return LocalDate.parse(field.getText().trim());
    } catch (DateTimeParseException e) {
      return null;
    }
  }

  /** Clears old results when someone logs in or out. */
  private void sessionChanged(LoggedInState session) {
    viewModel.setState(new PerformanceState());
    resetForm();
    hideBanner();
    chart.clear();
    if (session.isLoggedIn()) {
      userLabel.setText("Signed in as " + session.getUsername());
      emptyLabel.setText(NO_RESULTS);
    } else {
      userLabel.setText("Not signed in");
      emptyLabel.setText(LOGGED_OUT);
    }
    header.setText(QUESTION, SUBTITLE);
    returns.setVisible(false);
    resultCards.show(resultArea, EMPTY_CARD);
  }

  // ---- displaying the state ----

  /** Displays the state the presenter put in the ViewModel. */
  private void show(PerformanceState state) {
    if (!state.getError().isEmpty()) {
      // Keep any earlier results on screen; just explain what went wrong.
      showError(state.getError());
      return;
    }
    hideBanner();

    String benchmarkName = state.getBenchmarkName();
    portfolioReturnLabel.setText(state.getPortfolioNominalReturn());
    portfolioRealLabel.setText(state.getPortfolioRealReturn());
    benchmarkTitleLabel.setText(benchmarkName.toUpperCase());
    benchmarkReturnLabel.setText(state.getBenchmarkNominalReturn());
    benchmarkRealLabel.setText(state.getBenchmarkRealReturn());
    inflationLabel.setText(state.getInflationRate());

    setBadge(
        benchmarkBadge,
        state.isBeatingBenchmark(),
        "Beat " + benchmarkName,
        "Trailed " + benchmarkName);
    setBadge(inflationBadge, state.isBeatingInflation(), "Beat inflation", "Trailed inflation");
    summaryText.setText(AppStyle.withDateLabels(state.getSummary()));
    dateRangeLabel.setText(AppStyle.withDateLabels(state.getDateRange()));
    benchmarkLegend.setText(benchmarkName);
    header.setText(
        (state.isBeatingBenchmark() ? "You beat the " : "You trailed the ") + benchmarkName + ".",
        "Your returns against the " + benchmarkName);
    returns.setVisible(true);

    chart.setData(
        state.getChartDates(),
        state.getPortfolioSeries(),
        state.getBenchmarkSeries(),
        state.getInflationSeries());
    resultCards.show(resultArea, RESULTS_CARD);
  }

  private static void setBadge(JLabel badge, boolean good, String goodText, String badText) {
    badge.setText(good ? goodText : badText);
    badge.setForeground(good ? AppStyle.SUCCESS_TEXT : AppStyle.ERROR_TEXT);
    badge.setBackground(good ? AppStyle.SUCCESS_BACKGROUND : AppStyle.ERROR_BACKGROUND);
  }

  private void showError(String message) {
    messageLabel.setText(message);
    messageLabel.setForeground(AppStyle.ERROR_TEXT);
    messageLabel.setBackground(AppStyle.ERROR_BACKGROUND);
    messageLabel.setVisible(true);
  }

  private void hideBanner() {
    messageLabel.setText(" ");
    messageLabel.setVisible(false);
  }

  private void resetForm() {
    LocalDate today = LocalDate.now();
    benchmarkBox.setSelectedIndex(0);
    // Default to 3 months so comparisons reuse cached daily closes without extra weekly calls.
    startField.setText(today.minusMonths(3).toString());
    endField.setText(today.toString());
  }

  // ---- building the layout ----

  /** The headline, the chart straight on the background, and the verdict under it. */
  private JPanel buildMain() {
    dateRangeLabel.setFont(AppStyle.SMALL);
    dateRangeLabel.setForeground(AppStyle.SOFT);
    JPanel legend =
        AppStyle.row(
            18,
            List.of(
                legendItem(new JLabel("You"), ReturnChart.PORTFOLIO_COLOUR, false),
                legendItem(benchmarkLegend, ReturnChart.BENCHMARK_COLOUR, false),
                legendItem(new JLabel("Inflation"), ReturnChart.INFLATION_COLOUR, true),
                dateRangeLabel));
    legend.setBorder(BorderFactory.createEmptyBorder(0, 12, 4, 0));

    JPanel badges = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
    badges.setOpaque(false);
    badges.add(benchmarkBadge);
    badges.add(Box.createHorizontalStrut(10));
    badges.add(inflationBadge);
    CardPanel verdict = new CardPanel(new BorderLayout(0, 10));
    verdict.add(badges, BorderLayout.NORTH);
    verdict.add(summaryText, BorderLayout.CENTER);

    JPanel results = new JPanel(new BorderLayout(0, 8));
    results.setOpaque(false);
    results.add(legend, BorderLayout.NORTH);
    results.add(chart, BorderLayout.CENTER);
    results.add(verdict, BorderLayout.SOUTH);
    JPanel introduction =
        EmptyState.page(
            NavIcon.PERFORMANCE,
            "See how your portfolio measures up",
            emptyLabel,
            "Your return next to the market's",
            "What is left after inflation",
            "All three on one chart");
    resultArea.add(results, RESULTS_CARD);
    resultArea.add(introduction, EMPTY_CARD);
    JPanel main = new JPanel(new BorderLayout());
    main.setOpaque(false);
    main.add(header, BorderLayout.NORTH);
    main.add(resultArea, BorderLayout.CENTER);
    return main;
  }

  private JPanel buildForm() {
    JPanel presets = new JPanel(new GridLayout(1, 5, 6, 0));
    presets.setOpaque(false);
    presets.add(rangeChip("1M", () -> LocalDate.now().minusMonths(1)));
    presets.add(rangeChip("3M", () -> LocalDate.now().minusMonths(3)));
    presets.add(rangeChip("6M", () -> LocalDate.now().minusMonths(6)));
    presets.add(rangeChip("YTD", () -> LocalDate.now().withDayOfYear(1)));
    presets.add(rangeChip("1Y", () -> LocalDate.now().minusYears(1)));
    benchmarkBox.setToolTipText("Market index to compare your portfolio against");
    startField.setToolTipText("Comparison start date (YYYY-MM-DD)");
    endField.setToolTipText("Comparison end date (YYYY-MM-DD)");

    JPanel dates = new JPanel(new GridLayout(1, 2, 10, 0));
    dates.setOpaque(false);
    dates.add(labelled("Start date", startField));
    dates.add(labelled("End date", endField));
    JPanel fields = new JPanel(new GridBagLayout());
    fields.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.insets = new Insets(0, 0, 12, 0);
    fields.add(labelled("Benchmark", benchmarkBox), c);
    fields.add(presets, c);
    fields.add(dates, c);
    c.insets = new Insets(2, 0, 0, 0);
    fields.add(compareButton, c);
    CardPanel card = new CardPanel(new BorderLayout(0, 12));
    card.add(AppStyle.cardTitle("Compare your returns"), BorderLayout.NORTH);
    card.add(fields, BorderLayout.CENTER);
    return card;
  }

  private static JPanel labelled(String text, JComponent field) {
    JLabel label = AppStyle.caption(text);
    label.setLabelFor(field);
    AppStyle.styleField(field);
    JPanel block = new JPanel(new BorderLayout(0, 5));
    block.setOpaque(false);
    block.add(label, BorderLayout.NORTH);
    block.add(field, BorderLayout.CENTER);
    return block;
  }

  private void buildReturns() {
    CompareTable table = new CompareTable(new JLabel("Return"), new JLabel("After inflation"));
    table.addRow(
        new JLabel("You"),
        new JLabel("Your portfolio"),
        "How much your portfolio returned over these dates",
        portfolioReturnLabel,
        portfolioRealLabel);
    table.addRow(
        benchmarkTitleLabel,
        new JLabel("The market index you chose"),
        "How much the index returned over the same dates",
        benchmarkReturnLabel,
        benchmarkRealLabel);
    table.addRow(
        new JLabel("Inflation"),
        new JLabel("Consumer Price Index"),
        "How much prices rose over the same dates",
        inflationLabel,
        new JLabel("-"));
    returns.add(AppStyle.cardTitle("Side by side"), BorderLayout.NORTH);
    returns.add(table, BorderLayout.CENTER);
  }

  private JButton rangeChip(String label, Supplier<LocalDate> start) {
    JButton chip = AppStyle.chipButton(label);
    chip.setName("performancePreset" + label);
    chip.setToolTipText("Set date range to " + label);
    chip.addActionListener(e -> applyRange(start.get()));
    rangeChips.put(chip, start);
    return chip;
  }

  /** Fills in the range button that matches the two dates, if there is one. */
  private void markRange() {
    LocalDate start = readDate(startField);
    boolean toToday = LocalDate.now().equals(readDate(endField));
    rangeChips.forEach((chip, first) -> chip.setSelected(toToday && first.get().equals(start)));
  }

  private void applyRange(LocalDate start) {
    startField.setText(start.toString());
    endField.setText(LocalDate.now().toString());
  }

  private static JLabel legendItem(JLabel label, Color colour, boolean dashed) {
    label.setFont(AppStyle.BASE);
    label.setForeground(AppStyle.TEXT);
    label.setIcon(new LineIcon(colour, dashed));
    label.setIconTextGap(8);
    label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
    return label;
  }

  /** Names let tests (and screen readers) find each component. */
  private void nameComponents() {
    userLabel.setName("performanceUser");
    benchmarkBox.setName("performanceBenchmark");
    startField.setName("performanceStart");
    endField.setName("performanceEnd");
    compareButton.setName("performanceCompareButton");
    messageLabel.setName("performanceMessage");
    portfolioReturnLabel.setName("performancePortfolioReturn");
    portfolioRealLabel.setName("performancePortfolioReal");
    benchmarkTitleLabel.setName("performanceBenchmarkTitle");
    benchmarkReturnLabel.setName("performanceBenchmarkReturn");
    benchmarkRealLabel.setName("performanceBenchmarkReal");
    inflationLabel.setName("performanceInflation");
    benchmarkBadge.setName("performanceBenchmarkBadge");
    inflationBadge.setName("performanceInflationBadge");
    summaryText.setName("performanceSummary");
    emptyLabel.setName("performanceEmpty");
    chart.setName("performanceChart");
  }

  private static void onEdt(Runnable update) {
    if (SwingUtilities.isEventDispatchThread()) {
      update.run();
    } else {
      SwingUtilities.invokeLater(update);
    }
  }
}
