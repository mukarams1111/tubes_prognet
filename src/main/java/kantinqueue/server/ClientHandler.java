package kantinqueue.server;

import kantinqueue.common.FileTransferUtil;
import kantinqueue.common.ItemCodec;
import kantinqueue.common.MenuItem;
import kantinqueue.common.Order;
import kantinqueue.common.OrderStatus;
import kantinqueue.common.Protocol;
import kantinqueue.common.Role;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handler per koneksi client. Dijalankan di thread tersendiri (Thread-per-Client).
 *
 * Protokol:
 *  - Frame teks: writeUTF(header)
 *  - Frame biner (MENU_DATA): writeUTF(header) + writeInt(len) + write(bytes)
 *
 * Semua method send* disinkronkan pada objek DataOutputStream agar
 * beberapa thread server (mis. OrderManager->broadcast) tidak merusak stream.
 */
public class ClientHandler implements Runnable {

   /** Ukuran maksimum gambar menu yang diterima/dikirim (2 MB). */
   private static final int MAX_IMG_BYTES = 2 * 1024 * 1024;

   private final Socket socket;
   private final SessionManager sessions;
   private final OrderManager orders;
   private final ServerLogger log;
   private final int connectionId;

   private DataInputStream dis;
   private DataOutputStream dos;

   private volatile Role role;
   private volatile String identifier;
   private volatile boolean registered = false;

   public ClientHandler(Socket socket, int connectionId,
         SessionManager sessions, OrderManager orders, ServerLogger log) {
      this.socket = socket;
      this.connectionId = connectionId;
      this.sessions = sessions;
      this.orders = orders;
      this.log = log;
   }

   public Role getRole() {
      return role;
   }

   public String getIdentifier() {
      return identifier;
   }

   public int getConnectionId() {
      return connectionId;
   }

   public boolean isRegistered() {
      return registered;
   }

   @Override
   public void run() {
      String remote = socket.getRemoteSocketAddress().toString();
      try {
         dis = new DataInputStream(socket.getInputStream());
         dos = new DataOutputStream(socket.getOutputStream());

         log.info("[conn#" + connectionId + "] Terhubung dari " + remote);

         // Loop baca pesan sampai disconnect
         while (!socket.isClosed()) {
            String header = dis.readUTF();
            if (header == null || header.isEmpty())
               continue;
            handleHeader(header);
         }
      } catch (EOFException | SocketException e) {
         log.info("[conn#" + connectionId + "] Disconnect: " + e.getClass().getSimpleName());
      } catch (IOException e) {
         log.error("[conn#" + connectionId + "] IOException: " + e.getMessage(), e);
      } finally {
         cleanup();
      }
   }

   private void handleHeader(String header) {
      try {
         String[] p = Protocol.split(header);
         String cmd = p[0];

         switch (cmd) {
            case Protocol.REGISTER -> handleRegister(p);
            case Protocol.CREATE_ORDER -> handleCreateOrder(p);
            case Protocol.VERIFY_PAYMENT -> handleVerifyPayment(p);
            case Protocol.CANCEL_ORDER -> handleCancelOrder(p);
            case Protocol.UPDATE_COOK_STATUS -> handleUpdateCookStatus(p);
            case Protocol.TOGGLE_STOCK -> handleToggleStock(p);
            default -> log.warn("[conn#" + connectionId + "] Perintah tidak dikenal: " + cmd);
         }
      } catch (Exception e) {
         log.error("[conn#" + connectionId + "] Gagal memproses header: " + header, e);
      }
   }

   // ========== Handlers ==========
   private void handleRegister(String[] p) throws IOException {
      if (p.length < 3) {
         log.warn("[conn#" + connectionId + "] REGISTER tidak lengkap");
         return;
      }
      Role r = Role.fromString(p[1]);
      if (r == null) {
         log.warn("[conn#" + connectionId + "] Role tidak valid: " + p[1]);
         return;
      }
      this.role = r;
      this.identifier = Protocol.sanitize(p[2]);
      this.registered = true;
      sessions.register(this);

      log.info("[conn#" + connectionId + "] REGISTER " + role + " sebagai '" + identifier + "'");

      // Kirim menu
      for (MenuItem item : orders.getMenuSnapshot()) {
         sendMenuData(item);
      }
      sendText(Protocol.MENU_DATA_END);

      // Kirim snapshot pesanan aktif ke Kasir dan Dapur
      if (role == Role.KASIR || role == Role.DAPUR) {
         int count = 0;
         for (Order o : orders.getActiveOrderSnapshot()) {
            String snap = Protocol.build(Protocol.ORDER_SNAPSHOT,
                  o.getId(),
                  String.valueOf(o.getNomorAntrean()),
                  o.getIdentifier(),
                  o.getItemsSummary(),
                  buildItemsDetail(o), // field baru
                  o.getCatatan(),
                  String.valueOf(o.getTotalHarga()),
                  o.getStatus().name());
            sendText(snap);
            count++;
         }
         log.info("[conn#" + connectionId + "] Snapshot pesanan terkirim: " + count + " item");
      }
   }

