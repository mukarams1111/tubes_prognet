package kantinqueue.client.ui;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Panel kelola stok: satu JCheckBox per menu.
 * Aksi toggle memanggil callback onToggle(menuId, tersedia).
 */
public class StockPanel extends JPanel {

   private final Map<String, JCheckBox> boxes = new HashMap<>();
   private final BiConsumer<String, Boolean> onToggle;

   public StockPanel(BiConsumer<String, Boolean> onToggle) {
      this.onToggle = onToggle;
      setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
      setBorder(BorderFactory.createTitledBorder("Kelola Stok Menu"));
   }

   /** Tambah checkbox untuk menu baru. */
   public void addMenu(String menuId, String nama, boolean tersedia) {
      if (boxes.containsKey(menuId)) {
         boxes.get(menuId).setSelected(tersedia);
         return;
      }
      JCheckBox cb = new JCheckBox(nama + " (" + menuId + ")", tersedia);
      cb.addActionListener(e -> {
         boolean nowTersedia = cb.isSelected();
         onToggle.accept(menuId, nowTersedia);
      });
      boxes.put(menuId, cb);
      add(cb);
      revalidate();
      repaint();
   }

   /** Sinkron dari broadcast STOCK_UPDATED. */
   public void updateStock(String menuId, boolean tersedia) {
      JCheckBox cb = boxes.get(menuId);
      if (cb == null)
         return;
      // Hindari event loop: setSelected memicu ActionListener
      // Solusi: hapus semua listener dulu, set, lalu pasang ulang
      var listeners = cb.getActionListeners();
      for (var l : listeners)
         cb.removeActionListener(l);
      cb.setSelected(tersedia);
      for (var l : listeners)
         cb.addActionListener(l);
   }
}