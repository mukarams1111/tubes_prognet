# KantinQueue

Aplikasi pemesanan dan pantauan dapur kantin multi-peran berbasis **Java Socket** dengan sinkronisasi status pesanan real-time. Dibangun murni di atas `java.net.Socket`, I/O Stream, dan Multithreading Java tanpa framework web/HTTP atau database eksternal.

## Fitur

| Peran       | Kemampuan                                                                                                                                             |
| ----------- | ----------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Pembeli** | Katalog menu bergambar, keranjang dengan catatan per item, kirim pesanan, panel status real-time berwarna, riwayat semua pesanan, simpan struk `.txt` |
| **Kasir**   | Tabel antrean berwarna per status, konfirmasi lunas, batalkan pesanan, kelola stok menu, ekspor rekap harian `.csv`, total lunas live                 |
| **Dapur**   | Papan kartu FIFO, timer durasi tunggu real-time, tombol Mulai Masak / Selesai, highlight catatan khusus                                               |

**Sinkronisasi real-time:** setiap perubahan status (dibuat, lunas, dimasak, siap diambil, dibatalkan) langsung tersiar ke semua client terkait via broadcast protokol TCP.

## Tech Stack

- **Java SE 17** (`java.net.*`, `java.io.*`, `java.util.concurrent.*`, `javax.swing.*`)
- **Maven 3.9+** (build tool)
- **JUnit 5** (unit test)
- **Tanpa** framework web, WebSocket library, atau database eksternal

## Arsitektur

```
                   ┌──────────────────┐
                   │  KantinServer    │
                   │  (port 5555)     │
                   │  Thread-per-     │
                   │  Client          │
                   └────────┬─────────┘
                            │ TCP Socket
        ┌───────────────────┼───────────────────┐
        │                   │                   │
   ┌────▼────┐         ┌────▼────┐         ┌────▼────┐
   │Pembeli  │         │  Kasir  │         │  Dapur  │
   │(Swing)  │         │(Swing)  │         │(Swing)  │
   └─────────┘         └─────────┘         └─────────┘
```

**Komponen inti:**

- `common/` — Model domain (`Role`, `OrderStatus`, `MenuItem`, `Order`), protokol (`Protocol`, `ItemCodec`), util transfer (`FileTransferUtil`)
- `server/` — `KantinServer`, `ClientHandler` (Runnable per client), `SessionManager`, `OrderManager`, `ServerLogger`
- `client/` — `ClientConnection` (listener thread), `RoleLauncherUI`, `CustomerUI`, `CashierUI`, `KitchenUI`, `ui/` (komponen reusable)

## Siklus Hidup Pesanan

```
MENUNGGU_BAYAR ──(Kasir lunas)──► DIPROSES_DAPUR ──(Dapur masak)──►
SEDANG_DIMASAK ──(Dapur selesai)──► SIAP_DIAMBIL

MENUNGGU_BAYAR ──(Kasir batalkan)──► DIBATALKAN
```

## Build & Run

### Prasyarat

- **JDK 17+** — verifikasi dengan `java -version`
- **Maven 3.9+** — verifikasi dengan `mvn -version`

### Build

```bash
mvn clean package
```

Menghasilkan `target/KantinQueue-1.0.jar` (fat jar) dan `target/assets/menu_images/`.

### Jalankan

**Cara 1 — Fat jar (rekomendasi untuk demo):**

```bash
# Server (terminal 1)
scripts/run-server.bat        # Windows
scripts/run-server.sh         # macOS/Linux

# Client (terminal 2, 3, 4, ...)
scripts/run-client.bat        # Windows
scripts/run-client.sh         # macOS/Linux
```

**Cara 2 — Maven exec (untuk development):**

```bash
# Server
mvn exec:java@server

# Client
mvn exec:java@client
```

### Uji Cepat

1. Jalankan server.
2. Buka 3 client: satu sebagai **Pembeli** (`Meja-05`), satu **Kasir** (`Kasir-1`), satu **Dapur** (`Dapur-1`).
3. Di jendela Pembeli: pilih menu, isi qty, klik **Tambah**, isi catatan per baris jika perlu, klik **Kirim Pesanan**.
4. Di jendela Kasir: baris baru muncul. Klik baris → **Konfirmasi Lunas**.
5. Di jendela Dapur: kartu pesanan muncul dengan timer. Klik **Mulai Masak** lalu **Selesai**.
6. Di jendela Pembeli: panel status berubah warna mengikuti alur. Klik **Simpan Struk** untuk unduh riwayat.

## Struktur Folder

```
kantinqueue/
├── pom.xml
├── README.md
├── assets/
│   └── menu_images/            # 6 gambar menu (.png)
├── scripts/
│   ├── run-server.bat/.sh
│   ├── run-client.bat/.sh
│   ├── generate-placeholder-images.ps1
│   ├── test-client.ps1         # uji end-to-end via TcpClient
│   ├── test-cashier.ps1        # uji VERIFY_PAYMENT
│   ├── test-kitchen.ps1        # uji UPDATE_COOK_STATUS
│   ├── test-toggle-stock.ps1   # uji TOGGLE_STOCK
│   └── test-export-csv.ps1     # verifikasi rekap_penjualan.csv
├── src/
│   ├── main/java/kantinqueue/
│   │   ├── common/             # model & protokol
│   │   ├── server/             # server TCP multithreaded
│   │   └── client/             # Swing client per peran
│   └── test/java/kantinqueue/  # unit test (45+)
└── target/                     # hasil build (tidak di-commit)
```

## Protokol Jaringan

Komunikasi TCP dengan framing:

- **Teks:** `writeUTF(header)` — field dipisah `|`
- **Biner (gambar menu):** `writeUTF("MENU_DATA|...")` + `writeInt(len)` + `write(byte[])`

Perintah utama:

| Header                                            | Arah  | Keterangan                                      |
| ------------------------------------------------- | ----- | ----------------------------------------------- |
| `REGISTER\|<role>\|<id>`                          | C → S | Handshake awal                                  |
| `MENU_DATA\|...` + payload                        | S → C | Menu bergambar (diakhiri `MENU_DATA_END`)       |
| `CREATE_ORDER\|<id>\|<items>\|<catatan>\|<total>` | C → S | Pesanan baru (`items` = `id:qty[:catatan],...`) |
| `ORDER_CREATED\|...`                              | S → C | Broadcast ke Kasir & Pembeli pemilik            |
| `ORDER_SNAPSHOT\|...`                             | S → C | Snapshot saat Kasir/Dapur connect               |
| `VERIFY_PAYMENT\|<orderId>`                       | C → S | Kasir konfirmasi lunas                          |
| `UPDATE_COOK_STATUS\|<orderId>\|<status>`         | C → S | Dapur ubah status                               |
| `TOGGLE_STOCK\|<menuId>\|<bool>`                  | C → S | Kasir ubah stok                                 |
| `ORDER_STATUS_UPDATED\|<orderId>\|<status>`       | S → C | Broadcast perubahan status                      |
| `STOCK_UPDATED\|<menuId>\|<bool>`                 | S → C | Broadcast perubahan stok                        |

## Testing

```bash
mvn clean test
```

**45+ unit test** mencakup:

- Model domain (`OrderStatus`, `Order`, `MenuItem`)
- Protokol (`Protocol` sanitize/split/build, `ItemCodec` encode/decode)
- Framing test (karakter khusus di catatan)
- `OrderManager` (validasi transisi, total dihitung server, konkurensi 500 order paralel)
- `SessionManager` (register/unregister thread-safe)

## Lisensi

Tugas besar mata kuliah Pemrograman Jaringan.
