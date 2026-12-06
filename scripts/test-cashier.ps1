<#
.SYNOPSIS
    Skrip uji kasir KantinQueue.

.PARAMETER Action
    verify (default) atau cancel.

.PARAMETER OrderId
    ID pesanan, mis. ORD-1.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts/test-cashier.ps1 -OrderId ORD-1
#>
param(
    [string]$Host_ = "127.0.0.1",
    [int]$Port = 5555,
    [string]$Identifier = "Kasir-1",
    [ValidateSet("verify", "cancel")]
    [string]$Action = "verify",
    [string]$OrderId = "ORD-1",
    [int]$TimeoutMs = 5000
)

function Write-UTF($s, [string]$text) {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($text)
    $len = [BitConverter]::GetBytes([uint16]$bytes.Length)
    [Array]::Reverse($len)
    $s.Write($len, 0, 2)
    $s.Write($bytes, 0, $bytes.Length)
    $s.Flush()
}

function Read-UTF($s) {
    $lenBytes = New-Object byte[] 2
    $read = 0
    while ($read -lt 2) {
        $n = $s.Read($lenBytes, $read, 2 - $read)
        if ($n -le 0) { throw "EOF baca panjang UTF" }
        $read += $n
    }
    [Array]::Reverse($lenBytes)
    $len = [BitConverter]::ToUInt16($lenBytes, 0)
    $buf = New-Object byte[] $len
    $read = 0
    while ($read -lt $len) {
        $n = $s.Read($buf, $read, $len - $read)
        if ($n -le 0) { throw "EOF baca UTF" }
        $read += $n
    }
    return [System.Text.Encoding]::UTF8.GetString($buf)
}

function Read-Int32($s) {
    $buf = New-Object byte[] 4
    $read = 0
    while ($read -lt 4) {
        $n = $s.Read($buf, $read, 4 - $read)
        if ($n -le 0) { throw "EOF baca Int32" }
        $read += $n
    }
    [Array]::Reverse($buf)
    return [BitConverter]::ToInt32($buf, 0)
}

function Skip-Payload($s, [int]$len) {
    $remaining = $len
    $buf = New-Object byte[] 4096
    while ($remaining -gt 0) {
        $chunk = [Math]::Min(4096, $remaining)
        $n = $s.Read($buf, 0, $chunk)
        if ($n -le 0) { throw "EOF baca payload" }
        $remaining -= $n
    }
}

$client = New-Object System.Net.Sockets.TcpClient($Host_, $Port)
$stream = $client.GetStream()
$stream.ReadTimeout = $TimeoutMs

Write-Host "[*] Terhubung ke ${Host_}:${Port} sebagai ${Identifier}"
Write-UTF $stream "REGISTER|KASIR|$Identifier"
Write-Host "[>] REGISTER|KASIR|$Identifier"

$menuCount = 0
while ($true) {
    $header = Read-UTF $stream
    if ($header -eq "MENU_DATA_END") {
        Write-Host "[*] Menu selesai diterima ($menuCount item). Lanjut ke aksi."
        break
    }
    if ($header.StartsWith("MENU_DATA|")) {
        $imgLen = Read-Int32 $stream
        if ($imgLen -gt 0) { Skip-Payload $stream $imgLen }
        $menuCount++
    } else {
        Write-Host "[<] $header  (diabaikan)"
    }
}

Start-Sleep -Milliseconds 100

switch ($Action) {
    "verify" {
        Write-UTF $stream "VERIFY_PAYMENT|$OrderId"
        Write-Host "[>] VERIFY_PAYMENT|$OrderId"
    }
    "cancel" {
        Write-UTF $stream "CANCEL_ORDER|$OrderId"
        Write-Host "[>] CANCEL_ORDER|$OrderId"
    }
}

Write-Host "[*] Menunggu balasan broadcast dari server..."
$gotReply = $false
try {
    $resp = Read-UTF $stream
    Write-Host "[<] $resp"
    if ($resp.StartsWith("ORDER_STATUS_UPDATED|")) {
        $parts = $resp.Split("|")
        $oid = $parts[1]
        $newStatus = $parts[2]
        Write-Host "[*] OK - pesanan ${oid} berubah ke ${newStatus}"
        $gotReply = $true
    }
} catch {
    $gotReply = $false
}

if (-not $gotReply) {
    Write-Host "[*] Tidak ada balasan langsung (normal jika broadcast hanya ke client lain)."
}

Write-Host ""
Write-Host "[*] Selesai. Menutup koneksi."
$client.Close()