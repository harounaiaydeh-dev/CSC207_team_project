package view.dashboard;

import interface_adapter.account.LoggedInViewModel;
import interface_adapter.trade_import.TradeImportController;
import interface_adapter.trade_import.TradeImportState;
import interface_adapter.trade_import.TradeImportTableRow;
import interface_adapter.trade_import.TradeImportViewModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.Font;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import view.common.AppStyle;
import view.common.AppTheme;
import view.common.CardPanel;
import view.common.RoundedLabel;
import view.common.SessionTask;
import view.common.StyledButton;
import view.common.TableStyle;

/**
 * The window for importing trades from a CSV file. It explains the file format, then shows every
 * trade in the chosen file and what will happen to it. Nothing is saved until the user presses the
 * import button.
 */
public class TradeImportPanel extends JPanel {
  private static final String[] COLUMNS = {
    "Line", "Date", "Type", "Ticker", "Quantity", "Price", "Status", "Reason"
  };
  private static final int STATUS_COLUMN = 6;
  private static final int REASON_COLUMN = 7;
  private static final String HELP_CARD = "help";
  private static final String TABLE_CARD = "table";
  private static final String NO_FILE = "No file chosen";
  private static final String EXAMPLE =
      "Date,Type,Ticker,Quantity,Price\n"
          + "2026-01-15,DEPOSIT,,5000,\n"
          + "2026-01-20,BUY,AAPL,10,185.50\n"
          + "2026-03-02,SELL,AAPL,4,201.25";
  private static final String HELP =
      "The first row must have these five headings. They can be in any order, and other columns are"
          + " ignored.\n\n"
          + "Type is BUY, SELL, DEPOSIT or WITHDRAW. For a deposit or withdrawal, put the dollar"
          + " amount under Quantity.\n\n"
          + "Dates must be written year-month-day. Excel may change them when it saves a file, so"
          + " check them if a date is refused.";

  private final TradeImportController controller;
  private final TradeImportViewModel viewModel;
  private final LoggedInViewModel session;
  private final SessionTask task;
  private final Consumer<String> onImported;
  private Supplier<Path> fileChooser = this::askForFile;

  private final JLabel fileLabel = new JLabel(NO_FILE);
  private final JButton chooseButton = new StyledButton("Choose file", true);
  private final JLabel messageLabel = RoundedLabel.banner();
  private final DefaultTableModel tableModel =
      new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable table = new JTable(tableModel);
  private final CardLayout cards = new CardLayout();
  private final JPanel body = new JPanel(cards);
  private final JLabel summaryLabel = new JLabel(" ");
  private final JButton cancelButton = new StyledButton("Cancel", false);
  private final JButton importButton = new StyledButton("Import trades", true);

  /** The window this panel is showing in, or null while it is closed. */
  private JDialog dialog;

  /**
   * Creates the import window's contents.
   *
   * @param controller starts the preview and the import
   * @param viewModel holds what this window displays
   * @param session says who is logged in
   * @param onImported told what was imported, e.g. "Imported 8 trades.", once it is saved
   */
  public TradeImportPanel(
      TradeImportController controller,
      TradeImportViewModel viewModel,
      LoggedInViewModel session,
      Consumer<String> onImported) {
    super(new BorderLayout(0, 16));
    this.controller = controller;
    this.viewModel = viewModel;
    this.session = session;
    this.onImported = onImported;
    task = new SessionTask(session);

    setBackground(AppStyle.PAGE);
    setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
    setPreferredSize(new Dimension(1060, 640));
    fileLabel.putClientProperty("html.disable", true);
    nameComponents();
    add(buildTop(), BorderLayout.NORTH);
    body.setOpaque(false);
    body.add(buildHelp(), HELP_CARD);
    body.add(buildTable(), TABLE_CARD);
    add(body, BorderLayout.CENTER);
    add(buildFooter(), BorderLayout.SOUTH);

    chooseButton.addActionListener(e -> chooseFile());
    importButton.addActionListener(e -> importTrades());
    cancelButton.addActionListener(e -> close());
    viewModel.addPropertyChangeListener(
        e -> task.publishForOwner(() -> show((TradeImportState) e.getNewValue())));
    session.addPropertyChangeListener(e -> SwingUtilities.invokeLater(this::sessionChanged));
    show(new TradeImportState());
  }

  /** Looks tickers up off Swing's event thread in the integrated app. */
  void enableBackground() {
    task.enableBackground();
  }

  /** Replaces the computer's own file window, so tests can choose a file. */
  void setFileChooser(Supplier<Path> fileChooser) {
    this.fileChooser = fileChooser;
  }

