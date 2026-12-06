package kantinqueue.client;

import kantinqueue.common.FileTransferUtil;
import kantinqueue.common.MenuItemData;
import kantinqueue.common.Protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.List;

/**
 * Koneksi client ke server KantinQueue.
 *
 * Fitur:
 *  - Background listener thread membaca frame dari server
 *  - Buffer MENU_DATA agar listener yang dipasang setelah connect
 *    tetap menerima seluruh menu (replay)
 *  - send() thread-safe via synchronized(dos)
 */
public class ClientConnection implements AutoCloseable {

   private static final int MAX_IMG_BYTES = 2 * 1024 * 1024;

   private final Socket socket;
   private final DataInputStream dis;
   private final DataOutputStream dos;
   private final Thread listenerThread;

   private volatile MessageListener listener;
   private volatile boolean closed = false;

   /** Buffer menu; dilindungi oleh menuLock. */
   private final List<MenuItemData> menuBuffer = new ArrayList<>();
   /** Buffer snapshot order; dilindungi oleh menuLock (pakai lock yang sama). */
   private final List<String[]> snapshotBuffer = new ArrayList<>(); // format: [orderId, nomor, ident, items, catatan, total, status]
   private volatile boolean snapshotLoaded = false;
   private final Object menuLock = new Object();
   private volatile boolean menuLoaded = false;

   public ClientConnection(String host, int port, String role, String identifier,
         MessageListener listener) throws IOException {
      this.listener = listener;
      this.socket = new Socket(host, port);
      this.dis = new DataInputStream(socket.getInputStream());
      this.dos = new DataOutputStream(socket.getOutputStream());

      send(Protocol.build(Protocol.REGISTER, role, Protocol.sanitize(identifier)));

      this.listenerThread = new Thread(this::listenLoop, "client-listener");
      this.listenerThread.setDaemon(true);
      this.listenerThread.start();
   }

   /**
    * Ganti listener. Buffer menu langsung di-replay ke listener baru
    * agar tidak ada menu yang hilang karena listener dipasang terlambat.
    */
   public void setListener(MessageListener l) {
      this.listener = l;
      if (l == null)
         return;

      List<MenuItemData> menuSnap;
      List<String[]> orderSnap;
      boolean menuReady;
      synchronized (menuLock) {
         menuSnap = new ArrayList<>(menuBuffer);
         orderSnap = new ArrayList<>(snapshotBuffer);
         menuReady = menuLoaded;
      }

      // Replay menu
      for (MenuItemData m : menuSnap) {
         l.onMenuData(m.id(), m.nama(), m.harga(), m.tersedia(), m.gambar());
      }
      if (menuReady)
         l.onMenuDataEnd();

      // Replay snapshot order (untuk Kasir & Dapur)
      for (String[] s : orderSnap) {
         try {
            l.onOrderSnapshot(s[0], Integer.parseInt(s[1]), s[2],
                  s[3], s[4], s[5], Long.parseLong(s[6]), s[7]);
         } catch (NumberFormatException ignored) {
         }
      }
   }

   public void send(String header) {
      if (closed)
         return;
      try {
         synchronized (dos) {
            dos.writeUTF(header);
            dos.flush();
         }
      } catch (IOException e) {
         closeAndNotify("Gagal mengirim: " + e.getMessage());
      }
   }

   public void sendWithPayload(String header, byte[] payload) {
      if (closed)
         return;
      try {
         synchronized (dos) {
            dos.writeUTF(header);
            FileTransferUtil.writePayload(dos, payload);
            dos.flush();
         }
      } catch (IOException e) {
         closeAndNotify("Gagal mengirim payload: " + e.getMessage());
      }
   }

   private void listenLoop() {
      try {
         while (!closed && !socket.isClosed()) {
            String header = dis.readUTF();
            dispatch(header);
         }
      } catch (EOFException | SocketException e) {
         if (!closed)
            closeAndNotify("Koneksi ditutup server");
      } catch (IOException e) {
         if (!closed)
            closeAndNotify("IOException: " + e.getMessage());
      } finally {
         closeQuietly();
      }
   }

   private void dispatch(String header) throws IOException {
      String[] p = Protocol.split(header);
      switch (p[0]) {
         case Protocol.MENU_DATA -> {
            if (p.length >= 5) {
               byte[] img = FileTransferUtil.readPayload(dis, MAX_IMG_BYTES);
               long harga = Long.parseLong(p[3]);
               boolean tersedia = Boolean.parseBoolean(p[4]);
               MenuItemData data = new MenuItemData(p[1], p[2], harga, tersedia, img);
               synchronized (menuLock) {
                  menuBuffer.add(data);
               }
               MessageListener l = listener;
               if (l != null)
                  l.onMenuData(p[1], p[2], harga, tersedia, img);
            }
         }
         case Protocol.MENU_DATA_END -> {
            synchronized (menuLock) {
               menuLoaded = true;
            }
            MessageListener l = listener;
            if (l != null)
               l.onMenuDataEnd();
         }
         case Protocol.ORDER_CREATED -> {
            if (p.length >= 8) {
               MessageListener l = listener;
               if (l != null)
                  l.onOrderCreated(p[1], Integer.parseInt(p[2]), p[3],
                        p[4], p[5], p[6], Long.parseLong(p[7]));
            }
         }
         case Protocol.ORDER_SNAPSHOT -> {
            if (p.length >= 9) {
               String[] snap = { p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8] };
               synchronized (menuLock) {
                  snapshotBuffer.add(snap);
               }
               MessageListener l = listener;
               if (l != null) {
                  l.onOrderSnapshot(p[1], Integer.parseInt(p[2]), p[3],
                        p[4], p[5], p[6], Long.parseLong(p[7]), p[8]);
               }
            }
         }
         case Protocol.ORDER_STATUS_UPDATED -> {
            if (p.length >= 3) {
               MessageListener l = listener;
               if (l != null)
                  l.onOrderStatusUpdated(p[1], p[2]);
            }
         }
         case Protocol.STOCK_UPDATED -> {
            if (p.length >= 3) {
               MessageListener l = listener;
               if (l != null)
                  l.onStockUpdated(p[1], Boolean.parseBoolean(p[2]));
            }
         }
         default -> {
            MessageListener l = listener;
            if (l != null)
               l.onUnknownMessage(header);
         }
      }
   }

   private void closeAndNotify(String reason) {
      if (closed)
         return;
      closed = true;
      closeQuietly();
      MessageListener l = listener;
      if (l != null)
         l.onDisconnected(reason);
   }

   private void closeQuietly() {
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
         if (socket != null && !socket.isClosed())
            socket.close();
      } catch (IOException ignored) {
      }
   }

   @Override
   public void close() {
      closeAndNotify("Client menutup koneksi");
   }

   public boolean isClosed() {
      return closed;
   }
}