package kantinqueue.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderStatusTest {

   @Test
   void validTransitions() {
      assertTrue(OrderStatus.MENUNGGU_BAYAR.canTransitionTo(OrderStatus.DIPROSES_DAPUR));
      assertTrue(OrderStatus.MENUNGGU_BAYAR.canTransitionTo(OrderStatus.DIBATALKAN));
      assertTrue(OrderStatus.DIPROSES_DAPUR.canTransitionTo(OrderStatus.SEDANG_DIMASAK));
      assertTrue(OrderStatus.SEDANG_DIMASAK.canTransitionTo(OrderStatus.SIAP_DIAMBIL));
   }

   @Test
   void invalidTransitions() {
      assertFalse(OrderStatus.MENUNGGU_BAYAR.canTransitionTo(OrderStatus.SIAP_DIAMBIL));
      assertFalse(OrderStatus.SIAP_DIAMBIL.canTransitionTo(OrderStatus.SEDANG_DIMASAK));
      assertFalse(OrderStatus.DIBATALKAN.canTransitionTo(OrderStatus.DIPROSES_DAPUR));
      assertFalse(OrderStatus.DIPROSES_DAPUR.canTransitionTo(OrderStatus.MENUNGGU_BAYAR));
   }

   @Test
   void terminalStates() {
      assertTrue(OrderStatus.SIAP_DIAMBIL.isTerminal());
      assertTrue(OrderStatus.DIBATALKAN.isTerminal());
      assertFalse(OrderStatus.MENUNGGU_BAYAR.isTerminal());
   }
}