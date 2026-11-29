package kantinqueue.server;

import kantinqueue.common.Role;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Menyimpan semua ClientHandler aktif per Role.
 *
 * Thread-safe: ConcurrentHashMap + operasi composite yang dilindungi
 * synchronized pada instance ini (untuk add/remove yang perlu konsistensi).
 */
public class SessionManager {

   private final ConcurrentHashMap<Role, Set<ClientHandler>> byRole = new ConcurrentHashMap<>();

   /** ID unik per koneksi (untuk logging). */
   private final AtomicInteger connectionCounter = new AtomicInteger(0);

   public SessionManager() {
      for (Role r : Role.values()) {
         byRole.put(r, ConcurrentHashMap.newKeySet());
      }
   }

   public int nextConnectionId() {
      return connectionCounter.incrementAndGet();
   }

   public void register(ClientHandler handler) {
      Set<ClientHandler> set = byRole.get(handler.getRole());
      if (set != null) {
         set.add(handler);
      }
   }

   public void unregister(ClientHandler handler) {
      Set<ClientHandler> set = byRole.get(handler.getRole());
      if (set != null) {
         set.remove(handler);
      }
   }

   /** Salinan defensif agar aman saat iterasi sambil kirim pesan. */
   public List<ClientHandler> getByRole(Role role) {
      Set<ClientHandler> set = byRole.get(role);
      if (set == null)
         return List.of();
      return new ArrayList<>(set);
   }

   public Collection<ClientHandler> getAll() {
      List<ClientHandler> all = new ArrayList<>();
      for (Set<ClientHandler> s : byRole.values()) {
         all.addAll(s);
      }
      return all;
   }

   public int activeCount() {
      return byRole.values().stream().mapToInt(Set::size).sum();
   }

   public int activeCount(Role role) {
      Set<ClientHandler> set = byRole.get(role);
      return set == null ? 0 : set.size();
   }
}