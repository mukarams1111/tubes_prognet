package kantinqueue.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProtocolTest {

   @Test
   void sanitize_removesDelimiterAndNewlines() {
      assertEquals("tidak pedas", Protocol.sanitize("tidak|pedas"));
      assertEquals("a b", Protocol.sanitize("a\nb"));
      assertEquals("", Protocol.sanitize(null));
      assertEquals("bersih", Protocol.sanitize("  bersih  "));
   }

   @Test
   void build_and_split_roundTrip() {
      String h = Protocol.build(Protocol.REGISTER, "PEMBELI", "Meja-05");
      assertEquals("REGISTER|PEMBELI|Meja-05", h);

      String[] parts = Protocol.split(h);
      assertEquals(3, parts.length);
      assertEquals("REGISTER", parts[0]);
      assertEquals("PEMBELI", parts[1]);
      assertEquals("Meja-05", parts[2]);
   }

   @Test
   void split_preservesEmptyTrailingField() {
      String[] parts = Protocol.split("CREATE_ORDER|Meja-05|M01:1||25000");
      assertEquals(5, parts.length);
      assertEquals("", parts[3]);
   }

   @Test
   void sanitize_collapsesMultipleSpaces() {
      assertEquals("a b c", Protocol.sanitize("  a   b\n\nc  "));
   }
}