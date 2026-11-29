package kantinqueue.common;

import java.util.Objects;

/**
 * Model item menu. Immutable kecuali stokTersedia yang boleh diubah via setter.
 */
public class MenuItem {
   private final String id;
   private final String nama;
   private final long harga; // rupiah
   private final String namaFileGambar;
   private volatile boolean stokTersedia;

   public MenuItem(String id, String nama, long harga, String namaFileGambar, boolean stokTersedia) {
      this.id = Objects.requireNonNull(id);
      this.nama = Objects.requireNonNull(nama);
      this.harga = harga;
      this.namaFileGambar = namaFileGambar;
      this.stokTersedia = stokTersedia;
   }

   public String getId() {
      return id;
   }

   public String getNama() {
      return nama;
   }

   public long getHarga() {
      return harga;
   }

   public String getNamaFileGambar() {
      return namaFileGambar;
   }

   public boolean isStokTersedia() {
      return stokTersedia;
   }

   public void setStokTersedia(boolean v) {
      this.stokTersedia = v;
   }

   /** Format header MENU_DATA (tanpa payload biner). */
   public String toMenuHeader() {
      return Protocol.build(Protocol.MENU_DATA,
            id, Protocol.sanitize(nama),
            String.valueOf(harga),
            String.valueOf(stokTersedia));
   }

   @Override
   public String toString() {
      return nama + " (Rp" + harga + ")";
   }
}