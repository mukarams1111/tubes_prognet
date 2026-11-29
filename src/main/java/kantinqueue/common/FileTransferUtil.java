package kantinqueue.common;

import java.io.*;

/**
 * Utilitas transfer biner (gambar) untuk stream DataInput/DataOutputStream.
 * Digunakan baik oleh server (kirim gambar) maupun client (terima gambar).
 */
public final class FileTransferUtil {

   private FileTransferUtil() {
   }

   /** Baca seluruh file menjadi byte[]. */
   public static byte[] readFile(String path) throws IOException {
      try (FileInputStream fis = new FileInputStream(path)) {
         return fis.readAllBytes();
      }
   }

   /** Kirim payload biner setelah header UTF sudah dikirim. */
   public static void writePayload(DataOutputStream dos, byte[] data) throws IOException {
      dos.writeInt(data.length);
      dos.write(data);
      dos.flush();
   }

   /** Baca payload biner; panjang maksimum di-guard agar tidak OOM. */
   public static byte[] readPayload(DataInputStream dis, int maxBytes) throws IOException {
      int len = dis.readInt();
      if (len < 0 || len > maxBytes) {
         throw new IOException("Ukuran payload tidak valid: " + len);
      }
      byte[] buf = new byte[len];
      dis.readFully(buf);
      return buf;
   }
}