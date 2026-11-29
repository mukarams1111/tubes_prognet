package kantinqueue.server;

import java.io.BufferedWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Logger thread-safe untuk server KantinQueue.
 * Menulis ke konsol dan ke server_log.txt secara append.
 *
 * Karena beberapa ClientHandler thread bisa log bersamaan,
 * semua method disinkronkan pada instance ini.
 */
public class ServerLogger implements AutoCloseable {

   private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

   private final Writer fileWriter;
   private final boolean consoleEcho;

   public ServerLogger(String logFilePath, boolean consoleEcho) throws IOException {
      this.fileWriter = new BufferedWriter(
            new OutputStreamWriter(
                  new FileOutputStream(logFilePath, true), // append
                  StandardCharsets.UTF_8));
      this.consoleEcho = consoleEcho;
   }

   public synchronized void info(String msg) {
      write("INFO", msg, null);
   }

   public synchronized void warn(String msg) {
      write("WARN", msg, null);
   }

   public synchronized void error(String msg, Throwable t) {
      write("ERROR", msg, t);
   }

   private void write(String level, String msg, Throwable t) {
      String line = String.format("[%s] [%s] [%s] %s",
            LocalDateTime.now().format(TS_FMT),
            level,
            Thread.currentThread().getName(),
            msg);
      if (consoleEcho) {
         if ("ERROR".equals(level)) {
            System.err.println(line);
         } else {
            System.out.println(line);
         }
      }
      try {
         fileWriter.write(line);
         fileWriter.write(System.lineSeparator());
         if (t != null) {
            fileWriter.write("  caused by: " + t.getClass().getSimpleName()
                  + ": " + t.getMessage());
            fileWriter.write(System.lineSeparator());
         }
         fileWriter.flush();
      } catch (IOException ioe) {
         // Jangan jatuhkan server hanya karena log gagal
         System.err.println("ServerLogger gagal menulis: " + ioe.getMessage());
      }
   }

   @Override
   public synchronized void close() throws IOException {
      fileWriter.flush();
      fileWriter.close();
   }
}