package kantinqueue.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MenuItemTest {

   @Test
   void toMenuHeader_format() {
      MenuItem mi = new MenuItem("M01", "Nasi Goreng", 15000, "nasi_goreng.png", true);
      assertEquals("MENU_DATA|M01|Nasi Goreng|15000|true", mi.toMenuHeader());
   }

   @Test
   void toMenuHeader_sanitizesName() {
      MenuItem mi = new MenuItem("M02", "Es|Teh", 5000, "es_teh.png", false);
      assertEquals("MENU_DATA|M02|Es Teh|5000|false", mi.toMenuHeader());
   }

   @Test
   void stockToggle() {
      MenuItem mi = new MenuItem("M01", "X", 1000, "x.png", true);
      assertTrue(mi.isStokTersedia());
      mi.setStokTersedia(false);
      assertFalse(mi.isStokTersedia());
   }
}