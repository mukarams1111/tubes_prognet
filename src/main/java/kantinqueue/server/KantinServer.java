package kantinqueue.server;

import kantinqueue.common.Protocol;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Entry point server KantinQueue.
 *
 * Menjalankan:
 *   ServerSocket pada port 5555 (default)
 *   Loop accept() -> spawn Thread per koneksi (Thread-per-Client)
 *
 * Thread menerima nama "client-<id>" agar mudah dilacak di log.
 */
public class KantinServer {

   public static void main(String[] args) {
      int port = Protocol.DEFAULT_PORT;
      if (args.length >= 1) {
         try {
            port = Integer.parseInt(args[0]);
         } catch (NumberFormatException e) {
            System.err.println("Port tidak valid: " + args[0] + ", memakai default " + port);
         }
      }
      try {
         new KantinServer().start(port);
      } catch (IOException e) {
         System.err.println("Server gagal start: " + e.getMessage());
         e.printStackTrace();
      }
   }

   public void start(int port) throws IOException {
      ServerLogger log = new ServerLogger("server_log.txt", true);
      SessionManager sessions = new SessionManager();
      OrderManager orders = new OrderManager();

      java.util.List<Thread> clientThreads = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
      AtomicBoolean running = new AtomicBoolean(true);

      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         running.set(false);
         log.info("Shutdown: menutup semua client...");
         // Tutup semua socket client agar thread mereka keluar dari readUTF
         for (ClientHandler c : sessions.getAll()) {
            try {
               c.sendText("SERVER_SHUTDOWN");
            } catch (Exception ignored) {
            }
         }
         try {
            Thread.sleep(500);
         } catch (InterruptedException ignored) {
         }
         for (Thread t : new java.util.ArrayList<>(clientThreads)) {
            try {
               t.join(2000);
            } catch (InterruptedException ignored) {
            }
         }
         log.info("Shutdown selesai.");
         try {
            log.close();
         } catch (IOException ignored) {
         }
      }, "shutdown-hook"));

      try (ServerSocket serverSocket = new ServerSocket(port)) {
         log.info("KantinServer listening di port " + port);
         log.info("Menu tersedia: " + orders.getMenuSnapshot().size());

         while (running.get()) {
            try {
               Socket client = serverSocket.accept();
               int cid = sessions.nextConnectionId();
               ClientHandler handler = new ClientHandler(client, cid, sessions, orders, log);
               Thread t = new Thread(handler, "client-" + cid);
               t.setDaemon(false);
               clientThreads.add(t);
               t.start();
               log.info("[conn#" + cid + "] Thread dijalankan: " + t.getName());
            } catch (IOException e) {
               if (running.get()) {
                  log.error("Gagal accept: " + e.getMessage(), e);
               }
            }
         }
      } finally {
         log.info("Server berhenti.");
         try {
            log.close();
         } catch (IOException ignored) {
         }
      }
   }
}