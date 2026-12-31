package view.dashboard;

import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.dashboard.AddTransactionController;
import interface_adapter.dashboard.DashboardState;
import interface_adapter.dashboard.DashboardViewModel;
import interface_adapter.dashboard.DeleteTransactionController;
import interface_adapter.dashboard.HoldingTableRow;
import interface_adapter.dashboard.LoadDashboardController;
import interface_adapter.dashboard.TransactionTableRow;
import interface_adapter.dashboard.ValueHistoryController;
import interface_adapter.dashboard.ValueHistoryState;
import interface_adapter.dashboard.ValueHistoryViewModel;
import interface_adapter.trade_import.TradeImportController;
import interface_adapter.trade_import.TradeImportViewModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import view.TickerSuggestions;
import view.common.AppStyle;
import view.common.Backdrop;
import view.common.CardPanel;
import view.common.CurrentCardPanel;
import view.common.EmptyState;
import view.common.InnerScroll;
import view.common.LineIcon;
import view.common.Mood;
import view.common.NavIcon;
import view.common.PageHeader;
import view.common.PagePanel;
import view.common.RoundedLabel;
import view.common.SegmentedBox;
import view.common.SessionTask;
import view.common.StyledButton;
import view.common.SwatchIcon;
import view.common.TableStyle;

/**
 * The Portfolio Dashboard screen (UC2).
 *
 * <p>Layout: the total value and a large chart of it over time go straight on the background. Below
 * them are separate bubbles: the holdings table (which switches to the transaction history, where a
 * mistaken trade can be deleted), the winners and losers, the allocation, the latest trades, and
 * the form for adding a buy or sell. On a narrow window the bubbles take two rows.
 *
 * <p>This screen also decides whether the app is green or red (see {@link Mood}): red while the
 * holdings are worth less than what was paid for them.
 *
 * <p>Like every View, it only reads input, calls a controller, and displays the state in its
 * ViewModel. It loads the dashboard automatically when a user logs in, by listening to the shared
 * {@link LoggedInViewModel}.
 *
 * <p>Accessibility: every field has a label, and allocation is always shown as text, never by
 * colour alone.
 */
public class DashboardView extends JPanel {
  private static final String[] COLUMNS = {
    "Ticker", "Asset class", "Shares", "Avg cost", "Price", "Value", "Gain/Loss"
  };
  private static final String[] HISTORY_COLUMNS = {
    "Date", "Type", "Ticker", "Shares", "Price", "Total"
  };
  private static final int GAP = 12;
  private static final int EDGE = 16;
  private static final int FORM_WIDTH = 262;
  private static final int MIX_WIDTH = 230;
  private static final int WINNERS_WIDTH = 204;
  private static final int BUBBLE_HEIGHT = 416;

  /** The narrowest page on which all the bubbles fit side by side. */
  private static final int WIDE_PAGE = 1240;

  private static final int ASSET_CLASS_COLUMN = 1;
  private static final int PRICE_COLUMN = 4;
  private static final int GAIN_COLUMN = 6;
  private static final String TABLE_CARD = "table";
  private static final String EMPTY_CARD = "empty";
  private static final String HISTORY_CARD = "history";
  private static final String HOLDINGS_HINT = "Double-click a row to trade";
  private static final String HISTORY_HINT = "Select a trade to delete it";
  private static final String NO_HISTORY = "No transactions yet.";

  /** A plain number: digits with optional thousands commas and decimals, e.g. 1,250.5 or .5. */
  private static final Pattern NUMBER = Pattern.compile("-?(\\d{1,3}(,\\d{3})+|\\d+)?(\\.\\d+)?");

  private static final Pattern FIRST_NUMBER = Pattern.compile("-?[0-9][0-9,]*(\\.[0-9]+)?");
  private static final String NO_HOLDINGS =
      "No holdings yet. Add your first trade, or import a file.";
  private static final String LOGGED_OUT = "Log in to see your portfolio.";

  private final AddTransactionController addTransactionController;
  private final LoadDashboardController loadDashboardController;
  private final DeleteTransactionController deleteTransactionController;
  private final DashboardViewModel dashboardViewModel;
  private final LoggedInViewModel loggedInViewModel;
  private final SessionTask marketTask;

  /** Loads the chart separately, so a slow download never blocks the form. */
  private final SessionTask chartTask;

  private final ValueHistoryController valueHistoryController;

  private final JLabel userLabel = new JLabel(" ");
  private final JButton refreshButton = new StyledButton("Refresh prices", false);
  private final JButton importButton = new StyledButton("Import trades", false);
  private final TradeImportPanel importPanel;

  private final JLabel totalLabel =
      new JLabel("-") {
        /** Leaves out the empty space above and below the digits. */
        @Override
        public Dimension getPreferredSize() {
          Dimension size = super.getPreferredSize();
          return new Dimension(size.width + 12, Math.round(size.height * 0.84f));
        }
      };
  private final JLabel holdingsCountLabel = new JLabel(" ");
  private final JLabel totalGainLabel = new JLabel();
  private final Component gainGap = Box.createHorizontalStrut(12);
  private final GainBars winners = new GainBars();
  private final TradeLog tradeLog = new TradeLog();
  private final AllocationBar allocationBar = new AllocationBar();
  private final JPanel allocationLegend = new JPanel(new GridLayout(0, 1));

  private static final String[] RANGES = {"1M", "3M", "6M", "1Y", "All"};

  /** Three months reuses the closes already saved for today's prices, so it costs no requests. */
  private static final String DEFAULT_RANGE = "3M";

  private final JComboBox<String> rangeBox = new SegmentedBox(RANGES);
  private final ValueChart valueChart = new ValueChart();
  private final JLabel chartNote = new JLabel(" ");

  /** Asset types the user can pick: what is shown, and the name sent to the use case. */
  private static final String[] ASSET_TYPE_LABELS = {
    "Auto-detect", "Stock", "Bond", "Commodity", "Cash"
  };

  private static final String[] ASSET_TYPE_NAMES = {"", "STOCK", "BOND", "COMMODITY", "CASH"};
  private static final int CASH_INDEX = 4;
  private static final String[] TRADE_SIDES = {"BUY", "SELL"};
  private static final String[] CASH_SIDES = {"DEPOSIT", "WITHDRAW"};

