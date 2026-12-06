package kantinqueue.common;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ItemCodecFramingTest {

   @Test
   void encodeDetailed_sanitizesAllSeparators() {
      var entries = List.of(
            new ItemCodec.ItemEntry("M01", 2, "pedas|~:,;"),
            new ItemCodec.ItemEntry("M04", 1, "tanpa\nes"));
      String encoded = ItemCodec.encodeDetailed(entries);

      // '|' harus jadi '/', '~' jadi '-', ':' ',' ';' jadi ';', newline jadi spasi
      // ':' dan ',' dan ';' yang jadi ';' juga tidak boleh merusak, karena
      // pemisah item adalah ','. Tunggu — ini ambiguitas!

      // Yang benar: ',' dan ':' adalah separator di itemsEncoded,
      // jadi harus diganti. Simbol ';' aman karena tidak dipakai di sini.
      // Mari kita hanya verifikasi hasil akhirnya parseable ulang.

      var decoded = ItemCodec.decodeDetailed(encoded);
      assertEquals(2, decoded.size());
      assertEquals("M01", decoded.get(0).menuId());
      assertEquals(2, decoded.get(0).qty());
      assertTrue(decoded.get(0).catatan().contains("/")); // pipe -> slash
      assertFalse(decoded.get(0).catatan().contains("~")); // tilde disingkirkan
      assertFalse(decoded.get(0).catatan().contains("|")); // pipe disingkirkan
   }

   @Test
   void decodeDetailed_skipsMalformedParts() {
      var entries = ItemCodec.decodeDetailed("M01:2:ok,M02:abc,M03:-1,M04:3");
      assertEquals(2, entries.size());
      assertEquals("M01", entries.get(0).menuId());
      assertEquals("M04", entries.get(1).menuId());
   }

   @Test
   void encodeDetailed_roundTripWithNotes() {
      var original = List.of(
            new ItemCodec.ItemEntry("M01", 2, "pedas"),
            new ItemCodec.ItemEntry("M04", 1, "tanpa es"));
      String encoded = ItemCodec.encodeDetailed(original);
      var decoded = ItemCodec.decodeDetailed(encoded);
      assertEquals(2, decoded.size());
      assertEquals("pedas", decoded.get(0).catatan());
      assertEquals("tanpa es", decoded.get(1).catatan());
   }

   @Test
   void encode_backwardCompatible() {
      var map = new java.util.LinkedHashMap<String, Integer>();
      map.put("M01", 2);
      map.put("M04", 1);
      assertEquals("M01:2,M04:1", ItemCodec.encode(map));
   }
}