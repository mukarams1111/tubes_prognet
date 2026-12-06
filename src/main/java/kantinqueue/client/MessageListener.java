package kantinqueue.client;

/**
 * Callback untuk pesan yang diterima dari server.
 * Semua method dipanggil dari background listener thread.
 *
 * Implementasi UI WAJIB membungkus pembaruan komponen Swing di dalam
 * SwingUtilities.invokeLater(...) agar thread-safe.
 */
public interface MessageListener {

      /** Menerima satu item menu beserta byte gambar (bisa kosong jika tidak tersedia). */
      default void onMenuData(String id, String nama, long harga, boolean tersedia, byte[] gambar) {
      }

      /**
      * Snapshot pesanan saat client baru connect sebagai Kasir/Dapur.
      * Sama formatnya dengan onOrderCreated tapi menyertakan status aktual.
      */
      default void onOrderSnapshot(String orderId, int nomorAntrean, String identifier,
                  String itemsSummary, String itemsDetail,
                  String catatan, long total, String status,
                  long waktuPesanEpochMs) {
      }

      /** Semua menu selesai dikirim server. UI bisa menampilkan tombol aksi. */
      default void onMenuDataEnd() {
      }

      /** Pesanan baru dibuat (dikirim ke Kasir & Pembeli pemilik). */
      default void onOrderCreated(String orderId, int nomorAntrean, String identifier,
                  String itemsSummary, String itemsDetail,
                  String catatan, long total) {
      }

      /** Status pesanan berubah. */
      default void onOrderStatusUpdated(String orderId, String newStatus) {
      }

      /** Stok menu berubah. */
      default void onStockUpdated(String menuId, boolean tersedia) {
      }

      /** Koneksi terputus atau error. */
      default void onDisconnected(String reason) {
      }

      /** Pesan lain yang belum ditangani (default: log ke konsol). */
      default void onUnknownMessage(String header) {
            System.err.println("[client] Pesan tidak ditangani: " + header);
      }
}