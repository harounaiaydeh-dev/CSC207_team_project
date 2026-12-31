package view.risk;

import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.risk.RiskController;
import interface_adapter.risk.RiskState;
import interface_adapter.risk.RiskViewModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.time.LocalDate;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;
import view.common.AppStyle;
import view.common.CardPanel;
import view.common.CompareTable;
import view.common.CurrentCardPanel;
import view.common.EmptyState;
import view.common.LineIcon;
import view.common.NavIcon;
import view.common.PageHeader;
import view.common.RoundedLabel;
import view.common.SegmentedBox;
import view.common.SessionTask;
import view.common.SplitPage;
import view.common.StyledButton;

/**
 * The risk screen: how much the portfolio swings, its worst drop, whether the return was worth the
 * risk, how it moves with the market, and which holdings move together.
 *
 * <p>Like every View, it only reads input, calls the controller, and displays the state in its
 * ViewModel. Hovering over a measure explains it.
 */
public class RiskView extends JPanel {
  private static final String[] BENCHMARK_NAMES = {"S&P 500 (SPY)", "S&P/TSX 60 (XIU)"};
  private static final String[] BENCHMARK_SYMBOLS = {"SPY", "XIU"};
  private static final String RESULTS_CARD = "results";
  private static final String EMPTY_CARD = "empty";
  private static final String NO_RESULTS = "Choose a range, then press Measure risk.";
  private static final String LOGGED_OUT = "Log in to measure your risk.";
  private static final String DEFAULT_RISK_FREE_RATE = "3";
  private static final String QUESTION = "How risky is your portfolio?";
  private static final String SUBTITLE = "How much it swings, and whether that paid off";

  /** The most holdings whose comparison still fits in the narrow column. */
  private static final int MOST_IN_COLUMN = 9;

  private final RiskController controller;
  private final RiskViewModel viewModel;
  private final LoggedInViewModel session;
  private final SessionTask marketTask;

  private final JLabel userLabel = new JLabel(" ");
  private final PageHeader header = new PageHeader(QUESTION, SUBTITLE, userLabel);
  private final JPanel bannerArea = new JPanel(new BorderLayout());
  private final JComboBox<String> benchmarkBox = new JComboBox<>(BENCHMARK_NAMES);
  private final SegmentedBox rangeBox = new SegmentedBox("3M", "6M", "1Y", "All");
  private final JTextField riskFreeField = new JTextField(DEFAULT_RISK_FREE_RATE, 6);
  private final JButton measureButton = new StyledButton("Measure risk", true);
  private final JLabel messageLabel = RoundedLabel.banner();

  private final JLabel volatilityLabel = new JLabel("-");
  private final JLabel volatilityNote = new JLabel(" ");
  private final JLabel drawdownLabel = new JLabel("-");
  private final JLabel drawdownNote = new JLabel(" ");
  private final JLabel sharpeLabel = new JLabel("-");
  private final JLabel sharpeNote = new JLabel(" ");
  private final JLabel betaLabel = new JLabel("-");
  private final JLabel betaNote = new JLabel(" ");
  private final JTextArea summaryText = AppStyle.paragraph("", AppStyle.BASE.deriveFont(16f));
  private final JLabel basisLabel = new JLabel(" ");
  private final DrawdownChart chart = new DrawdownChart();
  private final JLabel benchmarkLegend = new JLabel(" ");
  private final JLabel benchmarkHeading = new JLabel(" ");
  private final JPanel legend = buildLegend();
  private final CardPanel measures = new CardPanel(new BorderLayout(0, 6));
  private final CardPanel correlationCard = new CardPanel(new BorderLayout(0, 10));

  /** Where the comparison of the holdings goes when there are too many for the column. */
  private final JPanel wideArea = new JPanel(new BorderLayout());

  private final JPanel narrowArea = new JPanel(new BorderLayout());
  private final CorrelationTable correlations = new CorrelationTable();
  private final JLabel correlationNote = new JLabel(" ");
  private final JPanel correlationScale = buildScale();

