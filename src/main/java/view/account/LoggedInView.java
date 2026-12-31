package view.account;

import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.account.LogoutController;
import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import view.common.AppStyle;
import view.common.NavIcon;
import view.common.PageHeader;
import view.common.SideBar;
import view.common.StyledButton;
import view.common.TableStyle;

/**
 * The screen shown while a user is logged in: a side bar with the app's name, links to every
 * feature, the user's name and a log-out button, beside the selected feature.
 */
public class LoggedInView extends JPanel {
  private final LoggedInViewModel viewModel;

  private final JLabel greetingLabel = new JLabel(" ");
  private final SideBar sideBar;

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
    setBackground(AppStyle.PAGE);

    final JButton logoutButton = new StyledButton("Log out", false);
    greetingLabel.setName("greeting");
    greetingLabel.setForeground(AppStyle.MUTED);
    greetingLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
    logoutButton.setName("logoutButton");
    JPanel user = new JPanel(new BorderLayout(0, 12));
    user.setOpaque(false);
    user.add(greetingLabel, BorderLayout.NORTH);
    user.add(logoutButton, BorderLayout.CENTER);
    sideBar = new SideBar(user);
    add(sideBar, BorderLayout.WEST);

    logoutButton.addActionListener(e -> logoutController.execute());
    viewModel.addPropertyChangeListener(e -> onEdt(() -> show((LoggedInState) e.getNewValue())));
    show(viewModel.getState());
  }

  public String getViewName() {
    return viewModel.getViewName();
  }

  /**
   * Shows the feature screens, with a side bar link for each.
   *
   * @param features one tab per feature
   * @param icons one side bar icon per tab, in the same order
   */
  public void showFeatures(JTabbedPane features, NavIcon... icons) {
    sideBar.navigate(features, icons);
    add(features, BorderLayout.CENTER);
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