   private void handleCreateOrder(String[] p) {
      if (!requireRole(Role.PEMBELI))
         return;
      if (p.length < 5) {
         log.warn("[conn#" + connectionId + "] CREATE_ORDER tidak lengkap");
         return;
      }
      String ident = Protocol.sanitize(p[1]);
      var entries = ItemCodec.decodeDetailed(p[2]);
      String catatan = Protocol.sanitize(p[3]);

      Map<String, Integer> items = new LinkedHashMap<>();
      Map<String, String> catatanPerItem = new LinkedHashMap<>();
      for (var e : entries) {
         items.merge(e.menuId(), e.qty(), Integer::sum);
         if (!e.catatan().isEmpty()) {
            catatanPerItem.put(e.menuId(), e.catatan());
         }
      }

      Order order = orders.createOrder(ident, items, catatanPerItem, catatan);
      if (order == null) {
         log.warn("[conn#" + connectionId + "] CREATE_ORDER ditolak (item tidak valid)");
         return;
      }
      log.info("[conn#" + connectionId + "] Pesanan dibuat: " + order);

      String itemsDetail = buildItemsDetail(order);

      String broadcast = Protocol.build(Protocol.ORDER_CREATED,
            order.getId(),
            String.valueOf(order.getNomorAntrean()),
            order.getIdentifier(),
            order.getItemsSummary(),
            itemsDetail, // field baru
            order.getCatatan(),
            String.valueOf(order.getTotalHarga()));

      for (ClientHandler c : sessions.getByRole(Role.KASIR))
         c.sendText(broadcast);
      for (ClientHandler c : sessions.getByRole(Role.PEMBELI)) {
         if (order.getIdentifier().equals(c.getIdentifier()))
            c.sendText(broadcast);
      }
   }

   private String buildItemsDetail(Order order) {
      StringBuilder sb = new StringBuilder();
      boolean first = true;
      for (var e : order.getItems().entrySet()) {
         if (!first)
            sb.append('~');
         String menuId = e.getKey();
         int qty = e.getValue();
         MenuItem mi = orders.getMenu(menuId);
         String nama = mi != null ? mi.getNama() : menuId;
         sb.append(nama).append(" x").append(qty);
         String cat = order.getCatatanPerItem().get(menuId);
         if (cat != null && !cat.isEmpty()) {
            sb.append(" (").append(cat).append(")");
         }
         first = false;
      }
      return sb.toString();
   }

   private void handleVerifyPayment(String[] p) {
      if (!requireRole(Role.KASIR))
         return;
      if (p.length < 2)
         return;
      String orderId = p[1];
      if (orders.updateStatus(orderId, OrderStatus.DIPROSES_DAPUR)) {
         broadcastStatusUpdate(orderId, OrderStatus.DIPROSES_DAPUR);
         log.info("[conn#" + connectionId + "] VERIFY_PAYMENT " + orderId + " -> DIPROSES_DAPUR");
      } else {
         log.warn("[conn#" + connectionId + "] VERIFY_PAYMENT ditolak untuk " + orderId);
      }
   }

   private void handleCancelOrder(String[] p) {
      if (!requireRole(Role.KASIR))
         return;
      if (p.length < 2)
         return;
      String orderId = p[1];
      if (orders.updateStatus(orderId, OrderStatus.DIBATALKAN)) {
         broadcastStatusUpdate(orderId, OrderStatus.DIBATALKAN);
         log.info("[conn#" + connectionId + "] CANCEL_ORDER " + orderId);
      } else {
         log.warn("[conn#" + connectionId + "] CANCEL_ORDER ditolak untuk " + orderId);
      }
   }

   private void handleUpdateCookStatus(String[] p) {
      if (!requireRole(Role.DAPUR))
         return;
      if (p.length < 3)
         return;
      String orderId = p[1];
      OrderStatus target = OrderStatus.fromString(p[2]);
      if (target == null)
         return;
      if (orders.updateStatus(orderId, target)) {
         broadcastStatusUpdate(orderId, target);
         log.info("[conn#" + connectionId + "] UPDATE_COOK_STATUS " + orderId + " -> " + target);
      } else {
         log.warn("[conn#" + connectionId + "] UPDATE_COOK_STATUS ditolak untuk " + orderId);
      }
   }

