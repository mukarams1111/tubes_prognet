package kantinqueue.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Codec untuk field itemsEncoded pada protokol CREATE_ORDER.
 * Format: "id1:qty1,id2:qty2", contoh "M01:2,M03:1".
 */
public final class ItemCodec {

   private ItemCodec() {
   }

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

   public static Map<String, Integer> decode(String encoded) {
      Map<String, Integer> result = new LinkedHashMap<>();
      if (encoded == null || encoded.isBlank())
         return result;
      for (String pair : encoded.split(",")) {
         int idx = pair.indexOf(':');
         if (idx <= 0)
            continue;
         String id = pair.substring(0, idx).trim();
         String qtyStr = pair.substring(idx + 1).trim();
         if (id.isEmpty())
            continue;
         try {
            int qty = Integer.parseInt(qtyStr);
            if (qty > 0)
               result.merge(id, qty, Integer::sum);
         } catch (NumberFormatException ignored) {
            // skip pair rusak
         }
      }
      return result;
   }
}