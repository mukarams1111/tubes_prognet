package kantinqueue.client;

import kantinqueue.client.ui.CartTableModel;
import kantinqueue.client.ui.MenuCardPanel;
import kantinqueue.common.ItemCodec;
import kantinqueue.common.OrderStatus;
import kantinqueue.common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * UI Pembeli: katalog bergambar, keranjang, kirim pesanan,
 * panel status pesanan real-time, dan simpan struk.
 */
public class CustomerUI {

   private final JFrame frame;
   private final ClientConnection conn;
   private final String identifier;

   // Katalog & keranjang
   private final JPanel catalogPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
   private final Map<String, MenuCardPanel> cardsById = new HashMap<>();
   private final CartTableModel cartModel = new CartTableModel();
   private final JTable cartTable = new JTable(cartModel);
   private final JLabel totalLabel = new JLabel("Total: Rp0");
   private final JTextField catatanField = new JTextField(20);
   private final JButton kirimBtn = new JButton("Kirim Pesanan");

   // Status pesanan
   private final JLabel statusTitle = new JLabel("Belum ada pesanan aktif");
   private final JLabel statusDetail = new JLabel(" ");
   private final JButton simpanStrukBtn = new JButton("Simpan Struk (.txt)");

   // State
   private String currentOrderId = null;
   private int currentNomorAntrean = 0;
   private String currentItemsSummary = "";
   private String currentCatatan = "";
   private long currentTotal = 0;
   private OrderStatus currentStatus = null;

   public CustomerUI(ClientConnection conn, String identifier) {
      this.conn = conn;
      this.identifier = identifier;
      conn.setListener(new CustomerListener());

      frame = new JFrame("KantinQueue - Pembeli (" + identifier + ")");
      frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
      frame.setLayout(new BorderLayout(8, 8));

      JLabel title = new JLabel(" Selamat datang, " + identifier, SwingConstants.LEFT);
      title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
      JPanel top = new JPanel(new BorderLayout());
      top.setBorder(new EmptyBorder(8, 8, 0, 8));
      top.add(title, BorderLayout.WEST);

      // Katalog
      catalogPanel.setBorder(BorderFactory.createTitledBorder("Menu"));
      JScrollPane catalogScroll = new JScrollPane(catalogPanel);
      catalogScroll.setPreferredSize(new Dimension(700, 320));

      // Keranjang
      cartTable.setRowHeight(24);
      cartTable.getColumnModel().getColumn(0).setPreferredWidth(200);
      cartTable.getColumnModel().getColumn(1).setPreferredWidth(80);
      cartTable.getColumnModel().getColumn(2).setPreferredWidth(50);
      cartTable.getColumnModel().getColumn(3).setPreferredWidth(100);
      JScrollPane cartScroll = new JScrollPane(cartTable);
      cartScroll.setBorder(BorderFactory.createTitledBorder("Keranjang"));

      JButton hapusBtn = new JButton("Hapus Baris");
      hapusBtn.addActionListener(e -> {
         int row = cartTable.getSelectedRow();
         if (row >= 0) {
            cartModel.removeRow(row);
            refreshTotal();
         }
      });
      JButton kosongkanBtn = new JButton("Kosongkan");
      kosongkanBtn.addActionListener(e -> {
         cartModel.clear();
         refreshTotal();
      });

      JPanel cartActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
      cartActions.add(hapusBtn);
      cartActions.add(kosongkanBtn);
      cartActions.add(new JLabel("Catatan:"));
      catatanField.setToolTipText("mis. tidak pedas, tanpa es");
      cartActions.add(catatanField);

      totalLabel.setFont(totalLabel.getFont().deriveFont(Font.BOLD, 14f));
      JPanel cartSouth = new JPanel(new BorderLayout());
      cartSouth.add(totalLabel, BorderLayout.WEST);
      JPanel kirimPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
      kirimPanel.add(kirimBtn);
      cartSouth.add(kirimPanel, BorderLayout.EAST);

      JPanel cartWrapper = new JPanel(new BorderLayout());
      cartWrapper.add(cartScroll, BorderLayout.CENTER);
      cartWrapper.add(cartActions, BorderLayout.NORTH);
      cartWrapper.add(cartSouth, BorderLayout.SOUTH);

      // Status pesanan
      JPanel statusPanel = new JPanel();
      statusPanel.setLayout(new BoxLayout(statusPanel, BoxLayout.Y_AXIS));
      statusPanel.setBorder(BorderFactory.createTitledBorder("Status Pesanan Saya"));
      statusTitle.setFont(statusTitle.getFont().deriveFont(Font.BOLD, 16f));
      statusTitle.setOpaque(true);
      statusTitle.setBorder(new EmptyBorder(8, 12, 8, 12));
      statusTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
      statusDetail.setBorder(new EmptyBorder(4, 12, 4, 12));
      statusDetail.setAlignmentX(Component.LEFT_ALIGNMENT);
      JPanel strukPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
      strukPanel.add(simpanStrukBtn);
      strukPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
      statusPanel.add(statusTitle);
      statusPanel.add(statusDetail);
      statusPanel.add(strukPanel);
      simpanStrukBtn.setEnabled(false);

      // Layout utama: katalog kiri, kanan keranjang + status
      JPanel right = new JPanel(new BorderLayout(8, 8));
      right.add(cartWrapper, BorderLayout.CENTER);
      right.add(statusPanel, BorderLayout.SOUTH);

      JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
            catalogScroll, right);
      split.setResizeWeight(0.6);

