package kantinqueue.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Codec untuk field itemsEncoded pada protokol CREATE_ORDER.
 *
 * Format baru (mendukung catatan per item):
 *   "menuId:qty[:catatan],menuId:qty[:catatan],..."
 * Contoh:
 *   "M01:2:pedas,M04:1:tanpa es"
 *   "M02:1"                      (tanpa catatan)
 *
 * Catatan per item disanitasi: ':' -> ';', ',' -> ';', '|' -> '/'
 * agar tidak merusak framing.
 *
 * Backward-compatible: format lama "menuId:qty" tetap valid.
 */
public final class ItemCodec {

   private ItemCodec() {
   }

   /** Representasi lengkap satu item: id, qty, catatan. */
   public record ItemEntry(String menuId, int qty, String catatan) {
      public ItemEntry {
         if (catatan == null)
            catatan = "";
      }
   }

   /**
    * Encode Map<menuId, qty> tanpa catatan (kompatibilitas).
    */
   public static String encode(Map<String, Integer> items) {
      StringBuilder sb = new StringBuilder();
      boolean first = true;
      for (Map.Entry<String, Integer> e : items.entrySet()) {
         if (e.getValue() == null || e.getValue() <= 0)
            continue;
         if (!first)
            sb.append(',');
         sb.append(e.getKey()).append(':').append(e.getValue());
         first = false;
      }
      return sb.toString();
   }

   /**
    * Encode list ItemEntry dengan catatan per item.
    */
   public static String encodeDetailed(Iterable<ItemEntry> entries) {
      StringBuilder sb = new StringBuilder();
      boolean first = true;
      for (ItemEntry e : entries) {
         if (e.qty() <= 0)
            continue;
         if (!first)
            sb.append(',');
         sb.append(e.menuId()).append(':').append(e.qty());
         if (!e.catatan().isEmpty()) {
            sb.append(':').append(sanitizeNote(e.catatan()));
         }
         first = false;
      }
      return sb.toString();
   }

   /**
    * Decode ke Map<menuId, qty> (tanpa catatan). Backward-compatible.
    */
   public static Map<String, Integer> decode(String encoded) {
      Map<String, Integer> result = new LinkedHashMap<>();
      for (ItemEntry e : decodeDetailed(encoded)) {
         result.merge(e.menuId(), e.qty(), Integer::sum);
      }
      return result;
   }

   /**
    * Decode ke List<ItemEntry> dengan catatan per item.
    */
   public static java.util.List<ItemEntry> decodeDetailed(String encoded) {
      java.util.List<ItemEntry> result = new java.util.ArrayList<>();
      if (encoded == null || encoded.isBlank())
         return result;
      for (String part : encoded.split(",")) {
         String[] fields = part.split(":", 3);
         if (fields.length < 2)
            continue;
         String id = fields[0].trim();
         if (id.isEmpty())
            continue;
         int qty;
         try {
            qty = Integer.parseInt(fields[1].trim());
         } catch (NumberFormatException ignored) {
            continue;
         }
         if (qty <= 0)
            continue;
         String catatan = fields.length >= 3 ? fields[2].trim() : "";
         result.add(new ItemEntry(id, qty, catatan));
      }
      return result;
   }

   /**
    * Sanitasi catatan user agar tidak merusak framing di level mana pun:
    *  - ':' dan ',' adalah separator di itemsEncoded
    *  - '|' adalah delimiter protokol
    *  - '~' adalah separator itemsDetail
    *  - '\r' dan '\n' merusak baris log/struk
    *
    * Semua diganti karakter pengganti yang aman agar makna catatan tetap
    * terbaca semirip mungkin.
    */
   private static String sanitizeNote(String s) {
      return s.replace(":", ";")
            .replace(",", ";")
            .replace("|", "/")
            .replace("~", "-")
            .replace("\r", " ")
            .replace("\n", " ")
            .trim();
   }
}