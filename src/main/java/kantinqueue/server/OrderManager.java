package kantinqueue.server;

import kantinqueue.common.MenuItem;
import kantinqueue.common.Order;
import kantinqueue.common.OrderStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Manajemen menu & pesanan thread-safe.
 * - Menu disimpan sebagai Map<id, MenuItem> yang tidak berubah setelah inisialisasi.
 * - Pesanan disimpan sebagai ConcurrentHashMap<orderId, Order>.
 * - Nomor antrean dari AtomicInteger (monoton naik).
 * - Order ID berformat ORD-<n> yang unik.
 */
public class OrderManager {

   private final ConcurrentHashMap<String, MenuItem> menu = new ConcurrentHashMap<>();
   // Urutan tampilan menu di client (deterministik M01..M06)
   private final java.util.List<String> menuOrder = new java.util.concurrent.CopyOnWriteArrayList<>();

   private final ConcurrentHashMap<String, Order> orders = new ConcurrentHashMap<>();
   private final AtomicInteger antreanCounter = new AtomicInteger(0);
   private final AtomicInteger orderIdCounter = new AtomicInteger(0);

   public OrderManager() {
      addMenu(new MenuItem("M01", "Nasi Goreng", 15000, "nasi_goreng.png", true));
      addMenu(new MenuItem("M02", "Mie Ayam", 14000, "mie_ayam.png", true));
      addMenu(new MenuItem("M03", "Ayam Geprek", 16000, "ayam_geprek.png", true));
      addMenu(new MenuItem("M04", "Es Teh Manis", 5000, "es_teh.png", true));
      addMenu(new MenuItem("M05", "Es Jeruk", 6000, "es_jeruk.png", true));
      addMenu(new MenuItem("M06", "Air Mineral", 3000, "air_mineral.png", true));
   }

   public synchronized void addMenu(MenuItem item) {
      if (!menu.containsKey(item.getId())) {
         menuOrder.add(item.getId());
      }
      menu.put(item.getId(), item);
   }

   /** Snapshot menu sesuai urutan menuOrder (M01..M06). */
   public Collection<MenuItem> getMenuSnapshot() {
      List<MenuItem> snapshot = new ArrayList<>(menuOrder.size());
      for (String id : menuOrder) {
         MenuItem mi = menu.get(id);
         if (mi != null)
            snapshot.add(mi);
      }
      return snapshot;
   }

   public MenuItem getMenu(String id) {
      return menu.get(id);
   }

   public boolean toggleStock(String menuId, boolean tersedia) {
      MenuItem item = menu.get(menuId);
      if (item == null)
         return false;
      item.setStokTersedia(tersedia);
      return true;
   }

   public Order getOrder(String orderId) {
      return orders.get(orderId);
   }

   public Collection<Order> getOrderSnapshot() {
      return new ArrayList<>(orders.values());
   }

   /**
   * Snapshot semua pesanan yang masih aktif (belum DIBATALKAN, belum SIAP_DIAMBIL).
   * Dipakai saat Kasir/Dapur baru connect agar langsung melihat riwayat terkini.
   */
   public List<Order> getActiveOrderSnapshot() {
      List<Order> result = new ArrayList<>();
      for (Order o : orders.values()) {
         OrderStatus s = o.getStatus();
         if (s != OrderStatus.DIBATALKAN) {
            result.add(o);
         }
      }
      result.sort((a, b) -> Integer.compare(a.getNomorAntrean(), b.getNomorAntrean()));
      return result;
   }

   /**
    * Buat pesanan baru dengan validasi:
    * - semua item ada di menu
    * - qty > 0
    * - total dihitung ulang di server (bukan percaya client)
    *
    * @return Order yang dibuat, atau null jika item tidak valid.
    */
   public synchronized Order createOrder(String identifier,
         Map<String, Integer> items,
         Map<String, String> catatanPerItem,
         String catatan) {
      if (items == null || items.isEmpty())
         return null;

      Map<String, Integer> validItems = new LinkedHashMap<>();
      long total = 0L;
      for (Map.Entry<String, Integer> e : items.entrySet()) {
         MenuItem mi = menu.get(e.getKey());
         Integer qty = e.getValue();
         if (mi == null || qty == null || qty <= 0) {
            return null;
         }
         validItems.put(e.getKey(), qty);
         total += mi.getHarga() * qty;
      }

      int nomor = antreanCounter.incrementAndGet();
      String orderId = "ORD-" + orderIdCounter.incrementAndGet();
      Order order = new Order(orderId, nomor, identifier, validItems,
            catatanPerItem, catatan, total);
      orders.put(orderId, order);
      return order;
   }

   /** Overload backward-compatible untuk test lama. */
   public synchronized Order createOrder(String identifier,
         Map<String, Integer> items,
         String catatan) {
      return createOrder(identifier, items, java.util.Collections.emptyMap(), catatan);
   }

   /**
    * Ubah status dengan validasi state machine.
    * @return true jika transisi berhasil, false jika tidak valid atau order tidak ada.
    */
   public boolean updateStatus(String orderId, OrderStatus target) {
      Order order = orders.get(orderId);
      if (order == null)
         return false;
      return order.updateStatus(target);
   }

   public int getOrderCount() {
      return orders.size();
   }

   /** Untuk test: reset semua state. */
   synchronized void resetForTest() {
      orders.clear();
      antreanCounter.set(0);
      orderIdCounter.set(0);
   }
}