  private final JLabel emptyLabel = new JLabel(NO_RESULTS);
  private final CardLayout resultCards = new CardLayout();
  private final JPanel resultArea = new CurrentCardPanel(resultCards);

  /**
   * Creates the risk screen.
   *
   * @param controller starts the measurement
   * @param viewModel holds what this screen displays
   * @param session says who is logged in
   */
  public RiskView(RiskController controller, RiskViewModel viewModel, LoggedInViewModel session) {
    super(new BorderLayout());
    this.controller = controller;
    this.viewModel = viewModel;
    this.session = session;
    marketTask = new SessionTask(session);

    setOpaque(false);
    nameComponents();
    bannerArea.setOpaque(false);
    bannerArea.setBorder(BorderFactory.createEmptyBorder(4, SplitPage.EDGE, 6, SplitPage.EDGE));
    bannerArea.add(messageLabel, BorderLayout.CENTER);
    bannerArea.addComponentListener(
        new ComponentAdapter() {
          @Override
          public void componentResized(ComponentEvent e) {
            fitBanner();
          }
        });
    hideBanner();
    add(bannerArea, BorderLayout.NORTH);
    narrowArea.setOpaque(false);
    wideArea.setOpaque(false);
    buildMeasures();
    buildCorrelations();
    add(
        new SplitPage(buildMain(), List.of(buildForm(), measures, narrowArea)).inScrollPane(),
        BorderLayout.CENTER);

    rangeBox.addActionListener(
        e -> {
          // Once there are results, picking another range updates them straight away.
          if (measures.isVisible()) {
            measure();
          }
        });
    measureButton.addActionListener(e -> measure());
    riskFreeField.addActionListener(e -> measure());
    viewModel.addPropertyChangeListener(
        e -> marketTask.publishForOwner(() -> show((RiskState) e.getNewValue())));
    session.addPropertyChangeListener(
        e -> onEdt(() -> sessionChanged((LoggedInState) e.getNewValue())));
    sessionChanged(session.getState());
  }

  /** Keeps price requests off Swing's event thread in the integrated app. */
  public void enableBackgroundMarketData() {
    marketTask.enableBackground();
  }

  // ---- actions ----

  private void measure() {
    if (marketTask.isRunning()) {
      return;
    }
    String username = session.getState().getUsername();
    if (username.isEmpty()) {
      showBanner("Please log in to measure your risk.", true);
      return;
    }
    double riskFreeRate;
    try {
      riskFreeRate = Double.parseDouble(riskFreeField.getText().replace("%", "").trim());
    } catch (NumberFormatException e) {
      AppStyle.setInvalid(riskFreeField, true);
      riskFreeField.requestFocusInWindow();
      showBanner("The risk-free rate must be a number, like 3 or 4.25.", true);
      return;
    }
    LocalDate today = LocalDate.now();
    LocalDate start = rangeStart(String.valueOf(rangeBox.getSelectedItem()), today);
    String benchmark = BENCHMARK_SYMBOLS[benchmarkBox.getSelectedIndex()];
    marketTask.run(
        () -> controller.execute(username, start, today, benchmark, riskFreeRate),
        busy -> {
          measureButton.setEnabled(!busy);
          measureButton.setText(busy ? "Measuring..." : "Measure risk");
        },
        () -> showBanner("Something went wrong while measuring your risk.", true));
  }

  /** Returns the first date of a range, or null for everything since the first investment. */
  static LocalDate rangeStart(String range, LocalDate today) {
    switch (range) {
      case "3M":
        return today.minusMonths(3);
      case "6M":
        return today.minusMonths(6);
      case "1Y":
        return today.minusYears(1);
      default:
        return null;
    }
  }