  private final JComboBox<String> assetTypeBox = new JComboBox<>(ASSET_TYPE_LABELS);
  private final JTextField tickerField = new JTextField(7);
  private final JComboBox<String> typeBox = new SegmentedBox(TRADE_SIDES);
  private final JLabel quantityCaption = AppStyle.caption("Quantity");
  private final JLabel priceCaption = AppStyle.caption("Price per share");
  private final JTextField quantityField = new JTextField(6);
  private final TickerSuggestions tickerSuggestions =
      new TickerSuggestions(tickerField, () -> quantityField.requestFocusInWindow());
  private final JTextField priceField = new JTextField(7);
  private final JTextField dateField = new JTextField(9);
  private final JLabel estimateLabel = new JLabel("-");
  private final JButton addButton = new StyledButton("Add trade", true);
  private final JLabel messageLabel = RoundedLabel.banner();

  private final DefaultTableModel holdingsModel =
      new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable holdingsTable = new JTable(holdingsModel);
  private final JLabel emptyHoldingsLabel = new JLabel(NO_HOLDINGS);
  private final CardLayout holdingsCards = new CardLayout();
  private final JPanel holdingsArea = new CurrentCardPanel(holdingsCards);

  private final DefaultTableModel historyModel =
      new DefaultTableModel(HISTORY_COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable historyTable = new JTable(historyModel);
  private final JLabel emptyHistoryLabel = new JLabel(NO_HISTORY);
  private final CardLayout historyCards = new CardLayout();
  private final JPanel historyArea = new CurrentCardPanel(historyCards);
  private final JButton deleteButton = new StyledButton("Delete selected", false);

  /** Transaction ids in the same order as the history table's rows. */
  private final List<String> historyIds = new ArrayList<>();

  private final CardLayout viewCards = new CardLayout();
  private final JPanel viewArea = new CurrentCardPanel(viewCards);
  private final JButton holdingsTab = AppStyle.titleButton("Holdings");
  private final JButton historyTab = AppStyle.titleButton("History");
  private final JLabel tableHint = new JLabel(HOLDINGS_HINT);
  private final JPanel holdingsHeaderRow = new JPanel(new BorderLayout());

  /** True between clicking "Add transaction" and the result arriving. */
  private boolean waitingForAdd;

  /** True between confirming a delete and the result arriving. */
  private boolean waitingForDelete;

  /** What was added or deleted, shown as a confirmation once the result arrives. */
  private String pendingSuccess = "";

  /** Says what was imported, until the user does something else. */
  private String importNotice = "";

  private boolean refreshQueued;
  private boolean chartQueued;

  /**
   * Creates the dashboard screen.
   *
   * @param addTransactionController starts the "add a transaction" use case
   * @param loadDashboardController starts the "load dashboard" use case
   * @param deleteTransactionController starts the "delete a transaction" use case
   * @param valueHistoryController starts the "portfolio value over time" use case
   * @param tradeImportController starts the "import trades from a file" use case
   * @param dashboardViewModel holds what this screen displays
   * @param valueHistoryViewModel holds what the value chart displays
   * @param tradeImportViewModel holds what the import window displays
   * @param loggedInViewModel says who is logged in
   */
  public DashboardView(
      AddTransactionController addTransactionController,
      LoadDashboardController loadDashboardController,
      DeleteTransactionController deleteTransactionController,
      ValueHistoryController valueHistoryController,
      TradeImportController tradeImportController,
      DashboardViewModel dashboardViewModel,
      ValueHistoryViewModel valueHistoryViewModel,
      TradeImportViewModel tradeImportViewModel,
      LoggedInViewModel loggedInViewModel) {
    super(new BorderLayout());
    this.addTransactionController = addTransactionController;
    this.loadDashboardController = loadDashboardController;
    this.deleteTransactionController = deleteTransactionController;
    this.valueHistoryController = valueHistoryController;
    this.dashboardViewModel = dashboardViewModel;
    this.loggedInViewModel = loggedInViewModel;
    marketTask = new SessionTask(loggedInViewModel);
    chartTask = new SessionTask(loggedInViewModel);
    importPanel =
        new TradeImportPanel(
            tradeImportController, tradeImportViewModel, loggedInViewModel, this::tradesImported);

    setOpaque(false);
    Backdrop.placeGlow(this, Backdrop.MIDDLE);
    nameComponents();

    // A message stays put while the rest of the page scrolls.
    JPanel top = new JPanel(new GridBagLayout());
    top.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.insets = new Insets(4, EDGE, 6, EDGE);
    messageLabel.setVisible(false);
    top.add(messageLabel, c);
    add(top, BorderLayout.NORTH);
    add(buildPage().inScrollPane(), BorderLayout.CENTER);

    addButton.addActionListener(e -> submitTransaction());
    refreshButton.addActionListener(
        e -> {
          importNotice = "";
          loadDashboard();
        });
    importButton.addActionListener(e -> importPanel.open(this));
    deleteButton.addActionListener(e -> deleteSelectedTransaction());
    holdingsTab.addActionListener(e -> showTable(false));
    historyTab.addActionListener(e -> showTable(true));
    historyTable
        .getSelectionModel()
        .addListSelectionListener(e -> deleteButton.setEnabled(canDelete()));
    tickerField.addActionListener(
        e -> {
          if (!tickerSuggestions.acceptSelection()) {
            quantityField.requestFocusInWindow();
          }
        });
    quantityField.addActionListener(e -> priceField.requestFocusInWindow());
    priceField.addActionListener(e -> submitTransaction());
    dateField.addActionListener(e -> submitTransaction());
    rangeBox.addActionListener(e -> loadChart());
    DocumentListener estimate =
        new DocumentListener() {
          @Override
          public void insertUpdate(DocumentEvent e) {
            showEstimate();
          }

          @Override
          public void removeUpdate(DocumentEvent e) {
            showEstimate();
          }

          @Override
          public void changedUpdate(DocumentEvent e) {
            showEstimate();
          }
        };
    quantityField.getDocument().addDocumentListener(estimate);
    priceField.getDocument().addDocumentListener(estimate);

    dashboardViewModel.addPropertyChangeListener(
        e -> marketTask.publishForOwner(() -> show((DashboardState) e.getNewValue())));
    valueHistoryViewModel.addPropertyChangeListener(
        e -> chartTask.publishForOwner(() -> showChart((ValueHistoryState) e.getNewValue())));
    loggedInViewModel.addPropertyChangeListener(
        e -> onEdt(() -> sessionChanged((LoggedInState) e.getNewValue())));

    resetForm();
    if (loggedInViewModel.getState().isLoggedIn()) {
      userLabel.setText("Signed in as " + loggedInViewModel.getState().getUsername());
      loadDashboard();
    } else {
      showLoggedOut();
    }
  }

  /** Hides the user's name when the window around this screen already shows it. */
  @Override
  public void addNotify() {
    super.addNotify();
    userLabel.setVisible(SwingUtilities.getAncestorNamed(PageHeader.SHOWS_USER, this) == null);
  }

  /** Keeps provider and repository requests off Swing's event thread in the integrated app. */
  public void enableBackgroundMarketData() {
    marketTask.enableBackground();
    chartTask.enableBackground();
    importPanel.enableBackground();
  }

  /** Reloads the signed-in user's portfolio dashboard from the shared repository. */
  public void refresh() {
    onEdt(
        () -> {
          if (loggedInViewModel.getState().isLoggedIn()) {
            importNotice = "";
            loadDashboard();
          }
        });
  }

  // ---- actions ----

  /** Reads the form and asks the controller to add the transaction. */
  private void submitTransaction() {
    if (marketTask.isRunning()) {
      return;
    }
    String username = loggedInViewModel.getState().getUsername();
    if (username.isEmpty()) {
      showError("Please log in to add transactions.");
      return;
    }
    boolean cash = cashSelected();
    if (!cash && tickerField.getText().isBlank()) {
      showFieldError(tickerField, "Please enter a ticker, like AAPL.");
      return;
    }
    Double quantity = parseNumber(quantityField.getText(), false);
    if (quantity == null) {
      showFieldError(
          quantityField,
          cash
              ? "Amount must be a number, like 500 or 1250.50."
              : "Quantity must be a number, like 10 or 2.5.");
      return;
    }
    // Cash is always worth $1, so its (disabled) price box is never read.
    Double price = cash ? Double.valueOf(1.0) : parseNumber(priceField.getText(), true);
    if (price == null) {
      showFieldError(priceField, "Price must be a number, like 150 or 99.95.");
      return;
    }
    LocalDate date;
    try {
      date = LocalDate.parse(dateField.getText().trim());
    } catch (DateTimeParseException e) {
      showFieldError(dateField, "Date must look like 2026-11-29 (year-month-day).");
      return;
    }
    final String ticker = tickerField.getText();
    int sideIndex = typeBox.getSelectedIndex();
    if (sideIndex < 0) {
      showError("Select a transaction type.");
      return;
    }
    // A deposit is recorded as buying cash and a withdrawal as selling it.
    String type = TRADE_SIDES[sideIndex];
    final String assetType = ASSET_TYPE_NAMES[Math.max(assetTypeBox.getSelectedIndex(), 0)];
    waitingForAdd = true;
    importNotice = "";
    pendingSuccess =
        cash
            ? String.format(
                java.util.Locale.CANADA,
                "%s $%,.2f.",
                type.equals("BUY") ? "Deposited" : "Withdrew",
                quantity)
            : (type.equals("BUY") ? "Bought " : "Sold ")
                + quantityField.getText().trim()
                + " "
                + ticker.trim().toUpperCase(java.util.Locale.ROOT)
                + ".";
    final double shares = quantity;
    final double perShare = price;
    runMarketTask(
        () ->
            addTransactionController.execute(
                username, ticker, type, shares, perShare, date, assetType));
  }

  /** Asks for confirmation, then deletes the selected trade from the history. */
  private void deleteSelectedTransaction() {
    if (marketTask.isRunning() || !canDelete()) {
      return;
    }
    final String username = loggedInViewModel.getState().getUsername();
    int row = historyTable.getSelectedRow();
    final String id = historyIds.get(row);
    String description =
        historyModel.getValueAt(row, 1)
            + " "
            + historyModel.getValueAt(row, 3)
            + " "
            + historyModel.getValueAt(row, 2)
            + " on "
            + historyModel.getValueAt(row, 0);
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            "Delete " + description + "?\nYour holdings will be recalculated without it.",
            "Delete transaction",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
    if (choice != JOptionPane.YES_OPTION) {
      return;
    }
    waitingForDelete = true;
    importNotice = "";
    pendingSuccess = "Deleted " + description + ".";
    runMarketTask(() -> deleteTransactionController.execute(username, id));
  }

  private boolean canDelete() {
    int row = historyTable.getSelectedRow();
    return row >= 0 && row < historyIds.size() && deleteTransactionController != null;
  }

  /**
   * Reads a number typed by the user. Accepts plain numbers with optional thousands commas (and a
   * leading "$" for prices), but not forms like "1e9", "NaN" or "Infinity" that people never mean
   * to type.
   *
   * @return the number, or null if the text is not a plain number
   */
  static Double parseNumber(String text, boolean allowDollar) {
    String cleaned = text == null ? "" : text.trim();
    if (allowDollar && cleaned.startsWith("$")) {
      cleaned = cleaned.substring(1).trim();
    }
    if (cleaned.isEmpty() || cleaned.equals("-") || !NUMBER.matcher(cleaned).matches()) {
      return null;
    }
    try {
      return Double.parseDouble(cleaned.replace(",", ""));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /** Shows the portfolio again once the import window has added trades to it. */
  private void tradesImported(String notice) {
    importNotice = notice;
    loadDashboard();
  }

  /** Asks the controller to show the logged-in user's current dashboard. */
  private void loadDashboard() {
    String username = loggedInViewModel.getState().getUsername();
    if (username.isEmpty()) {
      showLoggedOut();
      return;
    }
    if (marketTask.isRunning()) {
      refreshQueued = true;
      return;
    }
    runMarketTask(() -> loadDashboardController.execute(username));
  }

  /**
   * Serializes dashboard refreshes and writes, including refreshes requested on account switches.
   */
  private void runMarketTask(Runnable task) {
    marketTask.run(
        task,
        busy -> {
          addButton.setEnabled(!busy);
          refreshButton.setEnabled(!busy);
          refreshButton.setText(busy ? "Updating..." : "Refresh prices");
          if (!busy && refreshQueued) {
            refreshQueued = false;
            loadDashboard();
          }
        },
        () -> {
          waitingForAdd = false;
          waitingForDelete = false;
          showError("Unable to complete the portfolio operation.");
        });
  }

  /** Asks the controller for the chart over the selected range. */
  private void loadChart() {
    String username = loggedInViewModel.getState().getUsername();
    if (username.isEmpty()) {
      return;
    }
    if (chartTask.isRunning()) {
      chartQueued = true;
      return;
    }
    LocalDate today = LocalDate.now();
    LocalDate start = rangeStart(String.valueOf(rangeBox.getSelectedItem()), today);
    chartTask.run(
        () -> valueHistoryController.execute(username, start, today),
        busy -> {
          if (!busy && chartQueued) {
            chartQueued = false;
            loadChart();
          }
        },
        () -> {
          ValueHistoryState failed = new ValueHistoryState();
          failed.setMessage("Could not load your portfolio's value over time.");
          showChart(failed);
        });
  }

  /** Returns the first date of a chart range, or null for everything since the first trade. */
  static LocalDate rangeStart(String range, LocalDate today) {
    switch (range) {
      case "1M":
        return today.minusMonths(1);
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

  private void showChart(ValueHistoryState state) {
    valueChart.setState(state);
    chartNote.setText(state.getNote().isEmpty() ? " " : state.getNote());
    chartNote.setToolTipText(state.getNote().isEmpty() ? null : state.getNote());
  }

  /** Shows what the trade being typed adds up to, before it is recorded. */
  private void showEstimate() {
    Double quantity = parseNumber(quantityField.getText(), false);
    Double price = cashSelected() ? Double.valueOf(1.0) : parseNumber(priceField.getText(), true);
    boolean known = quantity != null && price != null && quantity > 0 && price > 0;
    estimateLabel.setText(
        known ? String.format(java.util.Locale.CANADA, "$%,.2f", quantity * price) : "-");
  }

  /** Loads the new user's dashboard on log in; clears the screen on log out. */
  private void sessionChanged(LoggedInState session) {
    waitingForAdd = false;
    waitingForDelete = false;
    importNotice = "";
    showTable(false);
    refreshQueued = false;
    chartQueued = false;
    showChart(new ValueHistoryState());
    rangeBox.setSelectedItem(DEFAULT_RANGE);
    dashboardViewModel.setState(new DashboardState());
    Mood.setLosing(false);
    if (session.isLoggedIn()) {
      userLabel.setText("Signed in as " + session.getUsername());
      importButton.setEnabled(true);
      resetForm();
      loadDashboard();
    } else {
      showLoggedOut();
    }
  }

  // ---- displaying the state ----

  /** Displays the state the presenter put in the ViewModel. */
  private void show(DashboardState state) {
    boolean actionSucceeded = (waitingForAdd || waitingForDelete) && state.getError().isEmpty();
    if (!state.getError().isEmpty()) {
      showError(state.getError());
    } else if (!state.getWarning().isEmpty()) {
      showBanner(
          (importNotice + " " + state.getWarning()).trim(),
          AppStyle.WARNING_TEXT,
          AppStyle.WARNING_BACKGROUND);
    } else if (actionSucceeded) {
      showBanner(pendingSuccess, AppStyle.SUCCESS_TEXT, AppStyle.SUCCESS_BACKGROUND);
    } else if (!importNotice.isEmpty()) {
      showBanner(importNotice, AppStyle.SUCCESS_TEXT, AppStyle.SUCCESS_BACKGROUND);
    } else {
      hideBanner();
    }

    showTotal(state.getTotalValue());
    int count = state.getHoldingTable().size();
    holdingsCountLabel.setText(count == 1 ? "1 holding" : count + " holdings");
    showTotalGain(state.getTotalGain());
    showAllocation(state.getAllocation(), state.getAllocationPercentages());
    showHoldings(state);
    showHistory(state);
    winners.setGains(state.getGainPercentages());
    showMood(state);
    showHint();

    // A successful add clears the form so the next trade starts fresh.
    if (waitingForAdd && state.getError().isEmpty()) {
      resetForm();
    }
    waitingForAdd = false;
    waitingForDelete = false;
    if (state.getError().isEmpty()) {
      loadChart();
    }
  }

  /** Shows the total as large as its length allows. */
  private void showTotal(String total) {
    float size = AppStyle.HERO_NUMBER.getSize2D();
    if (total.length() > 14) {
      size = 56f;
    } else if (total.length() > 11) {
      size = 72f;
    }
    totalLabel.setFont(AppStyle.HERO_NUMBER.deriveFont(size));
    totalLabel.setText(total);
  }

  /** Turns the app red while the holdings are worth less than what was paid for them. */
  private static void showMood(DashboardState state) {
    String gain = state.getTotalGain();
    // Without current prices there is no gain to go by, so the colour stays as it was.
    if (!gain.isEmpty() || state.getHoldingTable().isEmpty()) {
      Mood.setLosing(gain.startsWith("-"));
    }
  }

  private void showTotalGain(String gain) {
    totalGainLabel.setVisible(!gain.isEmpty());
    gainGap.setVisible(!gain.isEmpty());
    totalGainLabel.setText(gain + " since you bought");
    // A lighter red than in the tables, because this one is on the red background.
    totalGainLabel.setForeground(gain.startsWith("-") ? new Color(0xFFB3BC) : gainColour(gain));
  }

  private static Color gainColour(String gain) {
    if (gain.startsWith("-")) {
      return AppStyle.ERROR_TEXT;
    }
    return gain.startsWith("+$0.00") ? AppStyle.TEXT : AppStyle.SUCCESS_TEXT;
  }

  private void showAllocation(Map<String, String> text, Map<String, Double> percentages) {
    allocationBar.setPercentages(percentages);
    allocationLegend.removeAll();
    if (text.isEmpty()) {
      allocationLegend.add(plainLegend("No holdings yet"));
    }
    for (Map.Entry<String, String> entry : text.entrySet()) {
      allocationLegend.add(
          new MixLabel(
              AppStyle.assetClassName(entry.getKey()),
              entry.getValue(),
              AppStyle.colourFor(entry.getKey())));
    }
    allocationLegend.revalidate();
    allocationLegend.repaint();
  }

  private void showHoldings(DashboardState state) {
    holdingsModel.setRowCount(0);
    for (HoldingTableRow row : state.getHoldingTable()) {
      holdingsModel.addRow(
          new Object[] {
            row.getTicker(),
            row.getAssetClass(),
            row.getShares(),
            row.getAverageCost(),
            row.getPrice(),
            row.getMarketValue(),
            row.getGainLoss()
          });
    }
    TableStyle.fitColumns(holdingsTable);
    if (state.getHoldingTable().isEmpty()) {
      emptyHoldingsLabel.setText(NO_HOLDINGS);
      holdingsCards.show(holdingsArea, EMPTY_CARD);
    } else {
      holdingsCards.show(holdingsArea, TABLE_CARD);
    }
  }

  private void showHistory(DashboardState state) {
    historyModel.setRowCount(0);
    historyIds.clear();
    for (TransactionTableRow row : state.getTransactionTable()) {
      historyIds.add(row.getId());
      historyModel.addRow(
          new Object[] {
            row.getDate(),
            row.getType(),
            row.getTicker(),
            row.getShares(),
            row.getPrice(),
            row.getTotal()
          });
    }
    TableStyle.fitColumns(historyTable);
    tradeLog.setTrades(state.getTransactionTable());
    int count = state.getTransactionTable().size();
    historyTab.setText(count == 0 ? "History" : "History " + count);
    historyCards.show(historyArea, count == 0 ? EMPTY_CARD : TABLE_CARD);
    deleteButton.setEnabled(false);
  }

  /** Switches the bottom card between the holdings table and the transaction history. */
  private void showTable(boolean history) {
    viewCards.show(viewArea, history ? HISTORY_CARD : TABLE_CARD);
    holdingsTab.setSelected(!history);
    historyTab.setSelected(history);
    showHint();
    deleteButton.setVisible(history);
    deleteButton.setEnabled(canDelete());
    holdingsHeaderRow.revalidate();
    holdingsHeaderRow.repaint();
  }

  /** Explains what clicking a row does, once there are rows. */
  private void showHint() {
    boolean history = historyTab.isSelected();
    boolean empty = (history ? historyModel : holdingsModel).getRowCount() == 0;
    String hint = history ? HISTORY_HINT : HOLDINGS_HINT;
    tableHint.setText(empty ? " " : hint);
  }

  private void showLoggedOut() {
    dashboardViewModel.setState(new DashboardState());
    userLabel.setText("Not signed in");
    showTotal("-");
    holdingsCountLabel.setText(" ");
    showTotalGain("");
    importButton.setEnabled(false);
    historyModel.setRowCount(0);
    historyIds.clear();
    historyTab.setText("History");
    historyCards.show(historyArea, EMPTY_CARD);
    allocationBar.setPercentages(new LinkedHashMap<>());
    allocationLegend.removeAll();
    allocationLegend.add(plainLegend("-"));
    winners.setGains(Map.of());
    tradeLog.setTrades(List.of());
    allocationLegend.revalidate();
    allocationLegend.repaint();
    holdingsModel.setRowCount(0);
    emptyHoldingsLabel.setText(LOGGED_OUT);
    showHint();
    holdingsCards.show(holdingsArea, EMPTY_CARD);
    hideBanner();
    resetForm();
  }

  /** Explains a mistake, outlines its field in red and puts the cursor there. */
  private void showFieldError(JTextField field, String message) {
    AppStyle.setInvalid(field, true);
    field.requestFocusInWindow();
    showError(message);
  }

  private void showError(String message) {
    showBanner(message, AppStyle.ERROR_TEXT, AppStyle.ERROR_BACKGROUND);
  }

  private void showBanner(String message, Color text, Color background) {
    messageLabel.setText(message);
    messageLabel.setForeground(text);
    messageLabel.setBackground(background);
    messageLabel.setVisible(true);
  }

  private void hideBanner() {
    messageLabel.setText(" ");
    messageLabel.setVisible(false);
  }

  private void resetForm() {
    tickerSuggestions.hide();
    assetTypeBox.setSelectedIndex(0);
    applyAssetType();
    tickerField.setText("");
    typeBox.setSelectedIndex(0);
    quantityField.setText("");
    priceField.setText("");
    dateField.setText(LocalDate.now().toString());
    for (JTextField field : List.of(tickerField, quantityField, priceField, dateField)) {
      AppStyle.setInvalid(field, false);
    }
  }

  /** Pre-fills the transaction form from the double-clicked holding row. */
  private void prefillFromSelectedHolding() {
    int viewRow = holdingsTable.getSelectedRow();
    if (viewRow < 0) {
      return;
    }
    int modelRow = holdingsTable.convertRowIndexToModel(viewRow);
    Object ticker = holdingsModel.getValueAt(modelRow, 0);
    Object price = holdingsModel.getValueAt(modelRow, PRICE_COLUMN);
    if (ticker != null) {
      tickerSuggestions.hide();
      tickerField.setText(String.valueOf(ticker));
    }
    if (price != null) {
      String cleanedPrice = String.valueOf(price).replaceAll("[^0-9.\\-]", "");
      if (!cleanedPrice.isEmpty()) {
        priceField.setText(cleanedPrice);
      }
    }
    quantityField.requestFocusInWindow();
  }

  /**
   * Reads the first number in a formatted cell so columns sort by value, e.g. "+$440.00 (+26.7%)"
   * sorts as 440 and "-$12.00 (-1.0%)" as -12.
   */
  private static double parseNumeric(Object value) {
    if (value == null) {
      return Double.NEGATIVE_INFINITY;
    }
    String text = String.valueOf(value);
    Matcher number = FIRST_NUMBER.matcher(text.replace("$", ""));
    if (!number.find()) {
      return Double.NEGATIVE_INFINITY;
    }
    double parsed = Double.parseDouble(number.group().replace(",", ""));
    return text.startsWith("-") ? -Math.abs(parsed) : parsed;
  }

  private boolean cashSelected() {
    return assetTypeBox.getSelectedIndex() == CASH_INDEX;
  }

  /**
   * Switches the form between trading a security and moving cash. Cash has no ticker and is always
   * worth $1, so the user only enters an amount to deposit or withdraw.
   */
  private void applyAssetType() {
    boolean cash = cashSelected();
    boolean wasCash = CASH_SIDES[0].equals(typeBox.getItemAt(0));
    if (cash == wasCash) {
      return;
    }
    int side = Math.max(typeBox.getSelectedIndex(), 0);
    typeBox.removeAllItems();
    for (String item : cash ? CASH_SIDES : TRADE_SIDES) {
      typeBox.addItem(item);
    }
    typeBox.setSelectedIndex(side);
    typeBox.getAccessibleContext().setAccessibleName(cash ? "Deposit or withdraw" : "Buy or sell");
    quantityCaption.setText(cash ? "Amount ($)" : "Quantity");
    priceCaption.setText(cash ? "Price" : "Price per share");
    tickerField.setText(cash ? "CASH" : "");
    priceField.setText(cash ? "1.00" : "");
    tickerField.setEnabled(!cash);
    priceField.setEnabled(!cash);
  }

  // ---- building the layout ----

  private PagePanel buildPage() {
    JPanel hero = buildHero();
    JPanel tables = sized(buildTables(), 586);
    JPanel gains = sized(bubble("Winners and losers", new InnerScroll(winners)), WINNERS_WIDTH);
    JPanel mix = buildMix();
    JPanel log = bubble("Trade log", tradeLog);
    JPanel form = sized(buildForm(), FORM_WIDTH);

    PagePanel page = new PagePanel(new GridBagLayout());
    page.setBorder(BorderFactory.createEmptyBorder(0, 0, EDGE, 0));
    arrange(page, true, hero, tables, gains, mix, log, form);
    page.addComponentListener(
        new ComponentAdapter() {
          private boolean wide = true;

          @Override
          public void componentResized(ComponentEvent e) {
            boolean nowWide = page.getWidth() >= WIDE_PAGE;
            if (nowWide != wide) {
              wide = nowWide;
              arrange(page, wide, hero, tables, gains, mix, log, form);
            }
          }
        });
    return page;
  }

  /** Puts all the bubbles in one row on a wide page, and in two rows on a narrow one. */
  private static void arrange(
      JPanel page,
      boolean wide,
      JPanel hero,
      JPanel tables,
      JPanel gains,
      JPanel mix,
      JPanel log,
      JPanel form) {
    final JPanel first = seeThrough(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.fill = GridBagConstraints.BOTH;
    c.weighty = 1;
    c.weightx = 0.7;
    first.add(tables, c);
    c.insets = new Insets(0, GAP, 0, 0);
    if (wide) {
      c.weightx = 0.3;
      first.add(gains, c);
      JPanel stack = seeThrough(new BorderLayout(0, GAP));
      stack.add(mix, BorderLayout.NORTH);
      stack.add(log, BorderLayout.CENTER);
      c.weightx = 0;
      first.add(sized(stack, MIX_WIDTH), c);
    }
    c.weightx = 0;
    first.add(form, c);

    page.removeAll();
    GridBagConstraints p = new GridBagConstraints();
    p.gridx = 0;
    p.weightx = 1;
    p.weighty = 1;
    p.fill = GridBagConstraints.BOTH;
    page.add(hero, p);
    p.weighty = 0.25;
    // The page keeps room for its scroll bar on the right, which counts as part of the edge.
    p.insets = new Insets(0, EDGE, 0, EDGE - PagePanel.GUTTER);
    page.add(first, p);
    if (!wide) {
      JPanel second = seeThrough(new GridLayout(1, 3, GAP, 0));
      second.add(gains);
      second.add(mix);
      second.add(log);
      p.weighty = 0;
      p.insets = new Insets(GAP, EDGE, 0, EDGE - PagePanel.GUTTER);
      page.add(second, p);
    }
    page.revalidate();
    page.repaint();
  }

  /** The total value and the gain or loss, above one large chart of the value over time. */
  private JPanel buildHero() {
    JLabel caption = new JLabel("Your portfolio is worth");
    caption.setFont(AppStyle.CARD_TITLE);
    caption.setForeground(AppStyle.SOFT);
    totalLabel.setFont(AppStyle.HERO_NUMBER);
    totalLabel.setForeground(AppStyle.TEXT);
    totalGainLabel.setFont(AppStyle.LEAD);
    totalGainLabel.setToolTipText("Market value minus what you paid for the shares you still hold");
    holdingsCountLabel.setFont(AppStyle.BASE);
    holdingsCountLabel.setForeground(AppStyle.SOFT);
    holdingsCountLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
    JPanel total = seeThrough(new BorderLayout());
    total.add(caption, BorderLayout.NORTH);
    total.add(totalLabel, BorderLayout.CENTER);
    JPanel detail = seeThrough(new FlowLayout(FlowLayout.LEADING, 0, 0));
    detail.add(totalGainLabel);
    detail.add(gainGap);
    detail.add(holdingsCountLabel);
    total.add(detail, BorderLayout.SOUTH);

    userLabel.setFont(AppStyle.SMALL);
    userLabel.setForeground(AppStyle.SOFT);
    importButton.setToolTipText("Add many trades at once from a CSV file");
    refreshButton.setToolTipText("Fetch the latest market prices for your holdings");
    rangeBox.setSelectedItem(DEFAULT_RANGE);
    rangeBox.getAccessibleContext().setAccessibleName("Chart range");
    rangeBox.setToolTipText("How far back the chart goes");
    chartNote.setFont(AppStyle.SMALL);
    chartNote.setForeground(AppStyle.WARNING_TEXT);
    final JPanel controls = seeThrough(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.anchor = GridBagConstraints.LINE_END;
    c.insets = new Insets(0, 0, 10, 0);
    controls.add(AppStyle.row(8, List.of(userLabel, importButton, refreshButton)), c);
    controls.add(rangeBox, c);
    controls.add(
        AppStyle.row(
            16,
            List.of(chartLegend("What it was worth", false), chartLegend("What you paid", true))),
        c);
    c.insets = new Insets(0, 0, 0, 0);
    controls.add(chartNote, c);

    JPanel head = seeThrough(new BorderLayout(20, 0));
    head.setBorder(BorderFactory.createEmptyBorder(2, 28, 0, 14));
    head.add(total, BorderLayout.WEST);
    JPanel right = seeThrough(new BorderLayout());
    right.add(controls, BorderLayout.NORTH);
    head.add(right, BorderLayout.EAST);
    JPanel hero = seeThrough(new BorderLayout());
    hero.add(head, BorderLayout.NORTH);
    hero.add(valueChart, BorderLayout.CENTER);
    return hero;
  }

  private static JLabel chartLegend(String text, boolean dashed) {
    LineIcon icon = new LineIcon(AppStyle.SERIES_MAIN, dashed);
    JLabel label = new JLabel(text, icon, SwingConstants.LEADING);
    label.setFont(AppStyle.SMALL);
    label.setForeground(AppStyle.SOFT);
    label.setIconTextGap(8);
    label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
    return label;
  }

  private JPanel buildMix() {
    allocationLegend.setOpaque(false);
    JPanel content = seeThrough(new BorderLayout(0, 9));
    content.add(allocationBar, BorderLayout.NORTH);
    JPanel legend = seeThrough(new BorderLayout());
    legend.add(allocationLegend, BorderLayout.NORTH);
    // Room for four rows, so the bubble keeps its height as asset classes come and go.
    legend.setPreferredSize(new Dimension(1, 4 * 23));
    content.add(legend, BorderLayout.CENTER);
    return bubble("Your mix", content);
  }

  /** A bubble with a heading. */
  private static JPanel bubble(String title, JComponent content) {
    CardPanel card = new CardPanel(new BorderLayout(0, 9));
    card.add(AppStyle.cardTitle(title), BorderLayout.NORTH);
    card.add(content, BorderLayout.CENTER);
    return card;
  }

  private static JPanel seeThrough(LayoutManager layout) {
    JPanel panel = new JPanel(layout);
    panel.setOpaque(false);
    return panel;
  }

  /** Gives a bubble in the first row its width, and the height all of them share. */
  private static JPanel sized(JComponent content, int width) {
    JPanel sized = seeThrough(new BorderLayout());
    sized.add(content, BorderLayout.CENTER);
    sized.setPreferredSize(new Dimension(width, BUBBLE_HEIGHT));
    sized.setMinimumSize(new Dimension(Math.min(width, 520), BUBBLE_HEIGHT));
    return sized;
  }

  private JPanel buildForm() {
    CardPanel card = new CardPanel(new BorderLayout(0, 12));
    card.add(AppStyle.cardTitle("Add a trade"), BorderLayout.NORTH);

    AppStyle.styleField(typeBox);
    typeBox.getAccessibleContext().setAccessibleName("Buy or sell");
    estimateLabel.setPreferredSize(new Dimension(130, 20));
    assetTypeBox.addActionListener(e -> applyAssetType());
    assetTypeBox.setToolTipText(
        "Leave on Auto-detect, or choose Cash to deposit or withdraw money");
    tickerField.setToolTipText("Security ticker symbol, e.g. AAPL, MSFT, BND, RY.TRT");
    quantityField.setToolTipText("Number of shares, e.g. 10 or 2.5");
    priceField.setToolTipText("Execution price per share, e.g. 150.00");
    dateField.setToolTipText("Trade date as year-month-day, e.g. 2026-11-29");

    JPanel fields = new JPanel(new GridBagLayout());
    fields.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.weighty = 1;
    c.insets = new Insets(0, 0, 8, 0);
    fields.add(typeBox, c);
    fields.add(
        pair(
            labelled(AppStyle.caption("Ticker"), tickerField),
            labelled(quantityCaption, quantityField)),
        c);
    fields.add(
        pair(labelled(priceCaption, priceField), labelled(AppStyle.caption("Date"), dateField)), c);
    fields.add(beside("Asset type", assetTypeBox), c);
    estimateLabel.setFont(AppStyle.NUMBER_BOLD);
    estimateLabel.setForeground(AppStyle.TEXT);
    estimateLabel.setHorizontalAlignment(SwingConstants.TRAILING);
    fields.add(beside("Estimated total", estimateLabel), c);
    c.insets = new Insets(0, 0, 0, 0);
    c.ipady = 6;
    fields.add(addButton, c);
    card.add(fields, BorderLayout.CENTER);
    return card;
  }

  /** A field with its name on the same line. */
  private static JPanel beside(String text, JComponent field) {
    JLabel label = AppStyle.caption(text);
    label.setLabelFor(field);
    JPanel row = seeThrough(new BorderLayout(10, 0));
    row.add(label, BorderLayout.WEST);
    if (field instanceof JComboBox) {
      AppStyle.styleField(field);
      field.setPreferredSize(new Dimension(130, AppStyle.FIELD_HEIGHT));
      row.add(field, BorderLayout.EAST);
    } else {
      row.add(field, BorderLayout.CENTER);
    }
    return row;
  }

  /** The largest bubble: Holdings and History buttons switch between the two tables. */
  private JPanel buildTables() {
    final CardPanel card = new CardPanel(new BorderLayout(0, 4));
    card.setBorder(BorderFactory.createEmptyBorder(16, 12, 12, 6));
    holdingsHeaderRow.setOpaque(false);
    holdingsHeaderRow.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 14));
    JPanel switcher = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
    switcher.setOpaque(false);
    holdingsTab.getAccessibleContext().setAccessibleDescription("Show your current holdings");
    historyTab.getAccessibleContext().setAccessibleDescription("Show every trade you entered");
    switcher.add(holdingsTab);
    switcher.add(Box.createHorizontalStrut(12));
    switcher.add(historyTab);
    holdingsHeaderRow.add(switcher, BorderLayout.WEST);
    JPanel right = new JPanel(new BorderLayout(14, 0));
    right.setOpaque(false);
    right.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));
    tableHint.setFont(AppStyle.SMALL);
    tableHint.setForeground(AppStyle.MUTED);
    tableHint.setHorizontalAlignment(SwingConstants.TRAILING);
    right.add(tableHint, BorderLayout.CENTER);
    deleteButton.setVisible(false);
    deleteButton.setEnabled(false);
    deleteButton.setToolTipText("Delete the selected trade and recalculate your holdings");
    right.add(deleteButton, BorderLayout.EAST);
    holdingsHeaderRow.add(right, BorderLayout.CENTER);
    card.add(holdingsHeaderRow, BorderLayout.NORTH);

    viewArea.setOpaque(false);
    viewArea.add(buildHoldings(), TABLE_CARD);
    viewArea.add(buildHistory(), HISTORY_CARD);
    card.add(viewArea, BorderLayout.CENTER);
    return card;
  }

  private JPanel buildHistory() {
    TableStyle.apply(historyTable, 3, HISTORY_COLUMNS.length - 1, new HistoryCell());
    return fillTableArea(
        historyArea, historyTable, "Every trade you add is kept here", emptyHistoryLabel);
  }

  private static JPanel fillTableArea(JPanel area, JTable table, String heading, JLabel message) {
    JPanel empty = new JPanel();
    empty.setOpaque(false);
    empty.setBorder(BorderFactory.createEmptyBorder(28, 0, 36, 0));
    EmptyState.fill(empty, NavIcon.DASHBOARD, heading, message);
    area.setOpaque(false);
    InnerScroll scroll = new InnerScroll(table);
    scroll.setColumnHeaderView(table.getTableHeader());
    scroll.getColumnHeader().setOpaque(false);
    area.add(scroll, TABLE_CARD);
    area.add(empty, EMPTY_CARD);
    ((CardLayout) area.getLayout()).show(area, EMPTY_CARD);
    return area;
  }

  private JPanel buildHoldings() {
    TableStyle.apply(holdingsTable, 1, COLUMNS.length - 1, new HoldingCell());

    TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(holdingsModel);
    Comparator<Object> numericComparator = Comparator.comparingDouble(DashboardView::parseNumeric);
    for (int column = 2; column < COLUMNS.length; column++) {
      sorter.setComparator(column, numericComparator);
    }
    holdingsTable.setRowSorter(sorter);
    // A dot beside the ticker shows the asset class, so it needs no column of its own.
    holdingsTable.removeColumn(holdingsTable.getColumnModel().getColumn(ASSET_CLASS_COLUMN));
    holdingsTable.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mouseClicked(MouseEvent e) {
            if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
              prefillFromSelectedHolding();
            }
          }
        });
    return fillTableArea(
        holdingsArea, holdingsTable, "Your holdings will appear here", emptyHoldingsLabel);
  }

