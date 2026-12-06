package kantinqueue.common;

/**
 * Konstanta header perintah protokol KantinQueue dan utilitas framing.
 *
 * Aturan framing (lihat SPEC.md §5):
 *  - Setiap frame diawali writeUTF(header)
 *  - Delimiter field: '|'
 *  - Untuk MENU_DATA (biner): setelah writeUTF, tulis writeInt(len) + write(bytes)
 */
public final class Protocol {

   private Protocol() {
      /* utility class */ }

   // ==== Client -> Server ====
   public static final String REGISTER = "REGISTER";
   public static final String CREATE_ORDER = "CREATE_ORDER";
   public static final String VERIFY_PAYMENT = "VERIFY_PAYMENT";
   public static final String CANCEL_ORDER = "CANCEL_ORDER";
   public static final String UPDATE_COOK_STATUS = "UPDATE_COOK_STATUS";
   public static final String TOGGLE_STOCK = "TOGGLE_STOCK";

   // ==== Server -> Client ====
   public static final String MENU_DATA = "MENU_DATA";
   public static final String MENU_DATA_END = "MENU_DATA_END";
   public static final String ORDER_SNAPSHOT = "ORDER_SNAPSHOT";
   public static final String ORDER_CREATED = "ORDER_CREATED";
   public static final String ORDER_STATUS_UPDATED = "ORDER_STATUS_UPDATED";
   public static final String STOCK_UPDATED = "STOCK_UPDATED";

   /** Delimiter antar-field pada header teks. */
   public static final String DELIM = "|";

   /** Port default server. */
   public static final int DEFAULT_PORT = 5555;

   /** Bersihkan input pengguna dari delimiter agar framing tidak rusak. */
   public static String sanitize(String s) {
      if (s == null)
         return "";
      return s.replace(DELIM, " ") // '|' -> spasi (lebih natural dari '/')
            .replace("\r", " ")
            .replace("\n", " ")
            .replaceAll("\\s+", " ") // collapse multiple spaces
            .trim();
   }

   /**
    * Bangun header dari komponen. Komponen null diperlakukan sebagai string kosong.
    * Contoh: build(ORDER_STATUS_UPDATED, "ORD-1", "SIAP_DIAMBIL")
    *         -> "ORDER_STATUS_UPDATED|ORD-1|SIAP_DIAMBIL"
    */
   public static String build(String command, String... parts) {
      StringBuilder sb = new StringBuilder(command);
      for (String p : parts) {
         sb.append(DELIM).append(p == null ? "" : p);
      }
      return sb.toString();
   }

   /** Pecah header menjadi array field. Field pertama = command. */
   public static String[] split(String header) {
      if (header == null)
         return new String[0];
      return header.split("\\|", -1);
   }

   /**
   * Parse long aman; return defaultValue jika string null, kosong, atau bukan angka.
   * Dipakai client untuk dispatch agar header korup tidak melempar exception
   * yang menjatuhkan listener thread.
   */
   public static long parseLongSafe(String s, long defaultValue) {
      if (s == null || s.isBlank())
         return defaultValue;
      try {
         return Long.parseLong(s.trim());
      } catch (NumberFormatException e) {
         return defaultValue;
      }
   }

   public static int parseIntSafe(String s, int defaultValue) {
      if (s == null || s.isBlank())
         return defaultValue;
      try {
         return Integer.parseInt(s.trim());
      } catch (NumberFormatException e) {
         return defaultValue;
      }
   }

   public static boolean parseBooleanSafe(String s, boolean defaultValue) {
      if (s == null)
         return defaultValue;
      String t = s.trim().toLowerCase();
      if (t.equals("true"))
         return true;
      if (t.equals("false"))
         return false;
      return defaultValue;
   }
}