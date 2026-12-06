package kantinqueue.server;

import kantinqueue.common.Order;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import static org.junit.jupiter.api.Assertions.*;

class ConcurrentOrderTest {

   @Test
   void concurrentCreateOrder_noRaceCondition() throws InterruptedException {
      OrderManager om = new OrderManager();
      int threads = 10;
      int perThread = 50;
      var created = new ConcurrentLinkedQueue<Order>();
      Thread[] ts = new Thread[threads];

      for (int i = 0; i < threads; i++) {
         final int id = i;
         ts[i] = new Thread(() -> {
            for (int j = 0; j < perThread; j++) {
               Order o = om.createOrder("T" + id,
                     java.util.Map.of("M01", 1), "");
               if (o != null)
                  created.add(o);
            }
         });
         ts[i].start();
      }
      for (Thread t : ts)
         t.join();

      int expected = threads * perThread;
      assertEquals(expected, created.size());
      assertEquals(expected, om.getOrderCount());

      // Nomor antrean harus unik 1..expected
      var numbers = created.stream().map(Order::getNomorAntrean).sorted().toList();
      for (int i = 0; i < numbers.size(); i++) {
         assertEquals(i + 1, numbers.get(i));
      }

      // Order ID unik
      long distinctIds = created.stream().map(Order::getId).distinct().count();
      assertEquals(expected, distinctIds);
   }

   @Test
   void concurrentStatusUpdate_onlyOneSucceeds() throws InterruptedException {
      OrderManager om = new OrderManager();
      Order o = om.createOrder("A", java.util.Map.of("M01", 1), "");
      assertNotNull(o);

      int threads = 20;
      var successCount = new java.util.concurrent.atomic.AtomicInteger(0);
      Thread[] ts = new Thread[threads];
      for (int i = 0; i < threads; i++) {
         ts[i] = new Thread(() -> {
            if (om.updateStatus(o.getId(),
                  kantinqueue.common.OrderStatus.DIPROSES_DAPUR)) {
               successCount.incrementAndGet();
            }
         });
         ts[i].start();
      }
      for (Thread t : ts)
         t.join();

      // Hanya satu thread yang boleh berhasil transisi MENUNGGU_BAYAR -> DIPROSES_DAPUR
      assertEquals(1, successCount.get());
   }
}