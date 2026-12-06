package kantinqueue.client;

import kantinqueue.client.ui.CartTableModel;
import kantinqueue.client.ui.MenuCardPanel;
import kantinqueue.common.ItemCodec;
import kantinqueue.common.OrderStatus;
import kantinqueue.common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CustomerUI {

   private final JFrame frame;
   private final ClientConnection conn;
   private final String identifier;

   /** Panel grid 3 kolom; setiap sel berisi wrapper yang menengahkan kartu. */
   private final JPanel catalogPanel = new JPanel(new GridLayout(0, 3, 8, 8));
   private final Map<String, MenuCardPanel> cardsById = new HashMap<>();
   private final Map<String, MenuInfo> menuInfoMap = new HashMap<>();

   private final CartTableModel cartModel = new CartTableModel();
   private final JTable cartTable = new JTable(cartModel);
   private final JLabel totalLabel = new JLabel("Total: Rp0");
   private final JTextField catatanGlobalField = new JTextField(20);
   private final JButton kirimBtn = new JButton("Kirim Pesanan");

   // Status pesanan aktif (terakhir)
   private final JLabel statusTitle = new JLabel("Belum ada pesanan aktif");
   private final JLabel statusDetail = new JLabel(" ");
   private final JButton simpanStrukBtn = new JButton("Simpan Struk (.txt)");

   // Riwayat pesanan (semua pesanan pembeli ini)
   private final OrderHistoryTableModel historyModel = new OrderHistoryTableModel();
   private final JTable historyTable = new JTable(historyModel);

   // State pesanan terakhir (yang sedang ditampilkan di status besar)
   private String currentOrderId = null;
   private int currentNomorAntrean = 0;
   private String currentItemsDetail = "";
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
      catalogPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createTitledBorder("Menu"),
            new EmptyBorder(8, 8, 8, 8)));
      JScrollPane catalogScroll = new JScrollPane(catalogPanel);
      catalogScroll.setPreferredSize(new Dimension(700, 280));

      // Keranjang
      cartTable.setRowHeight(26);
      cartTable.getColumnModel().getColumn(0).setPreferredWidth(180);
      cartTable.getColumnModel().getColumn(1).setPreferredWidth(80);
      cartTable.getColumnModel().getColumn(2).setPreferredWidth(40);
      cartTable.getColumnModel().getColumn(3).setPreferredWidth(160);
      cartTable.getColumnModel().getColumn(4).setPreferredWidth(100);
      JScrollPane cartScroll = new JScrollPane(cartTable);
      cartScroll.setBorder(BorderFactory.createTitledBorder(
            "Keranjang (kolom Catatan bisa diedit langsung)"));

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
      cartActions.add(new JLabel("Catatan umum:"));
      catatanGlobalField.setToolTipText("mis. bawa pulang, makan di tempat");
      cartActions.add(catatanGlobalField);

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

      // Panel status besar (pesanan terakhir)
      JPanel statusPanel = new JPanel();
      statusPanel.setLayout(new BoxLayout(statusPanel, BoxLayout.Y_AXIS));
      statusPanel.setBorder(BorderFactory.createTitledBorder("Pesanan Terakhir"));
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

      // Riwayat pesanan (tabel)
      historyTable.setRowHeight(24);
      historyTable.getColumnModel().getColumn(0).setPreferredWidth(50);
      historyTable.getColumnModel().getColumn(1).setPreferredWidth(80);
      historyTable.getColumnModel().getColumn(2).setPreferredWidth(280);
      historyTable.getColumnModel().getColumn(3).setPreferredWidth(80);
      historyTable.getColumnModel().getColumn(4).setPreferredWidth(140);
      JScrollPane historyScroll = new JScrollPane(historyTable);
      historyScroll.setBorder(BorderFactory.createTitledBorder(
            "Riwayat Semua Pesanan Saya"));

      // Layout kanan: keranjang, status, riwayat
      JPanel right = new JPanel(new GridBagLayout());
      GridBagConstraints gbc = new GridBagConstraints();
      gbc.insets = new Insets(4, 4, 4, 4);
      gbc.gridx = 0;
      gbc.weightx = 1.0;
      gbc.fill = GridBagConstraints.BOTH;

      gbc.gridy = 0;
      gbc.weighty = 0.55;
      right.add(cartWrapper, gbc);
      gbc.gridy = 1;
      gbc.weighty = 0.25;
      right.add(statusPanel, gbc);
      gbc.gridy = 2;
      gbc.weighty = 0.20;
      right.add(historyScroll, gbc);

      JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
            catalogScroll, right);
      split.setResizeWeight(0.55);

      frame.add(top, BorderLayout.NORTH);
      frame.add(split, BorderLayout.CENTER);

      kirimBtn.addActionListener(e -> kirimPesanan());
      simpanStrukBtn.addActionListener(e -> simpanStruk());

      frame.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            conn.close();
         }
      });

      frame.setSize(1280, 780);
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);

      refreshTotal();
      applyStatusVisual();
   }

   // ========== Aksi ==========

   private void tambahKeKeranjang(String menuId, int qty) {
      MenuInfo info = menuInfoMap.get(menuId);
      if (info == null)
         return;
      cartModel.addOrIncrement(menuId, info.nama(), info.harga(), qty, "");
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
      List<ItemCodec.ItemEntry> entries = new ArrayList<>();
      for (CartTableModel.CartItem ci : cartModel.snapshot()) {
         entries.add(new ItemCodec.ItemEntry(ci.menuId(), ci.qty(), ci.catatan()));
      }
      String encoded = ItemCodec.encodeDetailed(entries);
      String catatanGlobal = Protocol.sanitize(catatanGlobalField.getText());
      long total = cartModel.totalHarga();

      conn.send(Protocol.build(Protocol.CREATE_ORDER,
            identifier, encoded, catatanGlobal, String.valueOf(total)));

      cartModel.clear();
      catatanGlobalField.setText("");
      refreshTotal();
      statusTitle.setText("Mengirim pesanan...");
      statusTitle.setBackground(new Color(255, 235, 156));
   }

   private void simpanStruk() {
      if (historyModel.getRowCount() == 0) {
         JOptionPane.showMessageDialog(frame, "Belum ada pesanan.",
               "Info", JOptionPane.INFORMATION_MESSAGE);
         return;
      }

      Path path = Path.of("struk_" + identifier + ".txt");
      DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

      try (Writer w = new OutputStreamWriter(
            new FileOutputStream(path.toFile()), StandardCharsets.UTF_8)) {

         w.write("=============================================\n");
         w.write("           STRUK KANTINQUEUE\n");
         w.write("=============================================\n");
         w.write("Pembeli     : " + identifier + "\n");
         w.write("Dicetak     : " + LocalDateTime.now().format(fmt) + "\n");
         w.write("=============================================\n\n");

         long grandTotal = 0;
         long cancelledTotal = 0;
         int nomor = 1;

         for (OrderHistoryTableModel.HistoryRow row : historyModel.snapshot()) {
            if (row == null)
               continue;

            boolean cancelled = row.status() == OrderStatus.DIBATALKAN;

            w.write("--- Pesanan " + nomor++ + " ---\n");
            w.write("Order ID     : " + safe(row.orderId()) + "\n");
            w.write("No. Antrean  : " + row.nomorAntrean() + "\n");
            w.write("Items        :\n");

            String detail = safe(row.itemsDetail());
            if (detail.isEmpty()) {
               w.write("  (tidak ada detail)\n");
            } else {
               for (String item : detail.split("~")) {
                  if (!item.isBlank())
                     w.write("  - " + item + "\n");
               }
            }

            w.write("Catatan umum : "
                  + (row.catatan() == null || row.catatan().isEmpty()
                        ? "-"
                        : row.catatan())
                  + "\n");
            w.write("Total        : Rp" + row.total()
                  + (cancelled ? "  (DIBATALKAN)" : "") + "\n");
            w.write("Status       : " + row.status().name() + "\n\n");

            if (cancelled) {
               cancelledTotal += row.total();
            } else {
               grandTotal += row.total();
            }
         }

         w.write("=============================================\n");
         w.write("GRAND TOTAL  : Rp" + grandTotal + "\n");
         if (cancelledTotal > 0) {
            w.write("Dibatalkan   : Rp" + cancelledTotal + " (tidak dihitung)\n");
         }
         w.write("=============================================\n");

      } catch (Exception ex) {
         // Tangkap SEMUA exception agar tidak silent
         ex.printStackTrace();
         JOptionPane.showMessageDialog(frame,
               "Gagal simpan struk: " + ex.getClass().getSimpleName()
                     + ": " + ex.getMessage(),
               "Error", JOptionPane.ERROR_MESSAGE);
         return;
      }

      // Popup sukses dipindah ke luar try-catch agar hanya muncul jika tidak ada exception
      JOptionPane.showMessageDialog(frame,
            "Struk disimpan: " + path.toAbsolutePath(),
            "Sukses", JOptionPane.INFORMATION_MESSAGE);
   }

   private String safe(String s) {
      return s == null ? "" : s;
   }

   // ========== Status visual ==========

   private void applyStatusVisual() {
      if (currentStatus == null) {
         statusTitle.setText("Belum ada pesanan aktif");
         statusTitle.setBackground(new Color(230, 230, 230));
         statusDetail.setText(" ");
         simpanStrukBtn.setEnabled(historyModel.getRowCount() > 0);
         return;
      }

      String detail = currentItemsDetail == null ? "" : currentItemsDetail;
      String cat = currentCatatan == null ? "" : currentCatatan;
      statusDetail.setText("<html>Order " + currentOrderId + " | "
            + detail.replace("~", ", ")
            + (cat.isEmpty() ? "" : " | catatan: " + cat)
            + "</html>");

      String human;
      Color bg;
      switch (currentStatus) {
         case MENUNGGU_BAYAR -> {
            human = "Menunggu pembayaran di kasir";
            bg = new Color(255, 235, 156);
         }
         case DIPROSES_DAPUR -> {
            human = "Lunas - pesanan diteruskan ke dapur";
            bg = new Color(180, 220, 255);
         }
         case SEDANG_DIMASAK -> {
            human = "Sedang dimasak";
            bg = new Color(255, 200, 140);
         }
         case SIAP_DIAMBIL -> {
            human = "SIAP DIAMBIL - silakan ke counter!";
            bg = new Color(160, 240, 160);
         }
         case DIBATALKAN -> {
            human = "Dibatalkan";
            bg = new Color(255, 160, 160);
         }
         default -> {
            human = currentStatus.name();
            bg = new Color(230, 230, 230);
         }
      }
      statusTitle.setText("#" + currentNomorAntrean + " - " + human);
      statusTitle.setBackground(bg);
      statusDetail.setText("<html>Order " + currentOrderId + " | "
            + currentItemsDetail.replace("|", ", ")
            + (currentCatatan.isEmpty() ? "" : " | catatan: " + currentCatatan)
            + "</html>");

      simpanStrukBtn.setEnabled(historyModel.getRowCount() > 0);
   }

   // ========== Model riwayat ==========

   private static class OrderHistoryTableModel extends AbstractTableModel {
      private static final String[] COLS = { "No", "Order ID", "Items", "Total", "Status" };

      record HistoryRow(String orderId, int nomorAntrean, String itemsDetail,
            String catatan, long total, OrderStatus status) {
      }

      private final List<HistoryRow> rows = new ArrayList<>();

      @Override
      public int getRowCount() {
         return rows.size();
      }

      @Override
      public int getColumnCount() {
         return COLS.length;
      }

      @Override
      public String getColumnName(int c) {
         return COLS[c];
      }

      @Override
      public Object getValueAt(int row, int col) {
         HistoryRow r = rows.get(row);
         return switch (col) {
            case 0 -> r.nomorAntrean();
            case 1 -> r.orderId();
            case 2 -> r.itemsDetail().replace("|", ", ");
            case 3 -> "Rp" + r.total();
            case 4 -> r.status().name();
            default -> null;
         };
      }

      void addOrUpdate(String orderId, int nomor, String itemsDetail,
            String catatan, long total, OrderStatus status) {
         for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).orderId().equals(orderId)) {
               rows.set(i, new HistoryRow(orderId, nomor, itemsDetail, catatan, total, status));
               fireTableRowsUpdated(i, i);
               return;
            }
         }
         rows.add(new HistoryRow(orderId, nomor, itemsDetail, catatan, total, status));
         fireTableRowsInserted(rows.size() - 1, rows.size() - 1);
      }

      void updateStatus(String orderId, OrderStatus newStatus) {
         for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).orderId().equals(orderId)) {
               HistoryRow old = rows.get(i);
               rows.set(i, new HistoryRow(old.orderId(), old.nomorAntrean(),
                     old.itemsDetail(), old.catatan(), old.total(), newStatus));
               fireTableRowsUpdated(i, i);
               return;
            }
         }
      }

      List<HistoryRow> snapshot() {
         return new ArrayList<>(rows);
      }
   }

   // ========== Listener ==========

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

            // Bungkus kartu dalam wrapper agar tidak meregang di GridLayout
            JPanel wrapper = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
            wrapper.setOpaque(false);
            wrapper.add(card);
            wrapper.putClientProperty("menuId", id); // untuk referensi nanti

            catalogPanel.add(wrapper);
            catalogPanel.revalidate();
            catalogPanel.repaint();
         });
      }

      @Override
      public void onOrderCreated(String orderId, int nomor, String ident,
            String itemsSummary, String itemsDetail,
            String catatan, long total) {
         final String safeDetail = itemsDetail == null ? "" : itemsDetail;
         final String safeCatatan = catatan == null ? "" : catatan;

         SwingUtilities.invokeLater(() -> {
            try {
               currentOrderId = orderId;
               currentNomorAntrean = nomor;
               currentItemsDetail = safeDetail;
               currentCatatan = safeCatatan;
               currentTotal = total;
               currentStatus = OrderStatus.MENUNGGU_BAYAR;

               historyModel.addOrUpdate(orderId, nomor, safeDetail, safeCatatan,
                     total, OrderStatus.MENUNGGU_BAYAR);
               applyStatusVisual();
            } catch (Exception e) {
               System.err.println("[customer] Gagal proses ORDER_CREATED: " + e.getMessage());
               e.printStackTrace();
            }

            // Dialog di luar blok utama agar tidak menggagalkan update UI jika dialog error
            try {
               JOptionPane.showMessageDialog(frame,
                     "Pesanan dibuat.\nNomor antrean Anda: #" + nomor
                           + "\nSilakan bayar di kasir.",
                     "Pesanan Terkirim", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ignored) {
            }
         });
      }

      @Override
      public void onOrderSnapshot(String orderId, int nomor, String ident,
            String itemsSummary, String itemsDetail,
            String catatan, long total, String status,
            long waktuPesanEpochMs) {
         // pembeli tidak menerima snapshot, tapi tetap implementasikan no-op
      }

      @Override
      public void onOrderStatusUpdated(String orderId, String newStatus) {
         OrderStatus s = OrderStatus.fromString(newStatus);
         if (s == null)
            return;
         SwingUtilities.invokeLater(() -> {
            historyModel.updateStatus(orderId, s);
            if (orderId.equals(currentOrderId)) {
               currentStatus = s;
               applyStatusVisual();
               if (s == OrderStatus.SIAP_DIAMBIL)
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