  /** Opens the import window over the given screen and waits until it is closed. */
  void open(Component screen) {
    if (!task.isRunning()) {
      viewModel.setState(new TradeImportState());
      show(viewModel.getState());
    }
    dialog =
        new JDialog(
            SwingUtilities.getWindowAncestor(screen),
            "Import trades",
            Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dialog.setContentPane(this);
    dialog
        .getRootPane()
        .registerKeyboardAction(
            e -> close(), KeyStroke.getKeyStroke("ESCAPE"), WHEN_IN_FOCUSED_WINDOW);
    dialog.pack();
    dialog.setMinimumSize(new Dimension(960, 480));
    dialog.setLocationRelativeTo(SwingUtilities.getWindowAncestor(screen));
    dialog.setVisible(true);
  }

  private void close() {
    if (dialog != null) {
      dialog.dispose();
      dialog = null;
    }
  }

  // ---- actions ----

  /** The computer's own file window is more familiar than Swing's. */
  private Path askForFile() {
    FileDialog chooser = new FileDialog(dialog, "Choose a CSV file", FileDialog.LOAD);
    chooser.setFilenameFilter((folder, name) -> name.toLowerCase(Locale.ROOT).endsWith(".csv"));
    chooser.setVisible(true);
    return chooser.getFile() == null
        ? null
        : new File(chooser.getDirectory(), chooser.getFile()).toPath();
  }

  private void chooseFile() {
    if (task.isRunning()) {
      return;
    }
    Path file = fileChooser.get();
    if (file == null) {
      return;
    }
    String username = session.getState().getUsername();
    fileLabel.setText(String.valueOf(file.getFileName()));
    run(
        () -> controller.preview(username, file),
        "Checking your trades. New tickers can take a second or two each.");
  }

  private void importTrades() {
    TradeImportState approved = viewModel.getState();
    if (task.isRunning() || approved.getReadyCount() == 0) {
      return;
    }
    String username = session.getState().getUsername();
    // Cancelling now would close the window while the trades are still being saved.
    cancelButton.setEnabled(false);
    run(() -> controller.confirm(username, approved), "Importing your trades.");
  }

  private void run(Runnable operation, String progress) {
    task.run(
        operation,
        busy -> {
          chooseButton.setEnabled(!busy);
          importButton.setEnabled(!busy && viewModel.getState().getReadyCount() > 0);
          if (busy) {
            summaryLabel.setText(progress);
          } else {
            cancelButton.setEnabled(true);
          }
        },
        () -> {
          TradeImportState failed = new TradeImportState();
          failed.setError("Something went wrong while reading this file. Nothing was imported.");
          viewModel.setState(failed);
          show(failed);
        });
  }

  /** Someone else's trades must never stay on screen after logging out. */
  private void sessionChanged() {
    viewModel.setState(new TradeImportState());
    show(viewModel.getState());
    close();
  }

  // ---- displaying the state ----

  private void show(TradeImportState state) {
    if (!state.getImported().isEmpty()) {
      close();
      onImported.accept(state.getImported());
    }
    boolean hasFile = !state.getRows().isEmpty();
    fileLabel.setText(hasFile ? state.getFileName() : NO_FILE);
    messageLabel.setText(state.getError().isEmpty() ? " " : state.getError());
    messageLabel.setVisible(!state.getError().isEmpty());
    summaryLabel.setText(state.getSummary().isEmpty() ? " " : state.getSummary());
    int ready = state.getReadyCount();
    importButton.setText(
        ready == 0 ? "Import trades" : "Import " + ready + (ready == 1 ? " trade" : " trades"));
    importButton.setEnabled(ready > 0 && !task.isRunning());
    ((StyledButton) chooseButton).setPrimary(!hasFile);
    chooseButton.setText(hasFile ? "Choose another file" : "Choose file");

    tableModel.setRowCount(0);
    for (TradeImportTableRow row : state.getRows()) {
      List<Object> cells = new ArrayList<>(List.of((Object[]) row.getCells()));
      cells.add(row.getStatus());
      cells.add(row.getNote());
      tableModel.addRow(cells.toArray());
    }
    cards.show(body, hasFile ? TABLE_CARD : HELP_CARD);
  }

  // ---- building the layout ----

  private JPanel buildTop() {
    JLabel title = new JLabel("Import trades from a CSV file");
    title.setFont(AppStyle.TITLE);
    title.setForeground(AppStyle.TEXT);
    fileLabel.setFont(AppStyle.BASE);
    fileLabel.setForeground(AppStyle.MUTED);
    messageLabel.setForeground(AppStyle.ERROR_TEXT);
    messageLabel.setBackground(AppStyle.ERROR_BACKGROUND);
    messageLabel.setVisible(false);
    JPanel top = new JPanel(new BorderLayout(0, 14));
    top.setOpaque(false);
    top.add(title, BorderLayout.NORTH);
    top.add(AppStyle.row(14, List.of(chooseButton, fileLabel)), BorderLayout.CENTER);
    top.add(messageLabel, BorderLayout.SOUTH);
    return top;
  }

  private static JPanel buildHelp() {
    JLabel title = new JLabel("What the file should look like");
    title.setFont(AppStyle.CARD_TITLE);
    title.setForeground(AppStyle.TEXT);

    JTextArea example = text(EXAMPLE);
    example.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
    example.setLineWrap(false);
    // The example can be selected and copied into a new file.
    example.setFocusable(true);
    example.setOpaque(true);
    example.setBackground(AppStyle.RAISED);
    example.setSelectionColor(AppStyle.TABLE_SELECTION);
    example.setSelectedTextColor(AppStyle.TEXT);
    example.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
    example.getAccessibleContext().setAccessibleName("Example file");

    JPanel content = new JPanel(new BorderLayout(0, 16));
    content.setOpaque(false);
    content.add(example, BorderLayout.NORTH);
    content.add(text(HELP), BorderLayout.CENTER);
    final CardPanel card = new CardPanel(new BorderLayout(0, 14));
    card.add(title, BorderLayout.NORTH);
    card.add(content, BorderLayout.CENTER);
    return card;
  }

  private static JTextArea text(String words) {
    JTextArea area = new JTextArea(words);
    area.setFont(AppStyle.BASE);
    area.setForeground(AppStyle.TEXT);
    area.setEditable(false);
    area.setFocusable(false);
    area.setOpaque(false);
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    area.setBorder(null);
    return area;
  }

  private JPanel buildTable() {
    TableStyle.apply(table, 4, 5, new PreviewCell());
    table.getColumnModel().getColumn(REASON_COLUMN).setCellRenderer(new ReasonCell());
    int[] widths = {52, 104, 104, 90, 92, 92, 120, 360};
    for (int i = 0; i < widths.length; i++) {
      table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
    }
    JScrollPane scroll = new JScrollPane(table);
    scroll.setColumnHeaderView(table.getTableHeader());
    scroll.getColumnHeader().setOpaque(false);
    AppTheme.styleScroll(scroll);
    CardPanel card = new CardPanel(new BorderLayout());
    card.add(scroll, BorderLayout.CENTER);
    return card;
  }

  private JPanel buildFooter() {
    summaryLabel.setFont(AppStyle.BASE);
    summaryLabel.setForeground(AppStyle.MUTED);
    JPanel footer = new JPanel(new BorderLayout(16, 0));
    footer.setOpaque(false);
    footer.add(summaryLabel, BorderLayout.CENTER);
    footer.add(AppStyle.row(10, List.of(cancelButton, importButton)), BorderLayout.EAST);
    return footer;
  }

  private void nameComponents() {
    chooseButton.setName("importChooseButton");
    fileLabel.setName("importFile");
    messageLabel.setName("importMessage");
    table.setName("importTable");
    summaryLabel.setName("importSummary");
    cancelButton.setName("importCancelButton");
    importButton.setName("importConfirmButton");
  }

  /** Shows each value as written in the file, and the trade's status as a badge. */
  private static final class PreviewCell extends TableStyle.Cell {
    PreviewCell() {
      // Swing would otherwise run any HTML the file contains, which could load remote images.
      putClientProperty("html.disable", true);
    }

    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      super.getTableCellRendererComponent(table, value, selected, focused, row, column);
      if (column == 0) {
        setFont(AppStyle.SMALL);
        setForeground(AppStyle.MUTED);
      } else if (column == STATUS_COLUMN) {
        if (TradeImportTableRow.READY.equals(value)) {
          showBadge(AppStyle.SUCCESS_TEXT, AppStyle.SUCCESS_BACKGROUND);
        } else if (TradeImportTableRow.DUPLICATE.equals(value)) {
          showBadge(AppStyle.MUTED, AppStyle.RAISED);
        } else {
          showBadge(AppStyle.WARNING_TEXT, AppStyle.WARNING_BACKGROUND);
        }
      }
      return this;
    }
  }

  /** Wraps the reason onto as many lines as it needs, making its row taller if necessary. */
  private static final class ReasonCell extends JTextArea implements TableCellRenderer {
    ReasonCell() {
      setFont(AppStyle.SMALL);
      setForeground(AppStyle.MUTED);
      setBackground(AppStyle.TABLE_SELECTION);
      setLineWrap(true);
      setWrapStyleWord(true);
    }

    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      setText(String.valueOf(value));
      setOpaque(selected);
      setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
      setSize(table.getColumnModel().getColumn(column).getWidth(), Short.MAX_VALUE);
      int textHeight = getPreferredSize().height;
      int rowHeight = Math.max(table.getRowHeight(), textHeight + 14);
      if (table.getRowHeight(row) != rowHeight) {
        table.setRowHeight(row, rowHeight);
      }
      int top = (rowHeight - textHeight) / 2;
      setBorder(BorderFactory.createEmptyBorder(top, 10, 0, 10));
      return this;
    }
  }
}
