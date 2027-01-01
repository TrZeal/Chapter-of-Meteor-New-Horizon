param(
    [string]$Jdk = $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Java\jdk-21.0.10' }),
    [string]$PackDir = ''
)

$ErrorActionPreference = 'Stop'
$toolsDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$project = Split-Path -Parent $toolsDir
if (-not $PackDir) {
    $workspace = Split-Path -Parent (Split-Path -Parent $project)
    $pack = Get-ChildItem -LiteralPath $workspace -Directory |
        Where-Object { $_.Name -like 'Chapter Of Meteor*' } |
        Select-Object -First 1
    if (-not $pack) { throw "Meteor pack directory not found under $workspace." }
    $PackDir = $pack.FullName
}
$PackDir = [System.IO.Path]::GetFullPath($PackDir)
$javac = Join-Path $Jdk 'bin\javac.exe'
$java = Join-Path $Jdk 'bin\java.exe'
$libraries = Join-Path $PackDir 'libraries'
$neoforgeDir = Join-Path $libraries 'net\neoforged\neoforge\21.1.268'
$neoforgeJars = Get-ChildItem -LiteralPath $neoforgeDir -Filter '*.jar' | Sort-Object Name -Descending | ForEach-Object FullName
$extraJars = Get-ChildItem -LiteralPath $libraries -Recurse -Filter '*.jar' |
    Where-Object { $_.FullName -notlike "$neoforgeDir\*" -and $_.Name -notmatch '-(slim|extra|natives-.*)\.jar$' } |
    Group-Object { Split-Path -Parent (Split-Path -Parent $_.FullName) } |
    ForEach-Object {
        ($_.Group | Sort-Object {
            $v = Split-Path -Leaf (Split-Path -Parent $_.FullName)
            ($v -split '[^0-9]+' | Where-Object { $_ -ne '' } | ForEach-Object { $_.PadLeft(8, '0') }) -join '.'
        } -Descending | Select-Object -First 1).FullName
    }
$nativeJars = Get-ChildItem -LiteralPath $libraries -Recurse -Filter '*-natives-windows*.jar' |
    Where-Object { $_.Name -notmatch 'arm64|x86\.jar$' } |
    ForEach-Object FullName
$buildDir = Join-Path $project 'build'
$apiJars = Get-ChildItem -LiteralPath $buildDir -Filter '*-api.jar' | ForEach-Object FullName
$builtJar = Get-ChildItem -LiteralPath (Join-Path $buildDir 'libs') -Filter 'CMNHcore-*.jar' | Sort-Object LastWriteTime -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $builtJar) { throw "CMNHcore jar not built yet; run build.ps1 first." }

$testOut = Join-Path $buildDir 'test-classes-m11'
if (Test-Path -LiteralPath $testOut) { Remove-Item -LiteralPath $testOut -Recurse -Force }
New-Item -ItemType Directory -Force -Path (Join-Path $testOut 'assets\minecraft\lang') | Out-Null
'{}' | Set-Content -LiteralPath (Join-Path $testOut 'assets\minecraft\lang\en_us.json') -Encoding UTF8

$cp = (@($builtJar) + $neoforgeJars + $extraJars + $nativeJars + $apiJars) -join ';'
$testSrc = Join-Path $toolsDir 'M11RegressionTest.java'

& $javac -encoding UTF-8 --release 21 -proc:none -cp $cp -d $testOut $testSrc
if ($LASTEXITCODE -ne 0) { throw "Failed to compile M11RegressionTest.java" }

$runCp = "$testOut;$cp"
& $java -cp $runCp M11RegressionTest
if ($LASTEXITCODE -ne 0) { throw "M11RegressionTest failed with exit code $LASTEXITCODE" }
