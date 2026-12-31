package view.rebalance;

import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.rebalance.DriftTableRow;
import interface_adapter.rebalance.RebalanceController;
import interface_adapter.rebalance.RebalanceState;
import interface_adapter.rebalance.RebalanceViewModel;
import interface_adapter.rebalance.TradeTableRow;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import view.common.AppStyle;
import view.common.CardPanel;
import view.common.EmptyState;
import view.common.NavIcon;
import view.common.PageHeader;
import view.common.PagePanel;
import view.common.RoundedLabel;
import view.common.SessionTask;
import view.common.StyledButton;
import view.common.SwatchIcon;
import view.common.TableStyle;

/**
 * The Rebalancing Planner screen (UC5).
 *
 * <p>Layout, top to bottom: a header; a form for the target allocation and drift threshold; then
 * the results: three summary cards, a verdict, a table comparing current and target weights, and
 * the suggested trades.
 *
 * <p>Like every View, it only reads input, calls the controller, and displays the state in its
 * ViewModel. It uses the shared look in {@code view.common} so it matches the other screens.
 *
 * <p>Accessibility: every result is shown as text; drift statuses and trade sides are written in
 * words, so colour is never the only signal.
 */
public class RebalanceView extends JPanel {
  /** Asset classes the user can target: what is shown, and the name sent to the use case. */
  private static final String[] CLASS_LABELS = {"Stocks", "Bonds", "Commodities", "Cash"};

  private static final String[] CLASS_NAMES = {"STOCK", "BOND", "COMMODITY", "CASH"};
  private static final double[] DEFAULT_TARGETS = {60, 30, 0, 10};

  private static final String[] DRIFT_COLUMNS = {
    "Asset class", "Current", "Target", "Drift", "Status"
  };
  private static final String[] CLASS_TRADE_COLUMNS = {"Action", "Asset class", "Amount"};
  private static final String[] HOLDING_TRADE_COLUMNS = {
    "Action", "Ticker", "Asset class", "Shares", "Amount"
  };
  private static final String RESULTS_CARD = "results";
  private static final String EMPTY_CARD = "empty";
  private static final String TRADES_CARD = "trades";
  private static final String NO_TRADES_CARD = "noTrades";
  private static final String NO_RESULTS = "Enter your target mix, then press Plan rebalance.";
  private static final String LOGGED_OUT = "Log in to plan a rebalance of your portfolio.";

  private final RebalanceController controller;
  private final RebalanceViewModel viewModel;
  private final LoggedInViewModel loggedInViewModel;
  private final SessionTask marketTask;

  private final JLabel userLabel = new JLabel(" ");

  private final JTextField[] targetFields = new JTextField[CLASS_NAMES.length];
  private final JTextField thresholdField = new JTextField(5);
  private final JLabel totalLabel = new JLabel(" ");
  private final JButton planButton = new StyledButton("Plan rebalance", true);
  private final JButton resetButton = new StyledButton("Reset", false);
  private final JLabel messageLabel = RoundedLabel.banner();

  private final JLabel totalValueLabel = new JLabel("-");
  private final JLabel thresholdLabel = new JLabel("-");
  private final JLabel classesToAdjustLabel = new JLabel("-");
  private final JLabel classesToAdjustNote = new JLabel(" ");
  private final JLabel verdictBadge = RoundedLabel.badge();
  private final JTextArea verdictText = new JTextArea();
  private final JLabel warningLabel = RoundedLabel.banner();

  private final DefaultTableModel driftModel = readOnlyModel(DRIFT_COLUMNS);
  private final JTable driftTable = new JTable(driftModel);
  private final DefaultTableModel classTradeModel = readOnlyModel(CLASS_TRADE_COLUMNS);
  private final JTable classTradeTable = new JTable(classTradeModel);
  private final DefaultTableModel holdingTradeModel = readOnlyModel(HOLDING_TRADE_COLUMNS);
  private final JTable holdingTradeTable = new JTable(holdingTradeModel);
  private final JPanel holdingTradeSection = new JPanel(new BorderLayout(0, 6));
  private final JLabel unheldNote = new JLabel();
  private final JLabel noTradesLabel = new JLabel(" ");
  private final CardLayout tradeCards = new CardLayout();
  private final JPanel tradeArea = new JPanel(tradeCards);

