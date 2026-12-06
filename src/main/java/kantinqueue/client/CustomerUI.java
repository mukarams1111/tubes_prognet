package kantinqueue.client;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class CustomerUI {

   private final JFrame frame;
   private final ClientConnection conn;
   private final String identifier;
   private final JTextArea logArea = new JTextArea(15, 60);
   private final DefaultListModel<String> menuModel = new DefaultListModel<>();
   private final JList<String> menuList = new JList<>(menuModel);

   public CustomerUI(ClientConnection conn, String identifier) {
      this.conn = conn;
      this.identifier = identifier;

      conn.setListener(new CustomerListener());

      frame = new JFrame("KantinQueue — Pembeli (" + identifier + ")");
      frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
      frame.setLayout(new BorderLayout(8, 8));

      JLabel title = new JLabel(" Selamat datang, " + identifier, SwingConstants.LEFT);
      title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));

      JPanel top = new JPanel(new BorderLayout());
      top.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
      top.add(title, BorderLayout.WEST);

      menuList.setBorder(BorderFactory.createTitledBorder("Menu (iterasi 3 — stub)"));
      logArea.setEditable(false);
      logArea.setBorder(BorderFactory.createTitledBorder("Log event"));

      frame.add(top, BorderLayout.NORTH);
      frame.add(new JScrollPane(menuList), BorderLayout.CENTER);
      frame.add(new JScrollPane(logArea), BorderLayout.SOUTH);

      frame.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            conn.close();
         }
      });

      frame.setSize(700, 600);
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);
   }

   private void log(String msg) {
      SwingUtilities.invokeLater(() -> logArea.append(
            "Terhubung sebagai pembeli " + identifier + ". Pesanan Anda akan muncul di sini.\n"));
   }

   private class CustomerListener implements MessageListener {
      @Override
      public void onMenuData(String id, String nama, long harga, boolean tersedia, byte[] gambar) {
         String line = id + " | " + nama + " | Rp" + harga
               + " | " + (tersedia ? "Tersedia" : "Habis")
               + " | gambar=" + gambar.length + "B";
         SwingUtilities.invokeLater(() -> menuModel.addElement(line));
      }

      @Override
      public void onMenuDataEnd() {
         log("Menu selesai dimuat.");
      }

      @Override
      public void onOrderCreated(String orderId, int nomor, String ident,
            String items, String catatan, long total) {
         log("Pesanan #" + nomor + " dibuat: " + items + " = Rp" + total);
      }

      @Override
      public void onOrderStatusUpdated(String orderId, String newStatus) {
         log("Status " + orderId + " -> " + newStatus);
      }

      @Override
      public void onStockUpdated(String menuId, boolean tersedia) {
         log("Stok " + menuId + " -> " + (tersedia ? "Tersedia" : "Habis"));
      }

      @Override
      public void onDisconnected(String reason) {
         log("Disconnected: " + reason);
         SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Koneksi terputus: " + reason));
      }
   }
}