package kantinqueue.client.ui;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Kartu menu individual. Gambar di-scale di background thread agar EDT
 * tidak terblokir; placeholder ditampilkan instan sebelum gambar siap.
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
   private final JLabel iconLabel = new JLabel("[memuat...]", SwingConstants.CENTER);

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
      setMinimumSize(new Dimension(220, 230));
      setMaximumSize(new Dimension(220, 230));

      // Icon placeholder instan — tampil segera tanpa menunggu decode
      iconLabel.setPreferredSize(new Dimension(ICON_W, ICON_H));
      iconLabel.setOpaque(true);
      iconLabel.setBackground(new Color(245, 245, 245));
      iconLabel.setForeground(new Color(150, 150, 150));
      iconLabel.setFont(iconLabel.getFont().deriveFont(Font.ITALIC, 11f));

      // Decode + scale di background thread
      loadImageAsync(gambar);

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

      // Kontrol
      JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
      qtySpinner.setPreferredSize(new Dimension(60, 26));
      controls.add(new JLabel("Qty:"));
      controls.add(qtySpinner);
      controls.add(addBtn);

      add(iconLabel, BorderLayout.NORTH);
      add(info, BorderLayout.CENTER);
      add(controls, BorderLayout.SOUTH);

      addBtn.addActionListener(e -> {
         int qty = (Integer) qtySpinner.getValue();
         onAdd.accept(menuId, qty);
      });

      applyAvailability();
   }

   /**
    * Decode + scale di background thread. Placeholder tetap tampil sampai
    * gambar siap, lalu di-set via SwingUtilities.invokeLater.
    */
   private void loadImageAsync(byte[] gambar) {
      if (gambar == null || gambar.length == 0) {
         iconLabel.setText("[no image]");
         return;
      }
      new Thread(() -> {
         ImageIcon icon = scaleToIcon(gambar);
         SwingUtilities.invokeLater(() -> {
            if (icon != null) {
               iconLabel.setIcon(icon);
               iconLabel.setText(null);
               iconLabel.setOpaque(false);
            } else {
               iconLabel.setText("[no image]");
            }
         });
      }, "menu-image-loader-" + menuId).start();
   }

   /**
    * Scale gambar di thread background. Menggunakan SCALE_AREA_AVERAGING
    * yang jauh lebih cepat dari SCALE_SMOOTH untuk downscale.
    * Return null jika decode gagal.
    */
   private static ImageIcon scaleToIcon(byte[] bytes) {
      try {
         BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
         if (img == null)
            return null;
         BufferedImage scaled = new BufferedImage(ICON_W, ICON_H, BufferedImage.TYPE_INT_ARGB);
         Graphics2D g = scaled.createGraphics();
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
               RenderingHints.VALUE_INTERPOLATION_BILINEAR);
         g.setRenderingHint(RenderingHints.KEY_RENDERING,
               RenderingHints.VALUE_RENDER_QUALITY);
         g.drawImage(img, 0, 0, ICON_W, ICON_H, null);
         g.dispose();
         return new ImageIcon(scaled);
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   public String getMenuId() {
      return menuId;
   }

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