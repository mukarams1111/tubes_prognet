package kantinqueue.client;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class KitchenUI {

   private final JFrame frame;
   private final ClientConnection conn;
   private final String identifier;
   private final JTextArea logArea = new JTextArea(20, 70);

   public KitchenUI(ClientConnection conn, String identifier) {
      this.conn = conn;
      this.identifier = identifier;

      conn.setListener(new KitchenListener());

      frame = new JFrame("KantinQueue — Dapur (" + identifier + ")");
      frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
      frame.setLayout(new BorderLayout(8, 8));

      JLabel title = new JLabel(" Dapur: " + identifier, SwingConstants.LEFT);
      title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));

      logArea.setEditable(false);
      logArea.setBorder(BorderFactory.createTitledBorder("Log event (iterasi 3 — stub)"));

      JPanel top = new JPanel(new BorderLayout());
      top.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
      top.add(title, BorderLayout.WEST);

      frame.add(top, BorderLayout.NORTH);
      frame.add(new JScrollPane(logArea), BorderLayout.CENTER);

      frame.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            conn.close();
         }
      });

      frame.setSize(800, 600);
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);

      SwingUtilities.invokeLater(() -> logArea.append(
            "Terhubung sebagai dapur. Pesanan lunas akan muncul di sini.\n"));
   }

   private void log(String msg) {
      SwingUtilities.invokeLater(() -> logArea.append(msg + "\n"));
   }

   private class KitchenListener implements MessageListener {
      @Override
      public void onOrderStatusUpdated(String orderId, String newStatus) {
         log("[STATUS] " + orderId + " -> " + newStatus);
         if ("DIPROSES_DAPUR".equals(newStatus)) {
            log("  >>> Pesanan " + orderId + " masuk antrean dapur!");
         }
      }

      @Override
      public void onDisconnected(String reason) {
         log("Disconnected: " + reason);
         SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Koneksi terputus: " + reason));
      }
   }
}