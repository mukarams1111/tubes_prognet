<#
.SYNOPSIS
    Uji TOGGLE_STOCK: register sebagai KASIR, buang MENU_DATA, kirim perintah.

.PARAMETER Habis
    Jika di-set, tandai menu HABIS. Jika tidak, tandai menu TERSEDIA.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts/test-toggle-stock.ps1 -MenuId M01 -Habis

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts/test-toggle-stock.ps1 -MenuId M01
#>
param(
    [string]$Host_ = "127.0.0.1",
    [int]$Port = 5555,
    [string]$MenuId = "M01",
    [switch]$Habis
)

$client = New-Object System.Net.Sockets.TcpClient($Host_, $Port)
$stream = $client.GetStream()
$stream.ReadTimeout = 5000

function Write-UTF($s, [string]$text) {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($text)
    $len = [BitConverter]::GetBytes([uint16]$bytes.Length); [Array]::Reverse($len)
    $s.Write($len, 0, 2); $s.Write($bytes, 0, $bytes.Length); $s.Flush()
}
function Read-UTF($s) {
    $lenBytes = New-Object byte[] 2
    $read = 0
    while ($read -lt 2) { $n = $s.Read($lenBytes, $read, 2 - $read); if ($n -le 0) { throw "EOF" }; $read += $n }
    [Array]::Reverse($lenBytes); $len = [BitConverter]::ToUInt16($lenBytes, 0)
    $buf = New-Object byte[] $len; $read = 0
    while ($read -lt $len) { $n = $s.Read($buf, $read, $len - $read); if ($n -le 0) { throw "EOF" }; $read += $n }
    return [System.Text.Encoding]::UTF8.GetString($buf)
}
function Read-Int32($s) {
    $buf = New-Object byte[] 4; $read = 0
    while ($read -lt 4) { $n = $s.Read($buf, $read, 4 - $read); if ($n -le 0) { throw "EOF" }; $read += $n }
    [Array]::Reverse($buf); return [BitConverter]::ToInt32($buf, 0)
}

$flag = if ($Habis.IsPresent) { "false" } else { "true" }

Write-UTF $stream "REGISTER|KASIR|Kasir-2"
Write-Host "[*] Terhubung sebagai Kasir-2"

# Buang MENU_DATA sampai MENU_DATA_END
while ($true) {
    $h = Read-UTF $stream
    if ($h -eq "MENU_DATA_END") { break }
    if ($h.StartsWith("MENU_DATA|")) {
        $len = Read-Int32 $stream
        if ($len -gt 0) {
            $buf = New-Object byte[] $len
            $read = 0
            while ($read -lt $len) {
                $n = $stream.Read($buf, $read, $len - $read)
                if ($n -le 0) { throw "EOF" }
                $read += $n
            }
        }
    }
}
Write-Host "[*] Menu dibuang, lanjut kirim TOGGLE_STOCK"

Start-Sleep -Milliseconds 100
Write-UTF $stream "TOGGLE_STOCK|$MenuId|$flag"
Write-Host "[>] TOGGLE_STOCK|$MenuId|$flag"

# Baca balasan STOCK_UPDATED (server broadcast ke semua client, termasuk diri sendiri)
try {
    $resp = Read-UTF $stream
    Write-Host "[<] $resp"
} catch {
    Write-Host "[*] Tidak ada balasan langsung (normal)"
}

$client.Close()
Write-Host "[*] Selesai."