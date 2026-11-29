package kantinqueue.server;

import kantinqueue.common.Role;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.*;

class SessionManagerTest {

   /** Stub ClientHandler untuk test tanpa socket nyata. */
   private static ClientHandler stub(Role role) {
      // ClientHandler membutuhkan Socket; kita hanya perlu getRole() yang benar.
      // Karena getRole() membaca field role yang di-set via reflection / tidak,
      // kita tidak akan memakai stub ini untuk send. Hanya untuk kalkulasi count.
      // Solusi: override lewat subclass.
      return new ClientHandler(null, 0, null, null, null) {
         @Override
         public Role getRole() {
            return role;
         }

         @Override
         public String getIdentifier() {
            return "stub";
         }
      };
   }

   @Test
   void register_increasesCountByRole() {
      SessionManager sm = new SessionManager();
      sm.register(stub(Role.KASIR));
      sm.register(stub(Role.KASIR));
      sm.register(stub(Role.PEMBELI));
      assertEquals(2, sm.activeCount(Role.KASIR));
      assertEquals(1, sm.activeCount(Role.PEMBELI));
      assertEquals(0, sm.activeCount(Role.DAPUR));
      assertEquals(3, sm.activeCount());
   }

   @Test
   void unregister_removesOnlyTarget() {
      SessionManager sm = new SessionManager();
      var a = stub(Role.KASIR);
      var b = stub(Role.KASIR);
      sm.register(a);
      sm.register(b);
      sm.unregister(a);
      assertEquals(1, sm.activeCount(Role.KASIR));
      assertEquals(1, sm.getByRole(Role.KASIR).size());
      assertSame(b, sm.getByRole(Role.KASIR).get(0));
   }

   @Test
   void getByRole_returnsDefensiveCopy() {
      SessionManager sm = new SessionManager();
      sm.register(stub(Role.PEMBELI));
      var copy = sm.getByRole(Role.PEMBELI);
      copy.clear(); // tidak boleh memengaruhi internal
      assertEquals(1, sm.activeCount(Role.PEMBELI));
   }

   @Test
   void concurrentRegisterUnregister_consistentCount() throws InterruptedException {
      SessionManager sm = new SessionManager();
      int threads = 8;
      int opsPerThread = 50;
      CountDownLatch start = new CountDownLatch(1);
      Thread[] ts = new Thread[threads];

      for (int i = 0; i < threads; i++) {
         ts[i] = new Thread(() -> {
            try {
               start.await();
            } catch (InterruptedException ignored) {
            }
            for (int j = 0; j < opsPerThread; j++) {
               ClientHandler h = stub(Role.PEMBELI);
               sm.register(h);
               sm.unregister(h);
            }
         });
         ts[i].start();
      }
      start.countDown();
      for (Thread t : ts)
         t.join();

      assertEquals(0, sm.activeCount(Role.PEMBELI));
   }
}