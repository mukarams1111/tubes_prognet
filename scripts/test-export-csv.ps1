<#
.SYNOPSIS
    Verifikasi isi rekap_penjualan.csv di folder project.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts/test-export-csv.ps1
#>
param(
    [string]$CsvPath = "rekap_penjualan.csv"
)

if (-not (Test-Path $CsvPath)) {
    Write-Host "[*] File $CsvPath belum ada. Klik Ekspor di GUI Kasir dulu."
    exit 1
}

Write-Host "[*] Isi $CsvPath :"
Write-Host "============================================"
Get-Content $CsvPath | ForEach-Object { Write-Host $_ }
Write-Host "============================================"

$rows = @(Get-Content $CsvPath | Select-Object -Skip 1 | Where-Object { $_.Trim() -ne "" })
Write-Host "[*] Total baris data: $($rows.Count)"