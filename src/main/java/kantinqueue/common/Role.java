package kantinqueue.common;

/**
 * Peran pengguna dalam sistem KantinQueue.
 */
public enum Role {
   PEMBELI,
   KASIR,
   DAPUR;

   /** Parse dari string header protokol; default null jika tidak dikenal. */
   public static Role fromString(String s) {
      if (s == null)
         return null;
      try {
         return Role.valueOf(s.trim().toUpperCase());
      } catch (IllegalArgumentException e) {
         return null;
      }
   }
}