  /** Clears old results when someone logs in or out. */
  private void sessionChanged(LoggedInState state) {
    viewModel.setState(new RiskState());
    showResults(false);
    header.setText(QUESTION, SUBTITLE);
    benchmarkBox.setSelectedIndex(0);
    // Three months reuses the daily prices other screens have already saved.
    rangeBox.setSelectedIndex(0);
    riskFreeField.setText(DEFAULT_RISK_FREE_RATE);
    hideBanner();
    userLabel.setText(state.isLoggedIn() ? "Signed in as " + state.getUsername() : "Not signed in");
    emptyLabel.setText(state.isLoggedIn() ? NO_RESULTS : LOGGED_OUT);
  }

  // ---- displaying the state ----

  private void show(RiskState state) {
    if (!state.getError().isEmpty()) {
      // Numbers for another range would be misleading next to this message.
      showBanner(state.getError(), true);
      emptyLabel.setText(NO_RESULTS);
      header.setText(QUESTION, SUBTITLE);
      showResults(false);
      return;
    }
    if (state.getWarning().isEmpty()) {
      hideBanner();
    } else {
      showBanner(AppStyle.withDateLabels(state.getWarning()), false);
    }
    volatilityLabel.setText(state.getVolatility());
    volatilityNote.setText(state.getVolatilityNote());
    drawdownLabel.setText(state.getMaxDrawdown());
    drawdownNote.setText(AppStyle.withDateLabels(state.getMaxDrawdownNote()));
    sharpeLabel.setText(state.getSharpeRatio());
    sharpeNote.setText(state.getSharpeRatioNote());
    betaLabel.setText(state.getBeta());
    betaNote.setText(state.getBetaNote());
    summaryText.setText(AppStyle.withDateLabels(state.getSummary()));
    basisLabel.setText(AppStyle.withDateLabels(state.getBasis()));

    chart.setData(
        state.getDates(),
        state.getPortfolioDrawdowns(),
        state.getBenchmarkDrawdowns(),
        state.getBenchmarkName());
    String market = state.getBenchmarkName();
    benchmarkLegend.setText(market);
    benchmarkLegend.setVisible(!market.isEmpty());
    benchmarkHeading.setText(market.isEmpty() ? "Market" : market);
    header.setText(
        state.getHeadline(), market.isEmpty() ? "Your risk" : "Your risk against the " + market);

    boolean comparable = state.getTickers().size() > 1;
    correlations.setData(state.getTickers(), state.getCorrelations());
    correlations.setVisible(comparable);
    correlationScale.setVisible(comparable);
    correlationNote.setText(
        comparable
            ? "Holdings that move independently spread your risk best."
            : "Hold at least two investments to compare them.");
    boolean fits = state.getTickers().size() <= MOST_IN_COLUMN;
    (fits ? narrowArea : wideArea).add(correlationCard, BorderLayout.CENTER);
    showResults(true);
    SwingUtilities.invokeLater(() -> header.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
  }

  /** Switches between the results and the introduction. */
  private void showResults(boolean results) {
    resultCards.show(resultArea, results ? RESULTS_CARD : EMPTY_CARD);
    legend.setVisible(results);
    measures.setVisible(results);
    correlationCard.setVisible(results);
    revalidate();
    repaint();
  }

  private void hideBanner() {
    messageLabel.setVisible(false);
    bannerArea.setVisible(false);
  }

  private void showBanner(String message, boolean error) {
    // HTML lets a long warning wrap; the escaping keeps the message itself plain text.
    String safe = message.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>");
    messageLabel.setText("<html>" + safe + "</html>");
    messageLabel.setForeground(error ? AppStyle.ERROR_TEXT : AppStyle.WARNING_TEXT);
    messageLabel.setBackground(error ? AppStyle.ERROR_BACKGROUND : AppStyle.WARNING_BACKGROUND);
    messageLabel.setVisible(true);
    bannerArea.setVisible(true);
    fitBanner();
  }

  /** Makes the banner tall enough for its wrapped text, which a label does not do by itself. */
  private void fitBanner() {
    Container card = messageLabel.getParent();
    View text = (View) messageLabel.getClientProperty(BasicHTML.propertyKey);
    if (text == null || card.getWidth() == 0) {
      return;
    }
    Insets around = card.getInsets();
    Insets inside = messageLabel.getInsets();
    int width = card.getWidth() - around.left - around.right;
    text.setSize(width - inside.left - inside.right, 0);
    int height = (int) Math.ceil(text.getPreferredSpan(View.Y_AXIS)) + inside.top + inside.bottom;
    messageLabel.setPreferredSize(new Dimension(1, height));
    revalidate();
  }

  // ---- building the layout ----

  /** The headline, the range picker, and the chart with a summary under it. */
  private JPanel buildMain() {
    rangeBox.setToolTipText("How far back to measure");
    rangeBox.getAccessibleContext().setAccessibleName("Range");
    JPanel controls = new JPanel(new BorderLayout(12, 0));
    controls.setOpaque(false);
    controls.setBorder(BorderFactory.createEmptyBorder(0, 12, 4, 0));
    controls.add(legend, BorderLayout.CENTER);
    controls.add(rangeBox, BorderLayout.EAST);
    JPanel head = new JPanel(new BorderLayout());
    head.setOpaque(false);
    head.add(header, BorderLayout.NORTH);
    head.add(controls, BorderLayout.CENTER);

    CardPanel summary = new CardPanel(new BorderLayout(0, 8));
    summary.add(AppStyle.cardTitle("In plain words"), BorderLayout.NORTH);
    summary.add(summaryText, BorderLayout.CENTER);
    JPanel notes = new JPanel(new BorderLayout(12, 0));
    notes.setOpaque(false);
    notes.add(quiet(new JLabel("Past risk does not predict future risk.")), BorderLayout.WEST);
    notes.add(quiet(basisLabel), BorderLayout.EAST);
    summary.add(notes, BorderLayout.SOUTH);
    JPanel under = new JPanel(new BorderLayout(0, SplitPage.GAP));
    under.setOpaque(false);
    under.add(summary, BorderLayout.NORTH);
    under.add(wideArea, BorderLayout.CENTER);
    JPanel results = new JPanel(new BorderLayout(0, 10));
    results.setOpaque(false);
    results.add(chart, BorderLayout.CENTER);
    results.add(under, BorderLayout.SOUTH);

    JPanel introduction =
        EmptyState.page(
            NavIcon.RISK,
            "Find out how risky your portfolio is",
            emptyLabel,
            "How much it swings",
            "Its worst drop",
            "Which holdings move together");
    introduction.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
    resultArea.add(results, RESULTS_CARD);
    resultArea.add(introduction, EMPTY_CARD);
    JPanel main = new JPanel(new BorderLayout());
    main.setOpaque(false);
    main.add(head, BorderLayout.NORTH);
    main.add(resultArea, BorderLayout.CENTER);
    return main;
  }

  private JPanel buildLegend() {
    return AppStyle.row(
        18,
        List.of(
            legendItem(new JLabel("You"), DrawdownChart.PORTFOLIO_COLOUR, false),
            legendItem(benchmarkLegend, DrawdownChart.BENCHMARK_COLOUR, true)));
  }

  private JPanel buildForm() {
    benchmarkBox.setToolTipText("Market index to compare your portfolio with");
    riskFreeField.setToolTipText(
        "What safe savings earn, such as a government Treasury bill. Used by the Sharpe ratio.");
    JPanel fields = new JPanel(new GridBagLayout());
    fields.setOpaque(false);
    addField(fields, 0, "Compare with", benchmarkBox, 1.4);
    addField(fields, 1, "Safe rate (% a year)", riskFreeField, 0.6);
    CardPanel card = new CardPanel(new BorderLayout(0, 12));
    card.add(AppStyle.cardTitle("Measure risk"), BorderLayout.NORTH);
    card.add(fields, BorderLayout.CENTER);
    card.add(measureButton, BorderLayout.SOUTH);
    return card;
  }

  private static void addField(
      JPanel panel, int column, String text, JComponent field, double weight) {
    JLabel label = AppStyle.caption(text);
    label.setLabelFor(field);
    AppStyle.styleField(field);
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = column;
    c.weightx = weight;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.gridy = 0;
    c.insets = new Insets(0, column == 0 ? 0 : 10, 5, 0);
    panel.add(label, c);
    c.gridy = 1;
    c.insets = new Insets(0, column == 0 ? 0 : 10, 0, 0);
    panel.add(field, c);
  }

  private void buildMeasures() {
    CompareTable table = new CompareTable(new JLabel("You"), benchmarkHeading);
    addMeasure(
        table,
        "Yearly swing",
        "Volatility",
        "How much your portfolio typically swings in a year. Higher means a bumpier ride.",
        volatilityLabel,
        volatilityNote);
    addMeasure(
        table,
        "Worst drop",
        "Maximum drawdown",
        "The worst drop from a high point to the low point after it.",
        drawdownLabel,
        drawdownNote);
    addMeasure(
        table,
        "Reward for the risk",
        "Sharpe ratio",
        "The return above the safe rate for each unit of risk. Higher is better, and below 0 means"
            + " safe savings would have done better.",
        sharpeLabel,
        sharpeNote);
    addMeasure(
        table,
        "Moves with the market",
        "Beta",
        "How strongly you move with the market. 1 moves like the market, 0.5 half as much, and 0"
            + " independently.",
        betaLabel,
        betaNote);
    measures.add(AppStyle.cardTitle("You against the market"), BorderLayout.NORTH);
    measures.add(table, BorderLayout.CENTER);
  }

  private static void addMeasure(
      CompareTable table,
      String name,
      String technicalName,
      String explanation,
      JLabel value,
      JLabel market) {
    value
        .getAccessibleContext()
        .setAccessibleDescription(name + " (" + technicalName + "). " + explanation);
    table.addRow(new JLabel(name), new JLabel(technicalName), explanation, value, market);
  }

  private void buildCorrelations() {
    JPanel head = new JPanel(new BorderLayout());
    head.setOpaque(false);
    head.add(AppStyle.cardTitle("Which holdings move together"), BorderLayout.WEST);
    head.add(correlationScale, BorderLayout.EAST);
    correlationCard.add(head, BorderLayout.NORTH);
    correlationCard.add(correlations, BorderLayout.CENTER);
    correlationCard.add(quiet(correlationNote), BorderLayout.SOUTH);
  }

  private static JPanel buildScale() {
    JPanel scale =
        AppStyle.row(
            6, List.of(quiet(new JLabel("-1")), CorrelationTable.scale(), quiet(new JLabel("1"))));
    scale.setToolTipText("-1 means always in opposite directions, 1 means always together");
    return scale;
  }

  /** Small grey text inside a bubble. */
  private static JLabel quiet(JLabel label) {
    label.setFont(AppStyle.SMALL);
    label.setForeground(AppStyle.MUTED);
    // Text can come out slightly wider than measured on high-resolution screens.
    label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
    return label;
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
    userLabel.setName("riskUser");
    benchmarkBox.setName("riskBenchmark");
    rangeBox.setName("riskRange");
    riskFreeField.setName("riskFreeRate");
    measureButton.setName("riskMeasureButton");
    messageLabel.setName("riskMessage");
    volatilityLabel.setName("riskVolatility");
    drawdownLabel.setName("riskDrawdown");
    sharpeLabel.setName("riskSharpe");
    betaLabel.setName("riskBeta");
    summaryText.setName("riskSummary");
    basisLabel.setName("riskBasis");
    chart.setName("riskChart");
    correlations.setName("riskCorrelations");
    emptyLabel.setName("riskEmpty");
  }

  private static void onEdt(Runnable update) {
    if (SwingUtilities.isEventDispatchThread()) {
      update.run();
    } else {
      SwingUtilities.invokeLater(update);
    }
  }
}
