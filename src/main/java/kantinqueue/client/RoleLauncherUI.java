package kantinqueue.client;

import kantinqueue.common.Protocol;
import kantinqueue.common.Role;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.IOException;

/**
 * Layar awal client: input IP, port, role, identifier, tombol Connect.
 * Setelah berhasil, membuka UI sesuai role.
 */
public class RoleLauncherUI {

   public static void main(String[] args) {
      SwingUtilities.invokeLater(RoleLauncherUI::new);
   }

   private final JFrame frame;
   private final JTextField hostField = new JTextField("127.0.0.1", 14);
   private final JTextField portField = new JTextField(String.valueOf(Protocol.DEFAULT_PORT), 6);
   private final JComboBox<Role> roleBox = new JComboBox<>(Role.values());
   private final JTextField identField = new JTextField("Meja-05", 14);
   private final JButton connectBtn = new JButton("Connect");
   private final JLabel statusLabel = new JLabel(" ");

   public RoleLauncherUI() {
      frame = new JFrame("KantinQueue — Launcher");
      frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
      frame.setLayout(new BorderLayout());

      JPanel form = new JPanel(new GridBagLayout());
      form.setBorder(new EmptyBorder(16, 16, 16, 16));
      GridBagConstraints gbc = new GridBagConstraints();
      gbc.insets = new Insets(4, 4, 4, 4);
      gbc.anchor = GridBagConstraints.WEST;
      gbc.fill = GridBagConstraints.HORIZONTAL;

      int row = 0;
      addRow(form, gbc, row++, "Server IP:", hostField);
      addRow(form, gbc, row++, "Port:", portField);
      addRow(form, gbc, row++, "Peran:", roleBox);
      addRow(form, gbc, row++, "Identifier:", identField);
      gbc.gridx = 0;
      gbc.gridy = row;
      gbc.gridwidth = 2;
      form.add(connectBtn, gbc);
      gbc.gridy = row + 1;
      form.add(statusLabel, gbc);

      // Update default identifier saat role berubah
      roleBox.addActionListener(e -> {
         Role r = (Role) roleBox.getSelectedItem();
         if (r == Role.KASIR)
            identField.setText("Kasir-1");
         else if (r == Role.DAPUR)
            identField.setText("Dapur-1");
         else
            identField.setText("Meja-05");
      });

      connectBtn.addActionListener(e -> onConnect());

      frame.add(form, BorderLayout.CENTER);
      frame.pack();
      frame.setMinimumSize(new Dimension(400, 260));
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);
   }

   private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent field) {
      gbc.gridx = 0;
      gbc.gridy = row;
      gbc.gridwidth = 1;
      panel.add(new JLabel(label), gbc);
      gbc.gridx = 1;
      panel.add(field, gbc);
   }

   private void onConnect() {
      String host = hostField.getText().trim();
      int port;
      try {
         port = Integer.parseInt(portField.getText().trim());
      } catch (NumberFormatException ex) {
         statusLabel.setText("Port tidak valid");
         return;
      }
      Role role = (Role) roleBox.getSelectedItem();
      String ident = identField.getText().trim();
      if (ident.isEmpty()) {
         statusLabel.setText("Identifier wajib diisi");
         return;
      }

      connectBtn.setEnabled(false);
      statusLabel.setText("Menghubungkan ke " + host + ":" + port + "...");

      // Koneksi di background agar UI tidak freeze
      new Thread(() -> {
         try {
            ClientConnection conn = new ClientConnection(host, port,
                  role.name(), ident, new LauncherMessageListener());
            SwingUtilities.invokeLater(() -> openRoleUI(conn, role, ident));
         } catch (IOException ex) {
            SwingUtilities.invokeLater(() -> {
               statusLabel.setText("Gagal connect: " + ex.getMessage());
               connectBtn.setEnabled(true);
            });
         }
      }, "launcher-connect").start();
   }

   private void openRoleUI(ClientConnection conn, Role role, String ident) {
      frame.dispose();
      switch (role) {
         case PEMBELI -> new CustomerUI(conn, ident);
         case KASIR -> new CashierUI(conn, ident);
         case DAPUR -> new KitchenUI(conn, ident);
      }
   }

   /**
    * Listener minimal untuk launcher: hanya log.
    * UI asli punya listener sendiri (dibuat di Iterasi 4+).
    */
   private static class LauncherMessageListener implements MessageListener {
      @Override
      public void onDisconnected(String reason) {
         System.err.println("[launcher] Disconnected: " + reason);
      }
   }
}