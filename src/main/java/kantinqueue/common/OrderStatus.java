package kantinqueue.common;

import java.util.Map;
import java.util.Set;

/**
 * Status pesanan dengan state machine satu arah.
 * Transisi valid:
 *   MENUNGGU_BAYAR -> DIPROSES_DAPUR
 *   MENUNGGU_BAYAR -> DIBATALKAN
 *   DIPROSES_DAPUR -> SEDANG_DIMASAK
 *   SEDANG_DIMASAK -> SIAP_DIAMBIL
 */
public enum OrderStatus {
   MENUNGGU_BAYAR,
   DIPROSES_DAPUR,
   SEDANG_DIMASAK,
   SIAP_DIAMBIL,
   DIBATALKAN;

   private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
         MENUNGGU_BAYAR, Set.of(DIPROSES_DAPUR, DIBATALKAN),
         DIPROSES_DAPUR, Set.of(SEDANG_DIMASAK),
         SEDANG_DIMASAK, Set.of(SIAP_DIAMBIL),
         SIAP_DIAMBIL, Set.of(),
         DIBATALKAN, Set.of());

   /** Cek apakah transisi dari status ini ke target diizinkan. */
   public boolean canTransitionTo(OrderStatus target) {
      if (target == null)
         return false;
      return ALLOWED.getOrDefault(this, Set.of()).contains(target);
   }

   public boolean isTerminal() {
      return this == SIAP_DIAMBIL || this == DIBATALKAN;
   }

   public static OrderStatus fromString(String s) {
      if (s == null)
         return null;
      try {
         return OrderStatus.valueOf(s.trim().toUpperCase());
      } catch (IllegalArgumentException e) {
         return null;
      }
   }
}