package view.account;

import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.account.LogoutController;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import view.common.AppStyle;
import view.common.Backdrop;
import view.common.PageHeader;
import view.common.StyledButton;
import view.common.TableStyle;
import view.common.TopBar;

/**
 * The screen shown while a user is logged in: a bar across the top with links to every feature, the
 * user's name and a log-out button, above the selected feature. All of it sits on one background,
 * which is green or red depending on the user's portfolio.
 */
public class LoggedInView extends Backdrop {
  private static final int LONGEST_NAME = 200;
  private final LoggedInViewModel viewModel;

  private final JLabel greetingLabel =
      new JLabel(" ") {
        @Override
        public Dimension getPreferredSize() {
          Dimension size = super.getPreferredSize();
          return new Dimension(Math.min(LONGEST_NAME, size.width), size.height);
        }
      };
  private final TopBar topBar;

  /**
   * Creates the screen.
   *
   * @param logoutController runs the log-out use case
   * @param viewModel the session state this screen displays
   */
  public LoggedInView(LogoutController logoutController, LoggedInViewModel viewModel) {
    super(new BorderLayout());
    this.viewModel = viewModel;
    // The feature screens leave out the user's name when they are inside this one.
    setName(PageHeader.SHOWS_USER);

    final JButton logoutButton = new StyledButton("Log out", false);
    greetingLabel.setName("greeting");
    greetingLabel.setForeground(AppStyle.SOFT);
    greetingLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
    logoutButton.setName("logoutButton");
    logoutButton.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
    topBar = new TopBar(AppStyle.row(12, List.of(greetingLabel, logoutButton)));
    add(topBar, BorderLayout.NORTH);

    logoutButton.addActionListener(e -> logoutController.execute());
    viewModel.addPropertyChangeListener(e -> onEdt(() -> show((LoggedInState) e.getNewValue())));
    show(viewModel.getState());
  }

  public String getViewName() {
    return viewModel.getViewName();
  }

  /**
   * Shows the feature screens, with a link in the top bar for each.
   *
   * @param features one tab per feature
   */
  public void showFeatures(JTabbedPane features) {
    topBar.navigate(features);
    add(features, BorderLayout.CENTER);
    features.addChangeListener(e -> showGlowFor((JComponent) features.getSelectedComponent()));
    showGlowFor((JComponent) features.getSelectedComponent());
  }

  private void show(LoggedInState state) {
    String text = state.isLoggedIn() ? "Logged in as " + state.getUsername() : " ";
    greetingLabel.setFont(AppStyle.fontFor(AppStyle.SMALL, text));
    greetingLabel.setText(text);
    greetingLabel.setIcon(state.isLoggedIn() ? TableStyle.userIcon(state.getUsername()) : null);
    greetingLabel.setIconTextGap(10);
    greetingLabel.setToolTipText(state.isLoggedIn() ? text : null);
  }

  /** Swing components must only be touched on the event dispatch thread. */
  private static void onEdt(Runnable update) {
    if (SwingUtilities.isEventDispatchThread()) {
      update.run();
    } else {
      SwingUtilities.invokeLater(update);
    }
  }
}
