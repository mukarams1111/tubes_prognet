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
      AtomicBoolean running = new AtomicBoolean(true);

      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         running.set(false);
         log.info("Shutdown hook: menutup server...");
         try {
            log.close();
         } catch (IOException ignored) {
         }
      }));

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