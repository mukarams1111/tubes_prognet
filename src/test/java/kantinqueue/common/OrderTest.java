package kantinqueue.common;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class OrderTest {

   @Test
   void initialStatus_isMenungguBayar() {
      Order o = new Order("ORD-1", 1, "Meja-05", Map.of("M01", 2), "tidak pedas", 25000);
      assertEquals(OrderStatus.MENUNGGU_BAYAR, o.getStatus());
   }

   @Test
   void updateStatus_followsStateMachine() {
      Order o = new Order("ORD-1", 1, "Meja-05", Map.of("M01", 2), "", 25000);

      assertTrue(o.updateStatus(OrderStatus.DIPROSES_DAPUR));
      assertEquals(OrderStatus.DIPROSES_DAPUR, o.getStatus());

      assertFalse(o.updateStatus(OrderStatus.DIPROSES_DAPUR));
      assertTrue(o.updateStatus(OrderStatus.SEDANG_DIMASAK));
      assertTrue(o.updateStatus(OrderStatus.SIAP_DIAMBIL));

      assertFalse(o.updateStatus(OrderStatus.DIBATALKAN));
   }

   @Test
   void itemsSummary_format() {
      var items = new java.util.LinkedHashMap<String, Integer>();
      items.put("M01", 2);
      items.put("M03", 1);
      Order o = new Order("ORD-1", 1, "Meja-05", items, "", 0);
      assertEquals("M01x2,M03x1", o.getItemsSummary());
   }
}