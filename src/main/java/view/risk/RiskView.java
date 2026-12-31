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
import java.awt.GridLayout;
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
import view.common.EmptyState;
import view.common.LineIcon;
import view.common.NavIcon;
import view.common.PageHeader;
import view.common.PagePanel;
import view.common.RoundedLabel;
import view.common.SegmentedBox;
import view.common.SessionTask;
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

  private final RiskController controller;
  private final RiskViewModel viewModel;
  private final LoggedInViewModel session;
  private final SessionTask marketTask;

  private final JLabel userLabel = new JLabel(" ");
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
  private final JTextArea summaryText = new JTextArea();
  private final JLabel basisLabel = new JLabel(" ");
  private final DrawdownChart chart = new DrawdownChart();
  private final JLabel benchmarkLegend = new JLabel(" ");
  private final CorrelationTable correlations = new CorrelationTable();
  private final JLabel correlationNote = new JLabel(" ");
  private final JPanel correlationScale = buildScale();

  private final JLabel emptyLabel = new JLabel(NO_RESULTS);
  private final CardLayout resultCards = new CardLayout();
  private final JPanel resultArea = new JPanel(resultCards);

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

    setBackground(AppStyle.PAGE);
    setBorder(BorderFactory.createEmptyBorder(20, 24, 24, 24 - PagePanel.GUTTER));
    nameComponents();

    JPanel top = new JPanel(new GridBagLayout());
    top.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.insets = new Insets(0, 0, 16, PagePanel.GUTTER);
    top.add(
        new PageHeader(
            "Risk", "How much your portfolio swings, and whether it paid off", userLabel),
        c);
    top.add(buildForm(), c);
    add(top, BorderLayout.NORTH);

    final JPanel emptyPage =
        EmptyState.page(
            NavIcon.RISK,
            "Find out how risky your portfolio is",
            emptyLabel,
            "How much it swings",
            "Its worst drop",
            "Which holdings move together");
    resultArea.setOpaque(false);
    resultArea.add(buildResults().inScrollPane(), RESULTS_CARD);
    resultArea.add(emptyPage, EMPTY_CARD);
    add(resultArea, BorderLayout.CENTER);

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
    benchmarkBox.setSelectedIndex(0);
    // Three months reuses the daily prices other screens have already saved.
    rangeBox.setSelectedIndex(0);
    riskFreeField.setText(DEFAULT_RISK_FREE_RATE);
    messageLabel.setVisible(false);
    userLabel.setText(state.isLoggedIn() ? "Signed in as " + state.getUsername() : "Not signed in");
    emptyLabel.setText(state.isLoggedIn() ? NO_RESULTS : LOGGED_OUT);
    resultCards.show(resultArea, EMPTY_CARD);
  }

  // ---- displaying the state ----

  private void show(RiskState state) {
    if (!state.getError().isEmpty()) {
      // Numbers for another range would be misleading next to this message.
      showBanner(state.getError(), true);
      emptyLabel.setText(NO_RESULTS);
      resultCards.show(resultArea, EMPTY_CARD);
      return;
    }
    if (state.getWarning().isEmpty()) {
      messageLabel.setVisible(false);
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
    benchmarkLegend.setText(state.getBenchmarkName());
    benchmarkLegend.setVisible(!state.getBenchmarkName().isEmpty());

    boolean comparable = state.getTickers().size() > 1;
    correlations.setData(state.getTickers(), state.getCorrelations());
    correlations.setVisible(comparable);
    correlationScale.setVisible(comparable);
    correlationNote.setText(
        comparable
            ? "Holdings that move independently spread your risk best"
            : "Hold at least two investments to compare them");
    resultCards.show(resultArea, RESULTS_CARD);
    SwingUtilities.invokeLater(
        () -> volatilityLabel.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
  }

  private void showBanner(String message, boolean error) {
    // HTML lets a long warning wrap; the escaping keeps the message itself plain text.
    String safe = message.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>");
    messageLabel.setText("<html>" + safe + "</html>");
    messageLabel.setForeground(error ? AppStyle.ERROR_TEXT : AppStyle.WARNING_TEXT);
    messageLabel.setBackground(error ? AppStyle.ERROR_BACKGROUND : AppStyle.WARNING_BACKGROUND);
    messageLabel.setVisible(true);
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

  private JPanel buildForm() {
    benchmarkBox.setToolTipText("Market index to compare your portfolio with");
    rangeBox.setToolTipText("How far back to measure");
    riskFreeField.setToolTipText(
        "What safe savings earn, such as a government Treasury bill. Used by the Sharpe ratio.");
    JPanel fields = new JPanel(new GridBagLayout());
    fields.setOpaque(false);
    addField(fields, 0, "Compare with", benchmarkBox, 1.2);
    addField(fields, 1, "Range", rangeBox, 1.2);
    addField(fields, 2, "Risk-free rate (% a year)", riskFreeField, 0.6);
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 3;
    c.gridy = 1;
    c.insets = new Insets(0, 4, 0, 0);
    fields.add(measureButton, c);

    messageLabel.setVisible(false);
    CardPanel card = new CardPanel(new BorderLayout(0, 14));
    card.add(fields, BorderLayout.CENTER);
    card.add(messageLabel, BorderLayout.SOUTH);
    card.addComponentListener(
        new ComponentAdapter() {
          @Override
          public void componentResized(ComponentEvent e) {
            fitBanner();
          }
        });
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
    c.anchor = GridBagConstraints.LINE_START;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.gridy = 0;
    c.insets = new Insets(0, 0, 4, 12);
    panel.add(label, c);
    c.gridy = 1;
    c.insets = new Insets(0, 0, 0, 12);
    panel.add(field, c);
  }

  private PagePanel buildResults() {
    JPanel stats = new JPanel(new GridLayout(1, 4, 16, 0));
    stats.setOpaque(false);
    stats.add(
        measureCard(
            "Volatility",
            volatilityLabel,
            volatilityNote,
            "How much your portfolio typically swings in a year. Higher means a bumpier ride."));
    stats.add(
        measureCard(
            "Maximum drawdown",
            drawdownLabel,
            drawdownNote,
            "The worst drop from a high point to the low point after it."));
    stats.add(
        measureCard(
            "Sharpe ratio",
            sharpeLabel,
            sharpeNote,
            "The return above the risk-free rate for each unit of risk. Higher is better, and below"
                + " 0 means safe savings would have done better."));
    stats.add(
        measureCard(
            "Beta",
            betaLabel,
            betaNote,
            "How strongly you move with the market. 1 moves like the market, 0.5 half as much, and"
                + " 0 independently."));

    summaryText.setFont(AppStyle.BASE);
    summaryText.setForeground(AppStyle.TEXT);
    summaryText.setEditable(false);
    summaryText.setFocusable(false);
    summaryText.setOpaque(false);
    summaryText.setLineWrap(true);
    summaryText.setWrapStyleWord(true);
    summaryText.setBorder(null);
    CardPanel summary = new CardPanel(new BorderLayout());
    summary.add(summaryText, BorderLayout.CENTER);

    final PagePanel page = new PagePanel(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.BOTH;
    c.insets = new Insets(0, 0, 16, 0);
    page.add(stats, c);
    page.add(summary, c);
    page.add(buildChartCard(), c);
    page.add(buildCorrelationCard(), c);
    JLabel footnote = new JLabel("Past risk does not predict future risk.");
    footnote.setFont(AppStyle.SMALL);
    footnote.setForeground(AppStyle.MUTED);
    c.insets = new Insets(0, 4, 0, 0);
    c.weighty = 1;
    c.anchor = GridBagConstraints.NORTH;
    c.fill = GridBagConstraints.HORIZONTAL;
    page.add(footnote, c);
    return page;
  }

  private static JPanel measureCard(String name, JLabel value, JLabel note, String explanation) {
    CardPanel card = AppStyle.statCard(AppStyle.caption(name), value, note);
    card.setToolTipText(explanation);
    value.getAccessibleContext().setAccessibleDescription(name + ". " + explanation);
    return card;
  }

  private JPanel buildChartCard() {
    JPanel legend =
        AppStyle.row(
            16,
            List.of(
                legendItem(new JLabel("Your portfolio"), DrawdownChart.PORTFOLIO_COLOUR),
                legendItem(benchmarkLegend, DrawdownChart.BENCHMARK_COLOUR)));
    CardPanel card = new CardPanel(new BorderLayout(0, 10));
    card.add(heading("Drops from your highest value so far", basisLabel), BorderLayout.NORTH);
    card.add(chart, BorderLayout.CENTER);
    card.add(legend, BorderLayout.SOUTH);
    return card;
  }

  private JPanel buildCorrelationCard() {
    CardPanel card = new CardPanel(new BorderLayout(0, 12));
    card.add(heading("Which holdings move together", correlationNote), BorderLayout.NORTH);
    card.add(correlations, BorderLayout.CENTER);
    card.add(correlationScale, BorderLayout.SOUTH);
    return card;
  }

  private static JPanel buildScale() {
    JLabel opposite = new JLabel("-1 opposite");
    JLabel together = new JLabel("1 together");
    for (JLabel label : List.of(opposite, together)) {
      label.setFont(AppStyle.SMALL);
      label.setForeground(AppStyle.MUTED);
      label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
    }
    return AppStyle.row(10, List.of(opposite, CorrelationTable.scale(), together));
  }

  private static JPanel heading(String text, JLabel note) {
    JLabel title = new JLabel(text);
    title.setFont(AppStyle.CARD_TITLE);
    title.setForeground(AppStyle.TEXT);
    note.setFont(AppStyle.SMALL);
    note.setForeground(AppStyle.MUTED);
    // Text can come out slightly wider than measured on high-resolution screens.
    title.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
    note.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
    JPanel heading = new JPanel(new BorderLayout(16, 0));
    heading.setOpaque(false);
    heading.add(title, BorderLayout.WEST);
    heading.add(note, BorderLayout.EAST);
    return heading;
  }

  private static JLabel legendItem(JLabel label, Color colour) {
    label.setFont(AppStyle.BASE);
    label.setForeground(AppStyle.TEXT);
    label.setIcon(new LineIcon(colour, false));
    label.setIconTextGap(8);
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