  /** Puts a caption above its field. */
  private static JPanel labelled(JLabel caption, JComponent field) {
    caption.setLabelFor(field);
    AppStyle.styleField(field);
    JPanel block = new JPanel(new BorderLayout(0, 6));
    block.setOpaque(false);
    block.add(caption, BorderLayout.NORTH);
    block.add(field, BorderLayout.CENTER);
    return block;
  }

  /** Puts two fields side by side, each taking half the width. */
  private static JPanel pair(JComponent left, JComponent right) {
    JPanel row = new JPanel(new GridLayout(1, 2, 12, 0));
    row.setOpaque(false);
    row.add(left);
    row.add(right);
    return row;
  }

  private static JLabel plainLegend(String text) {
    JLabel label = new JLabel(text);
    label.setFont(AppStyle.BASE);
    label.setForeground(AppStyle.MUTED);
    return label;
  }

  /** Names let tests (and screen readers) find each component. */
  private void nameComponents() {
    userLabel.setName("dashboardUser");
    assetTypeBox.setName("dashboardAssetType");
    tickerField.setName("dashboardTicker");
    typeBox.setName("dashboardType");
    quantityField.setName("dashboardQuantity");
    priceField.setName("dashboardPrice");
    dateField.setName("dashboardDate");
    addButton.setName("dashboardAddButton");
    refreshButton.setName("dashboardRefreshButton");
    importButton.setName("dashboardImportButton");
    messageLabel.setName("dashboardMessage");
    totalLabel.setName("dashboardTotal");
    holdingsCountLabel.setName("dashboardHoldingsCount");
    allocationLegend.setName("dashboardAllocation");
    holdingsTable.setName("dashboardHoldings");
    emptyHoldingsLabel.setName("dashboardHoldingsEmpty");
    totalGainLabel.setName("dashboardTotalGain");
    historyTable.setName("dashboardHistory");
    emptyHistoryLabel.setName("dashboardHistoryEmpty");
    deleteButton.setName("dashboardDeleteButton");
    holdingsTab.setName("dashboardHoldingsTab");
    historyTab.setName("dashboardHistoryTab");
    rangeBox.setName("dashboardRange");
    winners.setName("dashboardWinners");
    tradeLog.setName("dashboardTradeLog");
    valueChart.setName("dashboardValueChart");
    chartNote.setName("dashboardChartNote");
    estimateLabel.setName("dashboardEstimate");
    tableHint.setName("dashboardTableHint");
  }