  private final JLabel emptyLabel = new JLabel(NO_RESULTS);
  private final Map<JButton, double[]> presets = new LinkedHashMap<>();
  private final CardLayout resultCards = new CardLayout();
  private final JPanel resultArea = new JPanel(resultCards);

  /** The drift rows on screen, so the renderer can colour each status. */
  private List<DriftTableRow> shownDriftRows = new ArrayList<>();

  /**
   * Creates the rebalancing screen.
   *
   * @param controller starts the rebalancing planner use case
   * @param viewModel holds what this screen displays
   * @param loggedInViewModel says who is logged in
   */
  public RebalanceView(
      RebalanceController controller,
      RebalanceViewModel viewModel,
      LoggedInViewModel loggedInViewModel) {
    super(new BorderLayout());
    this.controller = controller;
    this.viewModel = viewModel;
    this.loggedInViewModel = loggedInViewModel;
    marketTask = new SessionTask(loggedInViewModel);

    for (int i = 0; i < targetFields.length; i++) {
      targetFields[i] = new JTextField(5);
    }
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
            "Rebalance",
            "Plan the trades that bring your portfolio back to your target mix",
            userLabel),
        c);
    top.add(buildForm(), c);
    add(top, BorderLayout.NORTH);

    final JPanel emptyPage =
        EmptyState.page(
            NavIcon.REBALANCE,
            "Get back to your target mix",
            emptyLabel,
            "How far each asset class has drifted",
            "What to buy and sell",
            "Nothing is traded for you");
    resultArea.setOpaque(false);
    resultArea.add(buildResults().inScrollPane(), RESULTS_CARD);
    resultArea.add(emptyPage, EMPTY_CARD);
    add(resultArea, BorderLayout.CENTER);

    planButton.addActionListener(e -> plan());
    resetButton.addActionListener(
        e -> {
          resetForm();
          hideBanner();
        });
    for (JTextField field : targetFields) {
      AppStyle.onTextChange(field, this::updateTotal);
      field.addActionListener(e -> plan());
    }
    thresholdField.addActionListener(e -> plan());
    viewModel.addPropertyChangeListener(
        e -> marketTask.publishForOwner(() -> show((RebalanceState) e.getNewValue())));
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

  /** Reads the form and asks the controller for a plan. */
  private void plan() {
    if (marketTask.isRunning()) {
      return;
    }
    String username = loggedInViewModel.getState().getUsername();
    if (username.isEmpty()) {
      showError("Please log in to plan a rebalance.");
      return;
    }
    Map<String, Double> targets = new LinkedHashMap<>();
    for (int i = 0; i < targetFields.length; i++) {
      String text = cleanNumber(targetFields[i].getText());
      if (text.isEmpty()) {
        continue;
      }
      Double percent = parse(text);
      if (percent == null) {
        markInvalid(targetFields[i]);
        showError("The target for " + CLASS_LABELS[i] + " must be a number, like 60 or 12.5.");
        return;
      }
      targets.put(CLASS_NAMES[i], percent);
    }
    Double threshold = parse(cleanNumber(thresholdField.getText()));
    if (threshold == null) {
      markInvalid(thresholdField);
      showError("The drift threshold must be a number, like 5.");
      return;
    }
    marketTask.run(
        () -> controller.execute(username, targets, threshold),
        busy -> {
          planButton.setEnabled(!busy);
          planButton.setText(busy ? "Planning..." : "Plan rebalance");
        },
        () -> showError("Unable to complete the rebalancing plan."));
  }

  /** Clears old results when someone logs in or out. */
  private void sessionChanged(LoggedInState session) {
    viewModel.setState(new RebalanceState());
    shownDriftRows = new ArrayList<>();
    driftModel.setRowCount(0);
    classTradeModel.setRowCount(0);
    holdingTradeModel.setRowCount(0);
    warningLabel.setText(" ");
    warningLabel.setVisible(false);
    resetForm();
    hideBanner();
    if (session.isLoggedIn()) {
      userLabel.setText("Signed in as " + session.getUsername());
      emptyLabel.setText(NO_RESULTS);
    } else {
      userLabel.setText("Not signed in");
      emptyLabel.setText(LOGGED_OUT);
    }
    resultCards.show(resultArea, EMPTY_CARD);
  }

  /** Shows the running total of the targets, so the user can see when they reach 100%. */
  private void updateTotal() {
    markPreset();
    double sum = 0;
    boolean hasNegative = false;
    for (JTextField field : targetFields) {
      String text = cleanNumber(field.getText());
      if (text.isEmpty()) {
        continue;
      }
      Double value = parse(text);
      if (value == null) {
        totalLabel.setText("Total: check your numbers");
        totalLabel.setForeground(AppStyle.ERROR_TEXT);
        return;
      }
      if (value < 0) {
        hasNegative = true;
      }
      sum += value;
    }
    if (hasNegative) {
      totalLabel.setText(
          String.format(
              Locale.CANADA, "Total: %s%% (targets cannot be negative)", formatNumber(sum)));
      totalLabel.setForeground(AppStyle.ERROR_TEXT);
      return;
    }
    boolean complete = Math.abs(sum - 100) <= 0.01;
    totalLabel.setText(
        complete
            ? String.format(Locale.CANADA, "Total: %s%% (ready)", formatNumber(sum))
            : String.format(Locale.CANADA, "Total: %s%% (must be 100%%)", formatNumber(sum)));
    totalLabel.setForeground(complete ? AppStyle.SUCCESS_TEXT : AppStyle.ERROR_TEXT);
  }

  /** Fills in the preset button that matches the targets, if there is one. */
  private void markPreset() {
    double[] targets = new double[targetFields.length];
    for (int i = 0; i < targets.length; i++) {
      Double value = parse(cleanNumber(targetFields[i].getText()));
      targets[i] = value == null ? -1 : value;
    }
    presets.forEach((chip, values) -> chip.setSelected(Arrays.equals(values, targets)));
  }

  // ---- displaying the state ----

  /** Displays the state the presenter put in the ViewModel. */
  private void show(RebalanceState state) {
    if (!state.getError().isEmpty()) {
      // Keep any earlier results on screen; just explain what went wrong.
      showError(state.getError());
      return;
    }
    hideBanner();

    totalValueLabel.setText(state.getTotalValue());
    thresholdLabel.setText("±" + state.getDriftThreshold());
    // Trades can touch more classes than this, because money moves into the ones within range too.
    long outside = state.getDriftTable().stream().filter(DriftTableRow::isOutsideThreshold).count();
    classesToAdjustLabel.setText(String.valueOf(outside));
    classesToAdjustNote.setText("of " + state.getDriftTable().size() + " asset classes");

    boolean needed = state.isRebalancingNeeded();
    verdictBadge.setText(needed ? "Rebalancing needed" : "On target");
    verdictBadge.setForeground(needed ? AppStyle.WARNING_TEXT : AppStyle.SUCCESS_TEXT);
    verdictBadge.setBackground(needed ? AppStyle.WARNING_BACKGROUND : AppStyle.SUCCESS_BACKGROUND);
    verdictText.setText(state.getMessage());
    warningLabel.setText(state.getWarning());
    warningLabel.setVisible(!state.getWarning().isEmpty());

    shownDriftRows = new ArrayList<>(state.getDriftTable());
    driftModel.setRowCount(0);
    for (DriftTableRow row : shownDriftRows) {
      driftModel.addRow(
          new Object[] {
            row.getAssetClass(), row.getCurrent(), row.getTarget(), row.getDrift(), row.getStatus()
          });
    }

    classTradeModel.setRowCount(0);
    Set<String> classesWithoutHoldings = new LinkedHashSet<>();
    for (TradeTableRow row : state.getAssetClassTrades()) {
      classTradeModel.addRow(new Object[] {row.getSide(), row.getAssetClass(), row.getAmount()});
      classesWithoutHoldings.add(shortName(row.getAssetClass()));
    }
    holdingTradeModel.setRowCount(0);
    for (TradeTableRow row : state.getHoldingTrades()) {
      holdingTradeModel.addRow(
          new Object[] {
            row.getSide(), row.getTicker(), row.getAssetClass(), row.getShares(), row.getAmount()
          });
      classesWithoutHoldings.remove(shortName(row.getAssetClass()));
    }
    holdingTradeSection.setVisible(!state.getHoldingTrades().isEmpty());
    unheldNote.setText(
        "You have no "
            + String.join(" or ", classesWithoutHoldings)
            + " yet, so there is no security to split that trade across."
            + " On the Dashboard, set Asset type to Cash to deposit money, or to Commodity"
            + " to add a commodity fund such as GLD.");
    unheldNote.setVisible(!classesWithoutHoldings.isEmpty());

    noTradesLabel.setText(
        "No trades needed. Every asset class is within "
            + state.getDriftThreshold()
            + " of its target.");
    tradeCards.show(tradeArea, needed ? TRADES_CARD : NO_TRADES_CARD);
    resultCards.show(resultArea, RESULTS_CARD);
    revalidate();
    repaint();
  }

  /** An asset class as it reads inside a sentence, e.g. "bonds". */
  private static String shortName(String assetClass) {
    return AppStyle.assetClassName(assetClass).toLowerCase(Locale.ROOT);
  }

  private static void markInvalid(JTextField field) {
    AppStyle.setInvalid(field, true);
    field.requestFocusInWindow();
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
    applyTargets(DEFAULT_TARGETS);
    thresholdField.setText(formatNumber(RebalanceController.DEFAULT_DRIFT_THRESHOLD_PERCENT));
    updateTotal();
  }

  private JButton presetChip(
      String label, double stocks, double bonds, double commodities, double cash) {
    JButton chip = AppStyle.chipButton(label);
    chip.setName("rebalancePreset" + label.replaceAll("[^A-Za-z0-9]", ""));
    chip.setToolTipText(
        String.format(
            Locale.CANADA,
            "Set targets to %.0f%% Stocks, %.0f%% Bonds, %.0f%% Commodities, %.0f%% Cash",
            stocks,
            bonds,
            commodities,
            cash));
    double[] values = {stocks, bonds, commodities, cash};
    presets.put(chip, values);
    chip.addActionListener(
        e -> {
          applyTargets(values);
          hideBanner();
        });
    return chip;
  }

  private void applyTargets(double[] values) {
    for (int i = 0; i < targetFields.length && i < values.length; i++) {
      targetFields[i].setText(formatNumber(values[i]));
    }
    updateTotal();
  }

  // ---- building the layout ----

  private JPanel buildForm() {
    final CardPanel card = new CardPanel(new BorderLayout(0, 12));
    JPanel titleRow = new JPanel(new BorderLayout());
    titleRow.setOpaque(false);
    JLabel title = new JLabel("Target allocation");
    title.setFont(AppStyle.CARD_TITLE);
    title.setForeground(AppStyle.TEXT);
    title.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
    JPanel leftHeader =
        AppStyle.row(
            8,
            List.of(
                title,
                presetChip("Balanced", 60, 30, 0, 10),
                presetChip("60/40", 60, 40, 0, 0),
                presetChip("Growth", 80, 15, 0, 5),
                presetChip("Conservative", 30, 50, 0, 20)));
    titleRow.add(leftHeader, BorderLayout.WEST);
    totalLabel.setFont(AppStyle.SMALL_BOLD);
    totalLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
    titleRow.add(totalLabel, BorderLayout.EAST);
    card.add(titleRow, BorderLayout.NORTH);

    JPanel fields = new JPanel(new GridBagLayout());
    fields.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.anchor = GridBagConstraints.LAST_LINE_START;
    c.fill = GridBagConstraints.HORIZONTAL;
    for (int i = 0; i < targetFields.length; i++) {
      JLabel label = addLabelledField(fields, c, i, CLASS_LABELS[i] + " (%)", targetFields[i]);
      label.setIcon(new SwatchIcon(AppStyle.colourFor(CLASS_NAMES[i])));
      label.setIconTextGap(6);
      targetFields[i].setToolTipText("Target percentage for " + CLASS_LABELS[i] + " (0–100)");
    }
    addLabelledField(fields, c, targetFields.length, "Drift threshold (%)", thresholdField);
    thresholdField.setToolTipText(
        "Rebalance only when an asset class drifts by at least this percentage");
    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
    buttons.setOpaque(false);
    buttons.add(planButton);
    buttons.add(Box.createHorizontalStrut(8));
    buttons.add(resetButton);
    c.gridx = targetFields.length + 1;
    c.gridy = 1;
    c.weightx = 0;
    c.insets = new Insets(0, 0, 0, 0);
    fields.add(buttons, c);
    card.add(fields, BorderLayout.CENTER);

    messageLabel.setVisible(false);
    card.add(messageLabel, BorderLayout.SOUTH);
    return card;
  }

  private PagePanel buildResults() {
    // Three summary cards in a row.
    JPanel stats = new JPanel(new GridLayout(1, 3, 16, 0));
    stats.setOpaque(false);
    stats.add(
        AppStyle.statCard(
            AppStyle.caption("Portfolio value"), totalValueLabel, new JLabel("At current prices")));
    stats.add(
        AppStyle.statCard(
            AppStyle.caption("Drift threshold"),
            thresholdLabel,
            new JLabel("Allowed distance from target")));
    stats.add(
        AppStyle.statCard(
            AppStyle.caption("Outside their range"), classesToAdjustLabel, classesToAdjustNote));

    // Verdict badge, the headline message and any stale-price warning.
    final CardPanel verdict = new CardPanel(new BorderLayout(0, 10));
    JPanel badgeRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
    badgeRow.setOpaque(false);
    badgeRow.add(verdictBadge);
    verdict.add(badgeRow, BorderLayout.NORTH);
    verdictText.setFont(AppStyle.BASE);
    verdictText.setForeground(AppStyle.TEXT);
    verdictText.setEditable(false);
    verdictText.setFocusable(false);
    verdictText.setOpaque(false);
    verdictText.setLineWrap(true);
    verdictText.setWrapStyleWord(true);
    verdictText.setBorder(null);
    verdict.add(verdictText, BorderLayout.CENTER);
    warningLabel.setForeground(AppStyle.WARNING_TEXT);
    warningLabel.setBackground(AppStyle.WARNING_BACKGROUND);
    warningLabel.setVisible(false);
    verdict.add(warningLabel, BorderLayout.SOUTH);

    // Current vs target for every asset class.
    CardPanel driftCard = new CardPanel(new BorderLayout(0, 12));
    driftCard.add(cardTitle("Current vs. target", driftTable), BorderLayout.NORTH);
    readOnly(driftTable, 1, 3, new DriftCell());
    driftCard.add(TableStyle.block(driftTable), BorderLayout.CENTER);

    // The suggested trades, by asset class and by holding.
    final CardPanel tradesCard = new CardPanel(new BorderLayout(0, 12));
    JPanel tradesHeader = new JPanel(new GridLayout(2, 1, 0, 2));
    tradesHeader.setOpaque(false);
    tradesHeader.add(cardTitle("Suggested trades", classTradeTable));
    JLabel tradesNote =
        new JLabel(
            "Brings every asset class back to its target. This is a plan only: nothing is traded.");
    tradesNote.setFont(AppStyle.SMALL);
    tradesNote.setForeground(AppStyle.MUTED);
    tradesHeader.add(tradesNote);
    tradesCard.add(tradesHeader, BorderLayout.NORTH);

    readOnly(classTradeTable, 2, 2, new TradeCell());
    readOnly(holdingTradeTable, 3, 4, new TradeCell());
    JPanel classSection = new JPanel(new BorderLayout(0, 6));
    classSection.setOpaque(false);
    classSection.add(AppStyle.caption("By asset class"), BorderLayout.NORTH);
    classSection.add(TableStyle.block(classTradeTable), BorderLayout.CENTER);
    holdingTradeSection.setOpaque(false);
    holdingTradeSection.add(AppStyle.caption("By holding"), BorderLayout.NORTH);
    holdingTradeSection.add(TableStyle.block(holdingTradeTable), BorderLayout.CENTER);
    unheldNote.setFont(AppStyle.SMALL);
    unheldNote.setForeground(AppStyle.MUTED);

    JPanel tradeTables = new JPanel(new GridBagLayout());
    tradeTables.setOpaque(false);
    GridBagConstraints t = new GridBagConstraints();
    t.gridx = 0;
    t.weightx = 1;
    t.fill = GridBagConstraints.HORIZONTAL;
    t.insets = new Insets(0, 0, 14, 0);
    tradeTables.add(classSection, t);
    tradeTables.add(holdingTradeSection, t);
    t.insets = new Insets(0, 0, 0, 0);
    tradeTables.add(unheldNote, t);

    noTradesLabel.setFont(AppStyle.BASE);
    noTradesLabel.setForeground(AppStyle.MUTED);
    tradeArea.setOpaque(false);
    tradeArea.add(tradeTables, TRADES_CARD);
    tradeArea.add(noTradesLabel, NO_TRADES_CARD);
    tradesCard.add(tradeArea, BorderLayout.CENTER);

    final PagePanel results = new PagePanel(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.insets = new Insets(0, 0, 16, 0);
    results.add(stats, c);
    results.add(verdict, c);
    results.add(driftCard, c);
    c.insets = new Insets(0, 0, 0, 0);
    results.add(tradesCard, c);
    // Pushes the cards to the top when the window is taller than they are.
    c.weighty = 1;
    results.add(filler(), c);
    return results;
  }

  private static JComponent filler() {
    JPanel filler = new JPanel();
    filler.setOpaque(false);
    return filler;
  }

  private static JLabel cardTitle(String text, JComponent describes) {
    JLabel title = new JLabel(text);
    title.setFont(AppStyle.CARD_TITLE);
    title.setForeground(AppStyle.TEXT);
    title.setLabelFor(describes);
    return title;
  }

  /** Styles a table that only shows results, so its rows cannot be selected. */
  private static void readOnly(JTable table, int firstRight, int lastRight, TableStyle.Cell cells) {
    TableStyle.apply(table, firstRight, lastRight, cells);
    table.setFocusable(false);
    table.setRowSelectionAllowed(false);
    table.getTableHeader().setResizingAllowed(false);
  }

  private static JLabel addLabelledField(
      JPanel panel, GridBagConstraints c, int column, String text, JComponent field) {
    JLabel label = AppStyle.caption(text);
    label.setLabelFor(field);
    AppStyle.styleField(field);
    c.gridx = column;
    c.weightx = 1.0;
    c.gridy = 0;
    c.insets = new Insets(0, 0, 4, 12);
    panel.add(label, c);
    c.gridy = 1;
    c.insets = new Insets(0, 0, 0, 12);
    panel.add(field, c);
    return label;
  }

  private static DefaultTableModel readOnlyModel(String[] columns) {
    return new DefaultTableModel(columns, 0) {
      @Override
      public boolean isCellEditable(int row, int column) {
        return false;
      }
    };
  }

  /** Names let tests (and screen readers) find each component. */
  private void nameComponents() {
    userLabel.setName("rebalanceUser");
    for (int i = 0; i < targetFields.length; i++) {
      targetFields[i].setName("rebalanceTarget" + CLASS_NAMES[i]);
    }
    thresholdField.setName("rebalanceThreshold");
    totalLabel.setName("rebalanceTargetTotal");
    planButton.setName("rebalancePlanButton");
    resetButton.setName("rebalanceResetButton");
    messageLabel.setName("rebalanceMessage");
    totalValueLabel.setName("rebalanceTotalValue");
    thresholdLabel.setName("rebalanceThresholdValue");
    classesToAdjustLabel.setName("rebalanceClassesToAdjust");
    verdictBadge.setName("rebalanceVerdict");
    verdictText.setName("rebalanceSummary");
    warningLabel.setName("rebalanceWarning");
    driftTable.setName("rebalanceDriftTable");
    classTradeTable.setName("rebalanceClassTradeTable");
    holdingTradeTable.setName("rebalanceHoldingTradeTable");
    unheldNote.setName("rebalanceUnheldNote");
    noTradesLabel.setName("rebalanceNoTrades");
    emptyLabel.setName("rebalanceEmpty");
  }

  // ---- small helpers ----

  /** Removes spaces and a trailing percent sign, so "60 %" and "60%" both work. */
  private static String cleanNumber(String text) {
    String cleaned = text.trim();
    if (cleaned.endsWith("%")) {
      cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
    }
    return cleaned;
  }

  /** Returns the number in the text, or null if it is not a finite number. */
  private static Double parse(String text) {
    try {
      double value = Double.parseDouble(text);
      return Double.isFinite(value) ? value : null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /** Shows whole numbers without decimals ("60") and others with up to two ("12.5"). */
  private static String formatNumber(double value) {
    if (Math.abs(value - Math.rint(value)) < 1e-9) {
      return String.valueOf((long) Math.rint(value));
    }
    String formatted = String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "");
    return formatted.endsWith(".") ? formatted.substring(0, formatted.length() - 1) : formatted;
  }

  private static void onEdt(Runnable update) {
    if (SwingUtilities.isEventDispatchThread()) {
      update.run();
    } else {
      SwingUtilities.invokeLater(update);
    }
  }

  // ---- renderers and small components ----

  /** Puts a colour swatch beside each asset class. */
  private static class AssetCell extends TableStyle.Cell {
    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      super.getTableCellRendererComponent(table, value, false, false, row, column);
      if ("Asset class".equals(table.getColumnName(column))) {
        setIcon(new SwatchIcon(AppStyle.colourFor(String.valueOf(value))));
        setText(AppStyle.assetClassName(String.valueOf(value)));
      }
      return this;
    }
  }

  /** Writes each drift status in colour as well as words. */
  private final class DriftCell extends AssetCell {
    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      super.getTableCellRendererComponent(table, value, selected, focused, row, column);
      if (column == 0) {
        setFont(AppStyle.BASE_BOLD);
      }
      if (column == 4 && row < shownDriftRows.size()) {
        boolean outside = shownDriftRows.get(row).isOutsideThreshold();
        showBadge(
            outside ? AppStyle.WARNING_TEXT : AppStyle.SUCCESS_TEXT,
            outside ? AppStyle.WARNING_BACKGROUND : AppStyle.SUCCESS_BACKGROUND);
      }
      return this;
    }
  }

  /** Shows BUY and SELL as badges in different colours. */
  private static final class TradeCell extends AssetCell {
    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      super.getTableCellRendererComponent(table, value, selected, focused, row, column);
      if (column == 0) {
        boolean buy = "BUY".equals(value);
        showAsWord(String.valueOf(value));
        showBadge(
            buy ? AppStyle.SUCCESS_TEXT : AppStyle.ERROR_TEXT,
            buy ? AppStyle.SUCCESS_BACKGROUND : AppStyle.ERROR_BACKGROUND);
      } else if ("Ticker".equals(table.getColumnName(column))) {
        setFont(AppStyle.BASE_BOLD);
      }
      return this;
    }
  }
}
