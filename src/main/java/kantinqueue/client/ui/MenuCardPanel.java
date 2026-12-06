package kantinqueue.client.ui;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Kartu menu individual: gambar, nama, harga, spinner qty, tombol Tambah.
 * Kartu bisa dinonaktifkan saat stok habis.
 */
public class MenuCardPanel extends JPanel {

   private static final int ICON_W = 120;
   private static final int ICON_H = 90;

   private final String menuId;
   private final String nama;
   private final long harga;

   private final JSpinner qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
   private final JButton addBtn = new JButton("Tambah");
   private final JLabel statusLabel = new JLabel(" ");

   private boolean tersedia;

   public MenuCardPanel(String menuId, String nama, long harga, boolean tersedia,
         byte[] gambar, java.util.function.BiConsumer<String, Integer> onAdd) {
      this.menuId = menuId;
      this.nama = nama;
      this.harga = harga;
      this.tersedia = tersedia;

      setLayout(new BorderLayout(6, 6));
      setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(220, 220, 220)),
            new EmptyBorder(8, 8, 8, 8)));
      setPreferredSize(new Dimension(220, 230));

      // Ikon / placeholder
      JLabel icon = new JLabel();
      icon.setHorizontalAlignment(SwingConstants.CENTER);
      icon.setPreferredSize(new Dimension(ICON_W, ICON_H));
      if (gambar != null && gambar.length > 0) {
         try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(gambar));
            if (img != null) {
               Image scaled = img.getScaledInstance(ICON_W, ICON_H, Image.SCALE_SMOOTH);
               icon.setIcon(new ImageIcon(scaled));
            }
         } catch (IOException ignored) {
            icon.setText("[gambar rusak]");
         }
      }
      if (icon.getIcon() == null) {
         icon.setText("[no image]");
         icon.setOpaque(true);
         icon.setBackground(new Color(245, 245, 245));
      }

      // Info teks
      JPanel info = new JPanel();
      info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
      JLabel namaLbl = new JLabel(nama);
      namaLbl.setFont(namaLbl.getFont().deriveFont(Font.BOLD, 14f));
      JLabel hargaLbl = new JLabel("Rp" + harga);
      hargaLbl.setForeground(new Color(0, 102, 51));
      statusLabel.setFont(statusLabel.getFont().deriveFont(Font.PLAIN, 11f));
      info.add(namaLbl);
      info.add(hargaLbl);
      info.add(statusLabel);

      // Kontrol: qty + tombol
      JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
      qtySpinner.setPreferredSize(new Dimension(60, 26));
      controls.add(new JLabel("Qty:"));
      controls.add(qtySpinner);
      controls.add(addBtn);

      add(icon, BorderLayout.NORTH);
      add(info, BorderLayout.CENTER);
      add(controls, BorderLayout.SOUTH);

      addBtn.addActionListener(e -> {
         int qty = (Integer) qtySpinner.getValue();
         onAdd.accept(menuId, qty);
      });

      applyAvailability();
   }

   public String getMenuId() {
      return menuId;
   }

   /** Update status stok; nonaktifkan kontrol jika habis. */
   public void setTersedia(boolean tersedia) {
      this.tersedia = tersedia;
      applyAvailability();
   }

   private void applyAvailability() {
      addBtn.setEnabled(tersedia);
      qtySpinner.setEnabled(tersedia);
      if (tersedia) {
         statusLabel.setText("Tersedia");
         statusLabel.setForeground(new Color(0, 128, 0));
      } else {
         statusLabel.setText("Habis");
         statusLabel.setForeground(Color.RED);
      }
   }
}