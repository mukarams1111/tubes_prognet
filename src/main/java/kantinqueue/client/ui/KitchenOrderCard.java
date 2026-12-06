package kantinqueue.client.ui;

import kantinqueue.common.OrderStatus;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Consumer;

/**
 * Kartu satu pesanan di papan dapur.
 * Menampilkan nomor antrean besar, identifier, item detail,
 * catatan, timer durasi tunggu, dan tombol aksi.
 */
public class KitchenOrderCard extends JPanel {

   private final String orderId;
   private final int nomorAntrean;
   private final String identifier;
   private final Instant waktuPesan;

   private final JLabel timerLabel = new JLabel("00:00");
   private final JButton cookBtn = new JButton("Mulai Masak");
   private final JButton readyBtn = new JButton("Selesai");

   private OrderStatus currentStatus;

   public KitchenOrderCard(String orderId, int nomorAntrean, String identifier,
         String itemsDetail, String catatan, Instant waktuPesan,
         OrderStatus status,
         Consumer<String> onCook,
         Consumer<String> onReady) {
      this.orderId = orderId;
      this.nomorAntrean = nomorAntrean;
      this.identifier = identifier;
      this.waktuPesan = waktuPesan;
      this.currentStatus = status;

      setLayout(new BorderLayout(8, 8));
      setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(200, 200, 200)),
            new EmptyBorder(10, 12, 10, 12)));
      setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));

      // Header: nomor antrean + timer
      JLabel nomor = new JLabel("#" + nomorAntrean);
      nomor.setFont(nomor.getFont().deriveFont(Font.BOLD, 24f));
      nomor.setForeground(new Color(0, 102, 51));

      timerLabel.setFont(timerLabel.getFont().deriveFont(Font.BOLD, 18f));
      timerLabel.setForeground(new Color(153, 51, 0));
      timerLabel.setHorizontalAlignment(SwingConstants.RIGHT);

      JPanel header = new JPanel(new BorderLayout());
      header.add(nomor, BorderLayout.WEST);
      header.add(timerLabel, BorderLayout.EAST);

      // Info tengah
      JLabel identLbl = new JLabel(identifier);
      identLbl.setFont(identLbl.getFont().deriveFont(Font.BOLD, 14f));

      JTextArea items = new JTextArea(itemsDetail.replace("|", "\n"));
      items.setEditable(false);
      items.setLineWrap(true);
      items.setWrapStyleWord(true);
      items.setBackground(getBackground());
      items.setBorder(null);

      JPanel infoPanel = new JPanel();
      infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
      infoPanel.add(identLbl);
      infoPanel.add(Box.createVerticalStrut(4));
      infoPanel.add(items);

      if (catatan != null && !catatan.isBlank()) {
         JLabel cat = new JLabel("Catatan: " + catatan);
         cat.setOpaque(true);
         cat.setBackground(new Color(255, 250, 205));
         cat.setBorder(new EmptyBorder(4, 6, 4, 6));
         cat.setFont(cat.getFont().deriveFont(Font.ITALIC));
         infoPanel.add(Box.createVerticalStrut(4));
         infoPanel.add(cat);
      }

      // Aksi
      JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
      actions.add(cookBtn);
      actions.add(readyBtn);

      add(header, BorderLayout.NORTH);
      add(infoPanel, BorderLayout.CENTER);
      add(actions, BorderLayout.SOUTH);

      cookBtn.addActionListener(e -> {
         cookBtn.setEnabled(false);
         onCook.accept(orderId);
      });
      readyBtn.addActionListener(e -> {
         readyBtn.setEnabled(false);
         onReady.accept(orderId);
      });

      updateTimer();
      applyStatus();
   }

   public String getOrderId() {
      return orderId;
   }

   /** Dipanggil setiap detik oleh timer global. */
   public void updateTimer() {
      long secs = Math.max(0, Duration.between(waktuPesan, Instant.now()).getSeconds());
      timerLabel.setText(String.format("%02d:%02d", secs / 60, secs % 60));
   }

   /** Update status; tombol aktif/nonaktif sesuai. */
   public void setStatus(OrderStatus status) {
      this.currentStatus = status;
      applyStatus();
   }

   private void applyStatus() {
      switch (currentStatus) {
         case DIPROSES_DAPUR -> {
            cookBtn.setEnabled(true);
            readyBtn.setEnabled(false);
         }
         case SEDANG_DIMASAK -> {
            cookBtn.setEnabled(false);
            readyBtn.setEnabled(true);
         }
         default -> {
            cookBtn.setEnabled(false);
            readyBtn.setEnabled(false);
         }
      }
   }
}