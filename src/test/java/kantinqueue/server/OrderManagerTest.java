package kantinqueue.server;

import kantinqueue.common.MenuItem;
import kantinqueue.common.Order;
import kantinqueue.common.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OrderManagerTest {

   private OrderManager om;

   @BeforeEach
   void setUp() {
      om = new OrderManager();
   }

   @Test
   void defaultMenu_has6Items() {
      assertEquals(6, om.getMenuSnapshot().size());
   }

   @Test
   void createOrder_computesTotalFromServerPrices() {
      Map<String, Integer> items = new LinkedHashMap<>();
      items.put("M01", 2); // 15000 * 2 = 30000
      items.put("M04", 1); // 5000 * 1 = 5000
      Order o = om.createOrder("Meja-05", items, "tidak pedas");
      assertNotNull(o);
      assertEquals(35000, o.getTotalHarga());
      assertEquals(OrderStatus.MENUNGGU_BAYAR, o.getStatus());
      assertEquals("Meja-05", o.getIdentifier());
      assertEquals(1, o.getNomorAntrean());
   }

   @Test
   void createOrder_rejectsUnknownMenuId() {
      Map<String, Integer> items = new LinkedHashMap<>();
      items.put("M99", 1);
      assertNull(om.createOrder("Meja-05", items, ""));
   }

   @Test
   void createOrder_rejectsZeroQty() {
      Map<String, Integer> items = new LinkedHashMap<>();
      items.put("M01", 0);
      assertNull(om.createOrder("Meja-05", items, ""));
   }

   @Test
   void createOrder_rejectsEmptyItems() {
      assertNull(om.createOrder("Meja-05", Map.of(), ""));
      assertNull(om.createOrder("Meja-05", null, ""));
   }

   @Test
   void antreanCounter_increments() {
      Order a = om.createOrder("A", Map.of("M01", 1), "");
      Order b = om.createOrder("B", Map.of("M02", 1), "");
      assertEquals(1, a.getNomorAntrean());
      assertEquals(2, b.getNomorAntrean());
   }

   @Test
   void updateStatus_validFlow() {
      Order o = om.createOrder("A", Map.of("M01", 1), "");
      assertNotNull(o);
      assertTrue(om.updateStatus(o.getId(), OrderStatus.DIPROSES_DAPUR));
      assertTrue(om.updateStatus(o.getId(), OrderStatus.SEDANG_DIMASAK));
      assertTrue(om.updateStatus(o.getId(), OrderStatus.SIAP_DIAMBIL));
   }

   @Test
   void updateStatus_invalidTransitionRejected() {
      Order o = om.createOrder("A", Map.of("M01", 1), "");
      assertNotNull(o);
      assertFalse(om.updateStatus(o.getId(), OrderStatus.SIAP_DIAMBIL)); // lompat
      assertEquals(OrderStatus.MENUNGGU_BAYAR, om.getOrder(o.getId()).getStatus());
   }

   @Test
   void toggleStock_changesAvailability() {
      MenuItem mi = om.getMenu("M01");
      assertTrue(mi.isStokTersedia());
      assertTrue(om.toggleStock("M01", false));
      assertFalse(om.getMenu("M01").isStokTersedia());
      assertFalse(om.toggleStock("M99", false));
   }

   @Test
   void concurrentCreateOrder_noDuplicateQueueNumbers() throws InterruptedException {
      int threads = 10;
      int perThread = 20;
      Thread[] ts = new Thread[threads];
      for (int i = 0; i < threads; i++) {
         final int id = i;
         ts[i] = new Thread(() -> {
            for (int j = 0; j < perThread; j++) {
               om.createOrder("T" + id, Map.of("M01", 1), "");
            }
         });
         ts[i].start();
      }
      for (Thread t : ts)
         t.join();

      // Cek nomor antrean unik
      var numbers = om.getOrderSnapshot().stream()
            .map(Order::getNomorAntrean)
            .sorted()
            .toList();
      assertEquals(threads * perThread, numbers.size());
      for (int i = 0; i < numbers.size(); i++) {
         assertEquals(i + 1, numbers.get(i));
      }
   }
}