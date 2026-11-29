package kantinqueue.common;

import org.junit.jupiter.api.Test;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ItemCodecTest {

   @Test
   void encode_decode_roundTrip() {
      Map<String, Integer> m = new LinkedHashMap<>();
      m.put("M01", 2);
      m.put("M03", 1);
      String enc = ItemCodec.encode(m);
      assertEquals("M01:2,M03:1", enc);

      Map<String, Integer> dec = ItemCodec.decode(enc);
      assertEquals(2, dec.size());
      assertEquals(2, dec.get("M01"));
      assertEquals(1, dec.get("M03"));
   }

   @Test
   void decode_skipsMalformedPairs() {
      Map<String, Integer> dec = ItemCodec.decode("M01:2,garbage,M03:abc,M04:-1,M05:3");
      assertEquals(2, dec.size());
      assertEquals(2, dec.get("M01"));
      assertEquals(3, dec.get("M05"));
   }

   @Test
   void decode_emptyOrNull() {
      assertTrue(ItemCodec.decode(null).isEmpty());
      assertTrue(ItemCodec.decode("").isEmpty());
      assertTrue(ItemCodec.decode("   ").isEmpty());
   }

   @Test
   void encode_skipsZeroOrNegativeQty() {
      Map<String, Integer> m = new LinkedHashMap<>();
      m.put("M01", 0);
      m.put("M02", 3);
      m.put("M03", -1);
      assertEquals("M02:3", ItemCodec.encode(m));
   }
}