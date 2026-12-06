package kantinqueue.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProtocolFramingTest {

   @Test
   void build_and_split_roundTrip_withSpecialChars() {
      // Field mengandung karakter yang sering merusak framing
      String header = Protocol.build("ORDER_CREATED", "ORD-1", "1", "Meja:05",
            "M01x2", "Nasi Goreng x2 (pedas)", "catatan~aneh", "40000");
      String[] p = Protocol.split(header);
      assertEquals(8, p.length);
      assertEquals("ORD-1", p[1]);
      assertEquals("40000", p[7]);
   }

   @Test
   void split_preservesEmptyFields() {
      // Input "A||||B" punya 4 pipe -> 5 field, dengan 3 field kosong di tengah
      String[] p = Protocol.split("A||||B");
      assertEquals(5, p.length);
      assertEquals("A", p[0]);
      assertEquals("", p[1]);
      assertEquals("", p[2]);
      assertEquals("", p[3]);
      assertEquals("B", p[4]);
   }

   @Test
   void split_preservesTrailingEmptyFields() {
      // Inilah yang paling penting: String.split() default membuang trailing empty.
      // Kita pakai split("\\|", -1) agar trailing empty dipertahankan.
      String[] p = Protocol.split("A|B||");
      assertEquals(4, p.length);
      assertEquals("A", p[0]);
      assertEquals("B", p[1]);
      assertEquals("", p[2]);
      assertEquals("", p[3]); // trailing empty harus tetap ada
   }

   @Test
   void split_preservesAllEmptyFields() {
      // Kasus ekstrem: 5 pipe -> 6 field, semua kosong kecuali pembuka
      String[] p = Protocol.split("CMD|||||");
      assertEquals(6, p.length);
      assertEquals("CMD", p[0]);
      for (int i = 1; i < 6; i++) {
         assertEquals("", p[i]);
      }
   }

   @Test
   void parseLongSafe_handlesInvalid() {
      assertEquals(0L, Protocol.parseLongSafe("", 0L));
      assertEquals(0L, Protocol.parseLongSafe(null, 0L));
      assertEquals(0L, Protocol.parseLongSafe("abc", 0L));
      assertEquals(42L, Protocol.parseLongSafe("42", 0L));
      assertEquals(42L, Protocol.parseLongSafe("  42  ", 0L));
   }

   @Test
   void parseIntSafe_handlesInvalid() {
      assertEquals(0, Protocol.parseIntSafe("", 0));
      assertEquals(5, Protocol.parseIntSafe("5", 0));
      assertEquals(7, Protocol.parseIntSafe("bukan angka", 7));
   }

   @Test
   void parseBooleanSafe_handlesInvalid() {
      assertTrue(Protocol.parseBooleanSafe("true", false));
      assertTrue(Protocol.parseBooleanSafe("TRUE", false));
      assertFalse(Protocol.parseBooleanSafe("false", true));
      assertFalse(Protocol.parseBooleanSafe(null, false));
      assertTrue(Protocol.parseBooleanSafe("sampah", true));
   }

   @Test
   void sanitize_removesAllDelimiters() {
      assertEquals("a b", Protocol.sanitize("a\nb"));
      assertEquals("tidak pedas", Protocol.sanitize("tidak|pedas"));
   }
}