  private static void onEdt(Runnable update) {
    if (SwingUtilities.isEventDispatchThread()) {
      update.run();
    } else {
      SwingUtilities.invokeLater(update);
    }
  }

  /** A dot beside each ticker in its asset class's colour, and gains in green or red. */
  private static final class HoldingCell extends TableStyle.Cell {
    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int viewColumn) {
      super.getTableCellRendererComponent(table, value, selected, focused, row, viewColumn);
      String text = String.valueOf(value);
      int column = table.convertColumnIndexToModel(viewColumn);
      setToolTipText(null);
      if (column == 0) {
        Object found =
            table.getModel().getValueAt(table.convertRowIndexToModel(row), ASSET_CLASS_COLUMN);
        String assetClass = String.valueOf(found);
        setFont(AppStyle.BASE_BOLD);
        setIcon(new SwatchIcon(AppStyle.colourFor(assetClass)));
        setToolTipText(AppStyle.assetClassName(assetClass));
      } else if (column == GAIN_COLUMN) {
        setForeground(gainColour(text));
        setToolTipText(text);
      }
      return this;
    }
  }

  /** Shows money in as a green badge and money out as a red one. */
  private static final class HistoryCell extends TableStyle.Cell {
    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      super.getTableCellRendererComponent(table, value, selected, focused, row, column);
      if (column == 0) {
        setText(AppStyle.withDateLabels(String.valueOf(value)));
      } else if (column == 1) {
        showAsWord(String.valueOf(value));
        boolean out = "SELL".equals(value) || "WITHDRAW".equals(value);
        showBadge(
            out ? AppStyle.ERROR_TEXT : AppStyle.SUCCESS_TEXT,
            out ? AppStyle.ERROR_BACKGROUND : AppStyle.SUCCESS_BACKGROUND);
      } else if (column == 2) {
        setFont(AppStyle.BASE_BOLD);
      }
      return this;
    }
  }
}