      frame.add(top, BorderLayout.NORTH);
      frame.add(split, BorderLayout.CENTER);

      // Action listeners
      kirimBtn.addActionListener(e -> kirimPesanan());
      simpanStrukBtn.addActionListener(e -> simpanStruk());

      frame.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            conn.close();
         }
      });

      frame.setSize(1200, 720);
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);

      refreshTotal();
      applyStatusVisual();
   }

   // ========== Aksi ==========

   private void tambahKeKeranjang(String menuId, int qty) {
      MenuCardPanel card = cardsById.get(menuId);
      if (card == null)
         return;
      // Ambil data menu dari katalog (nama & harga)
      // Kita simpan via naming pattern di kartu (lihat listener onMenuData)
      // Untuk kesederhanaan, kita cari di listener map
      MenuInfo info = menuInfoMap.get(menuId);
      if (info == null)
         return;
      cartModel.addOrIncrement(menuId, info.nama(), info.harga(), qty);
      refreshTotal();
   }

   private void refreshTotal() {
      totalLabel.setText("Total: Rp" + cartModel.totalHarga());
   }

   private void kirimPesanan() {
      if (cartModel.isEmpty()) {
         JOptionPane.showMessageDialog(frame, "Keranjang kosong.", "Info",
               JOptionPane.INFORMATION_MESSAGE);
         return;
      }
      Map<String, Integer> items = new HashMap<>();
      for (CartTableModel.CartItem ci : cartModel.snapshot()) {
         items.put(ci.menuId(), ci.qty());
      }
      String encoded = ItemCodec.encode(items);
      String catatan = Protocol.sanitize(catatanField.getText());
      long total = cartModel.totalHarga();

      String frame_ = Protocol.build(Protocol.CREATE_ORDER,
            identifier, encoded, catatan, String.valueOf(total));
      conn.send(frame_);
      kirimBtn.setEnabled(false);
      statusTitle.setText("Menunggu konfirmasi server...");
      statusTitle.setBackground(new Color(255, 235, 156));
   }

   private void simpanStruk() {
      if (currentOrderId == null)
         return;
      Path path = Path.of("struk_" + currentOrderId + ".txt");
      try (Writer w = new OutputStreamWriter(
            new FileOutputStream(path.toFile()), StandardCharsets.UTF_8)) {
         w.write("===== STRUK KANTINQUEUE =====\n");
         w.write("Order ID    : " + currentOrderId + "\n");
         w.write("No. Antrean : " + currentNomorAntrean + "\n");
         w.write("Pembeli     : " + identifier + "\n");
         w.write("Item        : " + currentItemsSummary + "\n");
         w.write("Catatan     : " + (currentCatatan.isEmpty() ? "-" : currentCatatan) + "\n");
         w.write("Total       : Rp" + currentTotal + "\n");
         w.write("Status      : " + (currentStatus == null ? "-" : currentStatus.name()) + "\n");
         w.write("==============================\n");
         JOptionPane.showMessageDialog(frame, "Struk disimpan: " + path.toAbsolutePath(),
               "Sukses", JOptionPane.INFORMATION_MESSAGE);
      } catch (IOException ex) {
         JOptionPane.showMessageDialog(frame, "Gagal simpan struk: " + ex.getMessage(),
               "Error", JOptionPane.ERROR_MESSAGE);
      }
   }

   // ========== Status visual ==========

   private void applyStatusVisual() {
      if (currentStatus == null) {
         statusTitle.setText("Belum ada pesanan aktif");
         statusTitle.setBackground(new Color(230, 230, 230));
         statusDetail.setText(" ");
         simpanStrukBtn.setEnabled(false);
         kirimBtn.setEnabled(true);
         return;
      }

      String human;
      Color bg;
      switch (currentStatus) {
         case MENUNGGU_BAYAR -> {
            human = "Menunggu pembayaran di kasir";
            bg = new Color(255, 235, 156); // kuning
         }
         case DIPROSES_DAPUR -> {
            human = "Lunas - pesanan diteruskan ke dapur";
            bg = new Color(180, 220, 255); // biru
         }
         case SEDANG_DIMASAK -> {
            human = "Sedang dimasak";
            bg = new Color(255, 200, 140); // oranye
         }
         case SIAP_DIAMBIL -> {
            human = "SIAP DIAMBIL - silakan ke counter!";
            bg = new Color(160, 240, 160); // hijau
         }
         case DIBATALKAN -> {
            human = "Dibatalkan";
            bg = new Color(255, 160, 160); // merah
         }
         default -> {
            human = currentStatus.name();
            bg = new Color(230, 230, 230);
         }
      }
      statusTitle.setText("#" + currentNomorAntrean + " - " + human);
      statusTitle.setBackground(bg);
      statusDetail.setText("<html>Order " + currentOrderId + " | "
            + currentItemsSummary + " | Rp" + currentTotal
            + (currentCatatan.isEmpty() ? "" : " | catatan: " + currentCatatan)
            + "</html>");

      boolean bolehStruk = currentStatus == OrderStatus.DIPROSES_DAPUR
            || currentStatus == OrderStatus.SEDANG_DIMASAK
            || currentStatus == OrderStatus.SIAP_DIAMBIL;
      simpanStrukBtn.setEnabled(bolehStruk);

      // Pembeli boleh pesan lagi kapan saja. Keranjang kosong dicek saat klik.
      kirimBtn.setEnabled(true);
   }

   // ========== Katalog & listener ==========

   private final Map<String, MenuInfo> menuInfoMap = new HashMap<>();

   private record MenuInfo(String nama, long harga) {
   }

   private class CustomerListener implements MessageListener {

      @Override
      public void onMenuData(String id, String nama, long harga, boolean tersedia, byte[] gambar) {
         menuInfoMap.put(id, new MenuInfo(nama, harga));
         SwingUtilities.invokeLater(() -> {
            MenuCardPanel card = new MenuCardPanel(id, nama, harga, tersedia, gambar,
                  (menuId, qty) -> tambahKeKeranjang(menuId, qty));
            cardsById.put(id, card);
            catalogPanel.add(card);
            catalogPanel.revalidate();
            catalogPanel.repaint();
         });
      }

      @Override
      public void onOrderCreated(String orderId, int nomor, String ident,
            String itemsSummary, String catatan, long total) {
         SwingUtilities.invokeLater(() -> {
            currentOrderId = orderId;
            currentNomorAntrean = nomor;
            currentItemsSummary = itemsSummary;
            currentCatatan = catatan;
            currentTotal = total;
            currentStatus = OrderStatus.MENUNGGU_BAYAR;

            cartModel.clear();
            catatanField.setText("");
            refreshTotal();
            applyStatusVisual();

            JOptionPane.showMessageDialog(frame,
                  "Pesanan dibuat.\nNomor antrean Anda: #" + nomor
                        + "\nSilakan bayar di kasir.",
                  "Pesanan Terkirim", JOptionPane.INFORMATION_MESSAGE);
         });
      }

      @Override
      public void onOrderStatusUpdated(String orderId, String newStatus) {
         SwingUtilities.invokeLater(() -> {
            if (currentOrderId == null || !currentOrderId.equals(orderId))
               return;
            OrderStatus s = OrderStatus.fromString(newStatus);
            if (s == null)
               return;
            currentStatus = s;
            applyStatusVisual();
            if (s == OrderStatus.SIAP_DIAMBIL) {
               Toolkit.getDefaultToolkit().beep();
            }
         });
      }

      @Override
      public void onStockUpdated(String menuId, boolean tersedia) {
         SwingUtilities.invokeLater(() -> {
            MenuCardPanel card = cardsById.get(menuId);
            if (card != null)
               card.setTersedia(tersedia);
         });
      }

      @Override
      public void onDisconnected(String reason) {
         SwingUtilities.invokeLater(() -> {
            statusTitle.setText("Koneksi terputus: " + reason);
            statusTitle.setBackground(new Color(255, 160, 160));
            kirimBtn.setEnabled(false);
            simpanStrukBtn.setEnabled(false);
         });
      }
   }
}