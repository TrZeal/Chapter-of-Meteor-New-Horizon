# Installs/verifies the CMNH optimization mod set from a local source instance.
# The repository stores packwiz metadata for public sources and bundles jars only when no public source can be resolved. This script is an optional local bulk-install/verify helper for the optimization set.
# Usage:
#   powershell -ExecutionPolicy Bypass -File scripts\install-optimization-mods.ps1
#   powershell -ExecutionPolicy Bypass -File scripts\install-optimization-mods.ps1 -SourceDir "D:\.minecraft\versions\AENX-0.5.1pillow\mods" -TargetDir "D:\.minecraft\versions\CMNH\mods"
#   powershell -ExecutionPolicy Bypass -File scripts\install-optimization-mods.ps1 -VerifyOnly
param(
    [string]$SourceDir = 'D:\.minecraft\versions\AENX-0.5.1pillow\mods',
    [string]$TargetDir = 'D:\.minecraft\versions\CMNH\mods',
    [switch]$VerifyOnly
)
$ErrorActionPreference = 'Stop'
$manifestPath = Join-Path (Split-Path -Parent $PSScriptRoot) 'docs\optimization-mods.json'
if (-not (Test-Path -LiteralPath $manifestPath)) { Write-Error "Manifest not found: $manifestPath"; exit 1 }
$manifest = Get-Content -LiteralPath $manifestPath -Raw -Encoding UTF8 | ConvertFrom-Json
if (-not (Test-Path -LiteralPath $TargetDir)) { New-Item -ItemType Directory -Path $TargetDir -Force | Out-Null }
$copied = 0; $ok = 0; $failed = 0
foreach ($entry in $manifest.files) {
    $name = [string]$entry.filename
    $expected = ([string]$entry.sha256).ToLowerInvariant()
    $dst = Join-Path $TargetDir $name
    $src = Join-Path $SourceDir $name
    $needCopy = $true
    if (Test-Path -LiteralPath $dst) {
        $actual = (Get-FileHash -LiteralPath $dst -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($actual -eq $expected) { $needCopy = $false; $ok++; Write-Host "[OK]   $name" }
        elseif ($VerifyOnly) { $failed++; Write-Host "[FAIL] $name (sha256 mismatch)"; continue }
        else { Write-Host "[FIX]  $name (sha256 mismatch, replacing)" }
    } elseif ($VerifyOnly) {
        $failed++; Write-Host "[MISS] $name"; continue
    }
    if ($needCopy) {
        if (-not (Test-Path -LiteralPath $src)) { $failed++; Write-Host "[FAIL] $name (missing in source: $src)"; continue }
        if (-not $VerifyOnly) {
            Copy-Item -LiteralPath $src -Destination $dst -Force
            $actual = (Get-FileHash -LiteralPath $dst -Algorithm SHA256).Hash.ToLowerInvariant()
            if ($actual -ne $expected) { $failed++; Write-Host "[FAIL] $name (source hash mismatch)"; continue }
            $copied++; $ok++
            Write-Host "[COPY] $name"
        }
    }
}
Write-Host ("Summary: ok={0} copied={1} failed={2} total={3}" -f $ok, $copied, $failed, $manifest.files.Count)
if ($failed -gt 0) { exit 1 }
exit 0