   private void handleToggleStock(String[] p) {
      if (!requireRole(Role.KASIR))
         return;
      if (p.length < 3)
         return;
      String menuId = p[1];
      boolean tersedia = Boolean.parseBoolean(p[2]);
      if (orders.toggleStock(menuId, tersedia)) {
         String broadcast = Protocol.build(Protocol.STOCK_UPDATED, menuId, String.valueOf(tersedia));
         for (ClientHandler c : sessions.getAll()) {
            c.sendText(broadcast);
         }
         log.info("[conn#" + connectionId + "] TOGGLE_STOCK " + menuId + " -> " + tersedia);
      }
   }

   // ========== Helpers ==========

   private boolean requireRole(Role expected) {
      if (role != expected) {
         log.warn("[conn#" + connectionId + "] Akses ditolak untuk " + role + ", butuh " + expected);
         return false;
      }
      return true;
   }

   private void broadcastStatusUpdate(String orderId, OrderStatus status) {
      String msg = Protocol.build(Protocol.ORDER_STATUS_UPDATED, orderId, status.name());
      Order order = orders.getOrder(orderId);

      // Kasir selalu terima update status
      for (ClientHandler c : sessions.getByRole(Role.KASIR))
         c.sendText(msg);

      // Dapur: jika baru masuk DIPROSES_DAPUR, kirim snapshot lengkap
      // supaya kartu bisa dibuat. Untuk status lain, cukup status update.
      if (order != null) {
         for (ClientHandler c : sessions.getByRole(Role.DAPUR)) {
            if (status == OrderStatus.DIPROSES_DAPUR) {
               String snap = Protocol.build(Protocol.ORDER_SNAPSHOT,
                     order.getId(),
                     String.valueOf(order.getNomorAntrean()),
                     order.getIdentifier(),
                     order.getItemsSummary(),
                     buildItemsDetail(order),
                     order.getCatatan(),
                     String.valueOf(order.getTotalHarga()),
                     order.getStatus().name());
               c.sendText(snap);
            } else {
               c.sendText(msg);
            }
         }
      }

      // Pembeli pemilik: cukup status update
      if (order != null) {
         for (ClientHandler c : sessions.getByRole(Role.PEMBELI)) {
            if (order.getIdentifier().equals(c.getIdentifier())) {
               c.sendText(msg);
            }
         }
      }
   }

   /** Kirim frame teks; sinkron pada dos + flush. */
   public void sendText(String header) {
      try {
         synchronized (dos) {
            dos.writeUTF(header);
            dos.flush();
         }
      } catch (IOException e) {
         log.warn("[conn#" + connectionId + "] Gagal kirim ke client: " + e.getMessage());
         cleanup();
      }
   }

   /**
    * Kirim MENU_DATA: header UTF + payload biner gambar (atau placeholder jika file hilang).
    * Sinkron pada dos agar tidak bersilangan dengan sendText lain.
    */
   public void sendMenuData(MenuItem item) {
      byte[] img = loadMenuImage(item.getNamaFileGambar());
      String header = item.toMenuHeader();
      try {
         synchronized (dos) {
            dos.writeUTF(header);
            FileTransferUtil.writePayload(dos, img);
            dos.flush();
         }
      } catch (IOException e) {
         log.warn("[conn#" + connectionId + "] Gagal kirim MENU_DATA " + item.getId()
               + ": " + e.getMessage());
      }
   }

   /**
    * Baca gambar menu dari assets/menu_images/<file>.
    * Fallback: byte kosong jika file tidak ada (client menampilkan placeholder).
    */
   private byte[] loadMenuImage(String fileName) {
      if (fileName == null)
         return new byte[0];
      try {
         Path p = Path.of("assets", "menu_images", fileName);
         File f = p.toFile();
         if (!f.exists()) {
            log.warn("Gambar menu tidak ditemukan: " + p + " (mengirim placeholder)");
            return new byte[0];
         }
         if (f.length() > MAX_IMG_BYTES) {
            log.warn("Gambar menu melebihi batas: " + p);
            return new byte[0];
         }
         return Files.readAllBytes(p);
      } catch (IOException e) {
         log.warn("Gagal baca gambar " + fileName + ": " + e.getMessage());
         return new byte[0];
      }
   }

   private void cleanup() {
      if (registered) {
         sessions.unregister(this);
         log.info("[conn#" + connectionId + "] Unregister " + role + " '" + identifier + "'");
      }
      try {
         if (dis != null)
            dis.close();
      } catch (IOException ignored) {
      }
      try {
         if (dos != null)
            dos.close();
      } catch (IOException ignored) {
      }
      try {
         if (!socket.isClosed())
            socket.close();
      } catch (IOException ignored) {
      }
   }
}