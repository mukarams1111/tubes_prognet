package kantinqueue.common;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Model pesanan. items disimpan sebagai Map<menuId, qty> dengan urutan insert.
 */
public class Order {
   private final String id;
   private final int nomorAntrean;
   private final String identifier; // Meja-05 / nama pembeli
   private final Map<String, Integer> items; // menuId -> qty
   private final String catatan;
   private final long totalHarga;
   private final Instant waktuPesan;

   private volatile OrderStatus status;

   public Order(String id, int nomorAntrean, String identifier,
         Map<String, Integer> items, String catatan, long totalHarga) {
      this.id = Objects.requireNonNull(id);
      this.nomorAntrean = nomorAntrean;
      this.identifier = Objects.requireNonNull(identifier);
      this.items = new LinkedHashMap<>(items);
      this.catatan = catatan == null ? "" : catatan;
      this.totalHarga = totalHarga;
      this.waktuPesan = Instant.now();
      this.status = OrderStatus.MENUNGGU_BAYAR;
   }

   public String getId() {
      return id;
   }

   public int getNomorAntrean() {
      return nomorAntrean;
   }

   public String getIdentifier() {
      return identifier;
   }

   public Map<String, Integer> getItems() {
      return Collections.unmodifiableMap(items);
   }

   public String getCatatan() {
      return catatan;
   }

   public long getTotalHarga() {
      return totalHarga;
   }

   public Instant getWaktuPesan() {
      return waktuPesan;
   }

   public OrderStatus getStatus() {
      return status;
   }

   /** Transisi status dengan validasi state machine. Return true jika berhasil. */
   public synchronized boolean updateStatus(OrderStatus target) {
      if (status.canTransitionTo(target)) {
         status = target;
         return true;
      }
      return false;
   }

   /** Ringkasan item untuk protokol, mis. "M01x2,M03x1". */
   public String getItemsSummary() {
      StringBuilder sb = new StringBuilder();
      boolean first = true;
      for (Map.Entry<String, Integer> e : items.entrySet()) {
         if (!first)
            sb.append(',');
         sb.append(e.getKey()).append('x').append(e.getValue());
         first = false;
      }
      return sb.toString();
   }

   @Override
   public String toString() {
      return "#" + nomorAntrean + " [" + status + "] " + identifier + " = Rp" + totalHarga;
   }
}