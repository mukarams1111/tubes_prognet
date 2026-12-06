package kantinqueue.client.ui;

import kantinqueue.common.OrderStatus;

import javax.swing.table.AbstractTableModel;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class OrderTableModel extends AbstractTableModel {

   private static final String[] COLUMNS = {
         "No", "Order ID", "Pembeli", "Items", "Catatan", "Total", "Status"
   };

   public record OrderRow(String orderId, int nomorAntrean, String identifier,
         String itemsSummary, String itemsDetail,
         String catatan, long total, OrderStatus status) {
   }

   private final List<OrderRow> rows = new ArrayList<>();
   private boolean showCancelled = false;

   @Override
   public int getRowCount() {
      if (showCancelled)
         return rows.size();
      return (int) rows.stream()
            .filter(r -> r.status() != OrderStatus.DIBATALKAN).count();
   }

   @Override
   public int getColumnCount() {
      return COLUMNS.length;
   }

   @Override
   public String getColumnName(int c) {
      return COLUMNS[c];
   }

   @Override
   public Object getValueAt(int row, int col) {
      OrderRow r = visibleRow(row);
      if (r == null)
         return null;
      return switch (col) {
         case 0 -> r.nomorAntrean();
         case 1 -> r.orderId();
         case 2 -> r.identifier();
         case 3 -> r.itemsDetail().replace("|", ", ");
         case 4 -> r.catatan().isEmpty() ? "-" : r.catatan();
         case 5 -> "Rp" + r.total();
         case 6 -> r.status().name();
         default -> null;
      };
   }

   @Override
   public boolean isCellEditable(int row, int col) {
      return false;
   }

   private OrderRow visibleRow(int viewRow) {
      if (showCancelled) {
         return (viewRow >= 0 && viewRow < rows.size()) ? rows.get(viewRow) : null;
      }
      int count = 0;
      for (OrderRow r : rows) {
         if (r.status() == OrderStatus.DIBATALKAN)
            continue;
         if (count == viewRow)
            return r;
         count++;
      }
      return null;
   }

   public OrderRow getRow(int viewRow) {
      return visibleRow(viewRow);
   }

   public Color colorFor(OrderStatus s) {
      if (s == null)
         return Color.WHITE;
      return switch (s) {
         case MENUNGGU_BAYAR -> new Color(255, 235, 156);
         case DIPROSES_DAPUR -> new Color(180, 220, 255);
         case SEDANG_DIMASAK -> new Color(255, 200, 140);
         case SIAP_DIAMBIL -> new Color(160, 240, 160);
         case DIBATALKAN -> new Color(255, 160, 160);
      };
   }

   public void addOrUpdate(String orderId, int nomorAntrean, String identifier,
         String itemsSummary, String itemsDetail,
         String catatan, long total, OrderStatus status) {
      for (int i = 0; i < rows.size(); i++) {
         if (rows.get(i).orderId().equals(orderId)) {
            rows.set(i, new OrderRow(orderId, nomorAntrean, identifier,
                  itemsSummary, itemsDetail, catatan, total, status));
            fireTableDataChanged();
            return;
         }
      }
      rows.add(new OrderRow(orderId, nomorAntrean, identifier,
            itemsSummary, itemsDetail, catatan, total, status));
      rows.sort((a, b) -> Integer.compare(a.nomorAntrean(), b.nomorAntrean()));
      fireTableDataChanged();
   }

   public void updateStatus(String orderId, OrderStatus newStatus) {
      for (int i = 0; i < rows.size(); i++) {
         if (rows.get(i).orderId().equals(orderId)) {
            OrderRow old = rows.get(i);
            rows.set(i, new OrderRow(old.orderId(), old.nomorAntrean(),
                  old.identifier(), old.itemsSummary(), old.itemsDetail(),
                  old.catatan(), old.total(), newStatus));
            fireTableDataChanged();
            return;
         }
      }
   }

   public void clear() {
      int n = rows.size();
      if (n > 0) {
         rows.clear();
         fireTableRowsDeleted(0, n - 1);
      }
   }

   public void setShowCancelled(boolean show) {
      this.showCancelled = show;
      fireTableDataChanged();
   }

   public boolean isShowCancelled() {
      return showCancelled;
   }

   public long totalLunas() {
      return rows.stream()
            .filter(r -> r.status() == OrderStatus.DIPROSES_DAPUR
                  || r.status() == OrderStatus.SEDANG_DIMASAK
                  || r.status() == OrderStatus.SIAP_DIAMBIL)
            .mapToLong(OrderRow::total)
            .sum();
   }

   public List<OrderRow> snapshotRows() {
      return new ArrayList<>(rows);
   }
}