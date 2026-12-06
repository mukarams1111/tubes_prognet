param(
    [string]$Host_ = "127.0.0.1",
    [int]$Port = 5555,
    [string]$OrderId = "ORD-1",
    [ValidateSet("cook","ready")]
    [string]$Action = "cook"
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
    $lenBytes = New-Object byte[] 2; $s.Read($lenBytes, 0, 2) | Out-Null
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

Write-UTF $stream "REGISTER|DAPUR|Dapur-2"
while ($true) {
    $h = Read-UTF $stream
    if ($h -eq "MENU_DATA_END") { break }
    $len = Read-Int32 $stream
    if ($len -gt 0) { $buf = New-Object byte[] $len; $stream.Read($buf, 0, $len) | Out-Null }
}
Start-Sleep -Milliseconds 100

$status = if ($Action -eq "cook") { "SEDANG_DIMASAK" } else { "SIAP_DIAMBIL" }
Write-UTF $stream "UPDATE_COOK_STATUS|$OrderId|$status"
Write-Host "[>] UPDATE_COOK_STATUS|$OrderId|$status"
$resp = Read-UTF $stream
Write-Host "[<] $resp"
$client.Close()