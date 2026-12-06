package kantinqueue.common;

/**
 * DTO immutable untuk menu yang diterima client dari server.
 * Dipakai ClientConnection untuk buffer & replay saat listener dipasang.
 */
public record MenuItemData(String id, String nama, long harga,
      boolean tersedia, byte[] gambar) {

   public MenuItemData {
      if (gambar == null)
         gambar = new byte[0];
   }
}