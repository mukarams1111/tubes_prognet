package kantinqueue.client.ui;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

public class CartTableModel extends AbstractTableModel {

   private static final String[] COLUMNS = { "Menu", "Harga", "Qty", "Catatan", "Subtotal" };

   public record CartItem(String menuId, String nama, long harga, int qty, String catatan) {
      public long subtotal() {
         return harga * qty;
      }
   }

   private final List<CartItem> items = new ArrayList<>();

   @Override
   public int getRowCount() {
      return items.size();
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
      CartItem it = items.get(row);
      return switch (col) {
         case 0 -> it.nama();
         case 1 -> "Rp" + it.harga();
         case 2 -> it.qty();
         case 3 -> it.catatan();
         case 4 -> "Rp" + it.subtotal();
         default -> null;
      };
   }

   @Override
   public boolean isCellEditable(int row, int col) {
      return col == 3; // kolom catatan bisa diedit langsung
   }

   @Override
   public void setValueAt(Object value, int row, int col) {
      if (col != 3)
         return;
      CartItem old = items.get(row);
      items.set(row, new CartItem(old.menuId(), old.nama(), old.harga(),
            old.qty(), value == null ? "" : value.toString()));
      fireTableCellUpdated(row, col);
   }

   public void addOrIncrement(String menuId, String nama, long harga, int qty, String catatan) {
      if (qty <= 0)
         return;
      for (int i = 0; i < items.size(); i++) {
         CartItem it = items.get(i);
         if (it.menuId().equals(menuId)) {
            int newQty = it.qty() + qty;
            String newCatatan = catatan.isEmpty() ? it.catatan() : catatan;
            items.set(i, new CartItem(menuId, nama, harga, newQty, newCatatan));
            fireTableRowsUpdated(i, i);
            return;
         }
      }
      items.add(new CartItem(menuId, nama, harga, qty, catatan == null ? "" : catatan));
      fireTableRowsInserted(items.size() - 1, items.size() - 1);
   }

   public void removeRow(int row) {
      if (row < 0 || row >= items.size())
         return;
      items.remove(row);
      fireTableRowsDeleted(row, row);
   }

   public void clear() {
      int n = items.size();
      if (n > 0) {
         items.clear();
         fireTableRowsDeleted(0, n - 1);
      }
   }

   public List<CartItem> snapshot() {
      return new ArrayList<>(items);
   }

   public long totalHarga() {
      return items.stream().mapToLong(CartItem::subtotal).sum();
   }

   public boolean isEmpty() {
      return items.isEmpty();
   }
}