package kantinqueue.client;

import kantinqueue.client.ui.KitchenOrderCard;
import kantinqueue.common.OrderStatus;
import kantinqueue.common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class KitchenUI {

   private final JFrame frame;
   private final ClientConnection conn;
   private final String identifier;

   private final JPanel cardContainer = new JPanel();
   private final Map<String, KitchenOrderCard> cardsByOrderId = new HashMap<>();
   private final Timer timer;

   public KitchenUI(ClientConnection conn, String identifier) {
      this.conn = conn;
      this.identifier = identifier;
      conn.setListener(new KitchenListener());

      frame = new JFrame("KantinQueue - Dapur (" + identifier + ")");
      frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
      frame.setLayout(new BorderLayout(8, 8));

      JLabel title = new JLabel(" Dapur: " + identifier, SwingConstants.LEFT);
      title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
      JPanel top = new JPanel(new BorderLayout());
      top.setBorder(new EmptyBorder(8, 8, 0, 8));
      top.add(title, BorderLayout.WEST);

      cardContainer.setLayout(new BoxLayout(cardContainer, BoxLayout.Y_AXIS));
      cardContainer.setBorder(new EmptyBorder(8, 8, 8, 8));
      JScrollPane scroll = new JScrollPane(cardContainer);
      scroll.setBorder(BorderFactory.createTitledBorder("Antrean Dapur (FIFO)"));

      frame.add(top, BorderLayout.NORTH);
      frame.add(scroll, BorderLayout.CENTER);

      frame.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            conn.close();
         }
      });

      // Timer global: update semua kartu tiap detik
      timer = new Timer(1000, e -> {
         for (KitchenOrderCard c : cardsByOrderId.values())
            c.updateTimer();
      });
      timer.start();

      frame.setSize(900, 720);
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);
   }

   private void addOrUpdateCard(String orderId, int nomor, String identifier,
         String itemsDetail, String catatan,
         Instant waktuPesan, OrderStatus status) {
      KitchenOrderCard existing = cardsByOrderId.get(orderId);
      if (existing != null) {
         existing.setStatus(status);
         return;
      }
      KitchenOrderCard card = new KitchenOrderCard(orderId, nomor, identifier,
            itemsDetail, catatan, waktuPesan, status,
            this::onCook, this::onReady);
      cardsByOrderId.put(orderId, card);
      cardContainer.add(card);
      cardContainer.add(Box.createVerticalStrut(4));
      cardContainer.revalidate();
      cardContainer.repaint();
   }

   private void removeCard(String orderId) {
      KitchenOrderCard card = cardsByOrderId.remove(orderId);
      if (card == null)
         return;
      // Hapus kartu dan spacer sesudahnya (jika ada)
      cardContainer.remove(card);
      cardContainer.revalidate();
      cardContainer.repaint();
   }

   private void onCook(String orderId) {
      conn.send(Protocol.build(Protocol.UPDATE_COOK_STATUS, orderId,
            OrderStatus.SEDANG_DIMASAK.name()));
   }

   private void onReady(String orderId) {
      conn.send(Protocol.build(Protocol.UPDATE_COOK_STATUS, orderId,
            OrderStatus.SIAP_DIAMBIL.name()));
   }

   private class KitchenListener implements MessageListener {

      @Override
      public void onOrderCreated(String orderId, int nomor, String ident,
            String itemsSummary, String itemsDetail,
            String catatan, long total) {
         // Dapur tidak menerima ORDER_CREATED; hanya setelah DIPROSES_DAPUR
      }

      @Override
      public void onOrderSnapshot(String orderId, int nomor, String ident,
            String itemsSummary, String itemsDetail,
            String catatan, long total, String status,
            long waktuPesanEpochMs) {
         OrderStatus s = OrderStatus.fromString(status);
         if (s == null)
            return;
         if (s != OrderStatus.DIPROSES_DAPUR && s != OrderStatus.SEDANG_DIMASAK)
            return;

         // Gunakan waktuPesan dari server jika ada, fallback ke now
         Instant waktu = waktuPesanEpochMs > 0
               ? Instant.ofEpochMilli(waktuPesanEpochMs)
               : Instant.now();

         SwingUtilities.invokeLater(() -> addOrUpdateCard(
               orderId, nomor, ident, itemsDetail, catatan, waktu, s));
      }

      @Override
      public void onOrderStatusUpdated(String orderId, String newStatus) {
         OrderStatus s = OrderStatus.fromString(newStatus);
         if (s == null)
            return;
         SwingUtilities.invokeLater(() -> {
            if (s == OrderStatus.DIPROSES_DAPUR) {
               // Pesanan baru masuk — tapi kita tidak punya itemsDetail di sini.
               // Solusinya: pakai snapshot info dari ORDER_SNAPSHOT sebelumnya
               // (Kasir baru konfirmasi → server broadcast UPDATE, tapi data lengkap
               //  tidak dikirim ulang). Untuk Dapur, ini kasus yang perlu
               //  diperhatikan: sebaiknya server kirim ORDER_SNAPSHOT juga saat
               //  status DIPROSES_DAPUR untuk client DAPUR.
               System.out.println("[kitchen] Order " + orderId
                     + " baru DIPROSES_DAPUR, tapi detail belum tersedia di client.");
            } else if (s == OrderStatus.SEDANG_DIMASAK) {
               KitchenOrderCard c = cardsByOrderId.get(orderId);
               if (c != null)
                  c.setStatus(s);
            } else if (s == OrderStatus.SIAP_DIAMBIL) {
               removeCard(orderId);
            } else if (s == OrderStatus.DIBATALKAN) {
               removeCard(orderId);
            }
         });
      }

      @Override
      public void onDisconnected(String reason) {
         SwingUtilities.invokeLater(() -> {
            timer.stop();
            JOptionPane.showMessageDialog(frame,
                  "Koneksi terputus: " + reason, "Error",
                  JOptionPane.ERROR_MESSAGE);
         });
      }
   }
}