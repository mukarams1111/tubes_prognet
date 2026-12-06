package kantinqueue.client;

import kantinqueue.client.ui.OrderTableModel;
import kantinqueue.client.ui.StockPanel;
import kantinqueue.common.OrderStatus;
import kantinqueue.common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * UI Kasir: tabel antrean, konfirmasi lunas / batalkan,
 * panel kelola stok, dan ekspor CSV harian.
 */
public class CashierUI {

   private final JFrame frame;
   private final ClientConnection conn;
   private final String identifier;

   private final OrderTableModel orderModel = new OrderTableModel();
   private final JTable orderTable = new JTable(orderModel);

   private final JButton lunasBtn = new JButton("Konfirmasi Lunas");
   private final JButton batalBtn = new JButton("Batalkan");
   private final JButton eksporBtn = new JButton("Ekspor Laporan (.csv)");
   private final JCheckBox showCancelledCb = new JCheckBox("Tampilkan yang dibatalkan");
   private final JLabel totalLabel = new JLabel("Total lunas hari ini: Rp0");

   private final StockPanel stockPanel;

   public CashierUI(ClientConnection conn, String identifier) {
      this.conn = conn;
      this.identifier = identifier;
      this.stockPanel = new StockPanel((menuId, tersedia) -> conn.send(Protocol.build(Protocol.TOGGLE_STOCK,
            menuId, String.valueOf(tersedia))));
      conn.setListener(new CashierListener());

      frame = new JFrame("KantinQueue - Kasir (" + identifier + ")");
      frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
      frame.setLayout(new BorderLayout(8, 8));

      JLabel title = new JLabel(" Kasir: " + identifier, SwingConstants.LEFT);
      title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
      JPanel top = new JPanel(new BorderLayout());
      top.setBorder(new EmptyBorder(8, 8, 0, 8));
      top.add(title, BorderLayout.WEST);

      // Tabel antrean
      orderTable.setRowHeight(26);
      orderTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      orderTable.getColumnModel().getColumn(0).setPreferredWidth(40);
      orderTable.getColumnModel().getColumn(1).setPreferredWidth(90);
      orderTable.getColumnModel().getColumn(2).setPreferredWidth(110);
      orderTable.getColumnModel().getColumn(3).setPreferredWidth(200);
      orderTable.getColumnModel().getColumn(4).setPreferredWidth(120);
      orderTable.getColumnModel().getColumn(5).setPreferredWidth(90);
      orderTable.getColumnModel().getColumn(6).setPreferredWidth(130);

      // Renderer warna per status
      orderTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
         @Override
         public Component getTableCellRendererComponent(JTable table, Object value,
               boolean isSelected, boolean hasFocus, int row, int col) {
            Component c = super.getTableCellRendererComponent(table, value,
                  isSelected, hasFocus, row, col);
            if (!isSelected) {
               OrderTableModel.OrderRow or = orderModel.getRow(row);
               if (or != null) {
                  c.setBackground(orderModel.colorFor(or.status()));
               }
            }
            return c;
         }
      });

      JScrollPane tableScroll = new JScrollPane(orderTable);
      tableScroll.setBorder(BorderFactory.createTitledBorder("Antrean Pesanan"));

      // Tombol aksi
      lunasBtn.setEnabled(false);
      batalBtn.setEnabled(false);
      JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
      actionPanel.add(lunasBtn);
      actionPanel.add(batalBtn);
      actionPanel.add(showCancelledCb);
      actionPanel.add(eksporBtn);

      orderTable.getSelectionModel().addListSelectionListener(e -> updateActionButtons());

      lunasBtn.addActionListener(e -> aksiUbahStatus(OrderStatus.DIPROSES_DAPUR, Protocol.VERIFY_PAYMENT));
      batalBtn.addActionListener(e -> aksiUbahStatus(OrderStatus.DIBATALKAN, Protocol.CANCEL_ORDER));
      eksporBtn.addActionListener(e -> eksporCsv());

      showCancelledCb.addActionListener(e -> {
         orderModel.setShowCancelled(showCancelledCb.isSelected());
         updateActionButtons();
      });

      // Total label
      totalLabel.setFont(totalLabel.getFont().deriveFont(Font.BOLD, 14f));
      totalLabel.setBorder(new EmptyBorder(4, 12, 4, 12));

      JPanel south = new JPanel(new BorderLayout());
      south.add(actionPanel, BorderLayout.NORTH);
      south.add(totalLabel, BorderLayout.SOUTH);

      // Layout utama: tabel di tengah, stok di kanan
      JPanel center = new JPanel(new BorderLayout(8, 8));
      center.add(tableScroll, BorderLayout.CENTER);
      center.add(south, BorderLayout.SOUTH);

      JScrollPane stockScroll = new JScrollPane(stockPanel);
      stockScroll.setPreferredSize(new Dimension(240, 0));

      JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, center, stockScroll);
      split.setResizeWeight(0.8);

      frame.add(top, BorderLayout.NORTH);
      frame.add(split, BorderLayout.CENTER);

      frame.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            conn.close();
         }
      });

      frame.setSize(1200, 700);
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);

      refreshTotalLabel();
   }

   // ========== Aksi ==========

   private void updateActionButtons() {
      int row = orderTable.getSelectedRow();
      OrderTableModel.OrderRow or = row >= 0 ? orderModel.getRow(row) : null;
      boolean bisaAksi = or != null && or.status() == OrderStatus.MENUNGGU_BAYAR;
      lunasBtn.setEnabled(bisaAksi);
      batalBtn.setEnabled(bisaAksi);
   }

   private void aksiUbahStatus(OrderStatus target, String header) {
      int row = orderTable.getSelectedRow();
      if (row < 0)
         return;
      OrderTableModel.OrderRow or = orderModel.getRow(row);
      if (or == null)
         return;

      String confirmMsg = target == OrderStatus.DIPROSES_DAPUR
            ? "Konfirmasi pembayaran pesanan " + or.orderId() + "?"
            : "Batalkan pesanan " + or.orderId() + "?";
      int ok = JOptionPane.showConfirmDialog(frame, confirmMsg, "Konfirmasi",
            JOptionPane.YES_NO_OPTION);
      if (ok != JOptionPane.YES_OPTION)
         return;

      conn.send(Protocol.build(header, or.orderId()));
      lunasBtn.setEnabled(false);
      batalBtn.setEnabled(false);
   }

   private void eksporCsv() {
      var rows = orderModel.snapshotRows();
      if (rows.isEmpty()) {
         JOptionPane.showMessageDialog(frame, "Belum ada pesanan untuk diekspor.",
               "Info", JOptionPane.INFORMATION_MESSAGE);
         return;
      }

      String date = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
      Path path = Path.of("rekap_penjualan.csv");

      try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(
            new FileOutputStream(path.toFile()), StandardCharsets.UTF_8))) {

         // Header
         w.write("tanggal,orderId,nomorAntrean,pembeli,items,catatan,total,status");
         w.newLine();

         for (OrderTableModel.OrderRow r : rows) {
            // Hanya ekspor pesanan yang lunas (DIPROSES_DAPUR ke atas)
            if (r.status() == OrderStatus.MENUNGGU_BAYAR
                  || r.status() == OrderStatus.DIBATALKAN)
               continue;

            w.write(csvEscape(date));
            w.write(",");
            w.write(csvEscape(r.orderId()));
            w.write(",");
            w.write(String.valueOf(r.nomorAntrean()));
            w.write(",");
            w.write(csvEscape(r.identifier()));
            w.write(",");
            w.write(csvEscape(r.itemsSummary()));
            w.write(",");
            w.write(csvEscape(r.catatan()));
            w.write(",");
            w.write(String.valueOf(r.total()));
            w.write(",");
            w.write(r.status().name());
            w.newLine();
         }
         JOptionPane.showMessageDialog(frame,
               "Laporan diekspor: " + path.toAbsolutePath(),
               "Sukses", JOptionPane.INFORMATION_MESSAGE);
      } catch (IOException ex) {
         JOptionPane.showMessageDialog(frame,
               "Gagal ekspor: " + ex.getMessage(),
               "Error", JOptionPane.ERROR_MESSAGE);
      }
   }

   private String csvEscape(String s) {
      if (s == null)
         return "";
      if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
         return "\"" + s.replace("\"", "\"\"") + "\"";
      }
      return s;
   }

   private void refreshTotalLabel() {
      totalLabel.setText("Total lunas hari ini: Rp" + orderModel.totalLunas());
   }

   // ========== Listener ==========

   private class CashierListener implements MessageListener {

      @Override
      public void onMenuData(String id, String nama, long harga, boolean tersedia, byte[] gambar) {
         SwingUtilities.invokeLater(() -> {
            stockPanel.addMenu(id, nama, tersedia);
            orderModel.addMenuName(id, nama); // ← BARU
         });
      }

      @Override
      public void onOrderCreated(String orderId, int nomorAntrean, String ident,
            String itemsSummary, String catatan, long total) {
         SwingUtilities.invokeLater(() -> {
            orderModel.addOrUpdate(orderId, nomorAntrean, ident, itemsSummary,
                  catatan, total, OrderStatus.MENUNGGU_BAYAR);
            refreshTotalLabel();
         });
      }

      @Override
      public void onOrderSnapshot(String orderId, int nomorAntrean, String ident,
            String itemsSummary, String catatan, long total,
            String status) {
         OrderStatus s = OrderStatus.fromString(status);
         if (s == null)
            s = OrderStatus.MENUNGGU_BAYAR;
         final OrderStatus fs = s;
         SwingUtilities.invokeLater(() -> {
            orderModel.addOrUpdate(orderId, nomorAntrean, ident, itemsSummary,
                  catatan, total, fs);
            refreshTotalLabel();
         });
      }

      @Override
      public void onOrderStatusUpdated(String orderId, String newStatus) {
         OrderStatus s = OrderStatus.fromString(newStatus);
         if (s == null)
            return;
         SwingUtilities.invokeLater(() -> {
            orderModel.updateStatus(orderId, s);
            refreshTotalLabel();
            updateActionButtons();
         });
      }

      @Override
      public void onStockUpdated(String menuId, boolean tersedia) {
         SwingUtilities.invokeLater(() -> stockPanel.updateStock(menuId, tersedia));
      }

      @Override
      public void onDisconnected(String reason) {
         SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(frame,
                  "Koneksi terputus: " + reason, "Error",
                  JOptionPane.ERROR_MESSAGE);
            lunasBtn.setEnabled(false);
            batalBtn.setEnabled(false);
         });
      }

   }
}