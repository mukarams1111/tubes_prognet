param(
    [string]$Host_ = "127.0.0.1",
    [int]$Port = 5555,
    [string]$Role = "PEMBELI",
    [string]$Identifier = "Meja-05",
    [int]$TimeoutMs = 5000
)

$client = New-Object System.Net.Sockets.TcpClient($Host_, $Port)
$stream = $client.GetStream()
$stream.ReadTimeout = $TimeoutMs

function Write-UTF($s, [string]$text) {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($text)
    $len = [BitConverter]::GetBytes([uint16]$bytes.Length); [Array]::Reverse($len)
    $s.Write($len, 0, 2); $s.Write($bytes, 0, $bytes.Length); $s.Flush()
}

function Read-UTF($s) {
    $lenBytes = New-Object byte[] 2
    $s.Read($lenBytes, 0, 2) | Out-Null
    [Array]::Reverse($lenBytes); $len = [BitConverter]::ToUInt16($lenBytes, 0)
    $buf = New-Object byte[] $len; $read = 0
    while ($read -lt $len) {
        $n = $s.Read($buf, $read, $len - $read)
        if ($n -le 0) { throw "EOF saat baca UTF" }
        $read += $n
    }
    return [System.Text.Encoding]::UTF8.GetString($buf)
}

function Read-Int32($s) {
    $buf = New-Object byte[] 4; $read = 0
    while ($read -lt 4) {
        $n = $s.Read($buf, $read, 4 - $read)
        if ($n -le 0) { throw "EOF saat baca Int32" }
        $read += $n
    }
    [Array]::Reverse($buf)
    return [BitConverter]::ToInt32($buf, 0)
}

Write-Host "[*] Terhubung ke $Host_`:$Port"
Write-UTF $stream "REGISTER|$Role|$Identifier"
Write-Host "[>] REGISTER|$Role|$Identifier"

$menuCount = 0
while ($true) {
    $header = Read-UTF $stream
    Write-Host "[<] $header"
    if ($header -eq "MENU_DATA_END") {
        Write-Host "[*] Menu selesai. Total: $menuCount item."
        break
    }
    if ($header.StartsWith("MENU_DATA|")) {
        $imgLen = Read-Int32 $stream
        if ($imgLen -gt 0) {
            $img = New-Object byte[] $imgLen
            $read = 0
            while ($read -lt $imgLen) {
                $n = $stream.Read($img, $read, $imgLen - $read)
                if ($n -le 0) { throw "EOF saat baca gambar" }
                $read += $n
            }
        }
        Write-Host "     -> payload gambar: $imgLen bytes"
        $menuCount++
    }
}

if ($Role -eq "PEMBELI") {
    Write-Host ""
    Write-Host "[*] Mengirim pesanan uji..."
    $orderFrame = "CREATE_ORDER|$Identifier|M01:2,M04:1|tidak pedas|35000"
    Write-UTF $stream $orderFrame
    Write-Host "[>] $orderFrame"

    $resp = Read-UTF $stream
    Write-Host "[<] $resp"
}

Write-Host ""
Write-Host "[*] Selesai. Menutup koneksi."
$client.Close()