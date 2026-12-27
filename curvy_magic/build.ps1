param(
    [string]$Jdk = $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Java\jdk-21.0.10' }),
    [string]$PackDir = ''
)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $MyInvocation.MyCommand.Path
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
$jar = Join-Path $Jdk 'bin\jar.exe'
if (-not (Test-Path -LiteralPath $javac)) { throw "javac not found at $javac." }
if (-not (Test-Path -LiteralPath $jar)) { throw "jar tool not found at $jar." }

$libraries = Join-Path $PackDir 'libraries'
$versionDir = Get-ChildItem -LiteralPath (Join-Path $PackDir 'versions') -Directory |
    Where-Object { $_.Name -like 'Chapter Of Meteor*' } |
    Select-Object -First 1
if (-not $versionDir) { throw "Instance directory not found under $PackDir\versions." }
$modsDir = Join-Path $versionDir.FullName 'mods'

$curvy = Get-ChildItem -LiteralPath $modsDir -Filter 'curvy_pipes-*.jar' | Select-Object -First 1
$botania = Get-ChildItem -LiteralPath $modsDir -Filter 'botania-*.jar' | Select-Object -First 1
$ars = Get-ChildItem -LiteralPath $modsDir -Filter '*ars_nouveau-*.jar' | Select-Object -First 1
$gecko = Get-ChildItem -LiteralPath $modsDir -Filter '*geckolib-*.jar' | Select-Object -First 1
$jade = Get-ChildItem -LiteralPath $modsDir -Filter '*Jade-*.jar' | Where-Object { $_.Name -notlike '*JadeAddons*' } | Select-Object -First 1
$mbd2 = Get-ChildItem -LiteralPath $modsDir -Filter '*Multiblocked2-*.jar' | Select-Object -First 1
$ldlib2 = Get-ChildItem -LiteralPath $modsDir -Filter '*ldlib2-*.jar' | Select-Object -First 1
$pnc = Get-ChildItem -LiteralPath $modsDir -Filter '*pneumaticcraft-repressurized-*.jar' | Select-Object -First 1
$arcanegrid = Get-ChildItem -LiteralPath $modsDir -Filter 'arcanegrid-*.jar' | Select-Object -First 1
$jei = Get-ChildItem -LiteralPath $modsDir -Filter '*jei-*.jar' | Select-Object -First 1
$portaltransform = Get-ChildItem -LiteralPath $modsDir -Filter '*portaltransform-*.jar' | Select-Object -First 1
$simcreativeBuilt = Get-ChildItem -LiteralPath (Join-Path (Split-Path -Parent $project) 'simcreative\build\libs') -Filter 'CMNHcore-*.jar' -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | Select-Object -First 1
$simcreative = if ($simcreativeBuilt) { $simcreativeBuilt } else { Get-ChildItem -LiteralPath $modsDir -Filter 'CMNHcore-*.jar' | Sort-Object Name -Descending | Select-Object -First 1 }
if (-not $curvy) { throw "curvy_pipes jar not found in $modsDir." }
if (-not $botania) { throw "botania jar not found in $modsDir." }
if (-not $ars) { throw "ars_nouveau jar not found in $modsDir." }
if (-not $gecko) { throw "geckolib jar not found in $modsDir." }
if (-not $jade) { throw "Jade jar not found in $modsDir." }
if (-not $mbd2) { throw "Multiblocked2 jar not found in $modsDir." }
if (-not $ldlib2) { throw "ldlib2 jar not found in $modsDir." }
if (-not $pnc) { throw "pneumaticcraft-repressurized jar not found in $modsDir." }
if (-not $arcanegrid) { throw "arcanegrid jar not found in $modsDir." }
if (-not $jei) { throw "jei jar not found in $modsDir." }
if (-not $portaltransform) { throw "portaltransform jar not found in $modsDir." }
if (-not $simcreative) { throw "CMNHcore jar not found in simcreative\build\libs or $modsDir." }

$buildDir = Join-Path $project 'build'
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null
# Copy to ASCII paths so javac on Windows handles non-ASCII brackets cleanly
$curvyApi = Join-Path $buildDir 'curvy-pipes-api.jar'
$botaniaApi = Join-Path $buildDir 'botania-api.jar'
$arsApi = Join-Path $buildDir 'ars-nouveau-api.jar'
$geckoApi = Join-Path $buildDir 'geckolib-api.jar'
$jadeApi = Join-Path $buildDir 'jade-api.jar'
$mbd2Api = Join-Path $buildDir 'mbd2-api.jar'
$ldlib2Api = Join-Path $buildDir 'ldlib2-api.jar'
$pncApi = Join-Path $buildDir 'pnc-api.jar'
$arcanegridApi = Join-Path $buildDir 'arcanegrid-api.jar'
$jeiApi = Join-Path $buildDir 'jei-api.jar'
$ptApi = Join-Path $buildDir 'portaltransform-api.jar'
$cmnhCoreApi = Join-Path $buildDir 'cmnhcore-api.jar'
function Sync-ApiJar($srcFile, $dstPath) {
    if (-not (Test-Path -LiteralPath $dstPath) -or (Get-Item -LiteralPath $dstPath).Length -ne $srcFile.Length) {
        Copy-Item -LiteralPath $srcFile.FullName -Destination $dstPath -Force
    }
}
Sync-ApiJar $curvy $curvyApi
Sync-ApiJar $botania $botaniaApi
Sync-ApiJar $ars $arsApi
Sync-ApiJar $gecko $geckoApi
Sync-ApiJar $jade $jadeApi
Sync-ApiJar $mbd2 $mbd2Api
Sync-ApiJar $ldlib2 $ldlib2Api
Sync-ApiJar $pnc $pncApi
Sync-ApiJar $arcanegrid $arcanegridApi
Sync-ApiJar $jei $jeiApi
Sync-ApiJar $portaltransform $ptApi
Sync-ApiJar $simcreative $cmnhCoreApi

$neoforgeDir = Join-Path $libraries 'net\neoforged\neoforge\21.1.268'
$neoforgeJars = Get-ChildItem -LiteralPath $neoforgeDir -Filter '*.jar' |
    Sort-Object Name -Descending |
    ForEach-Object FullName
if ($neoforgeJars.Count -eq 0) { throw "NeoForge 21.1.268 jars not found in $neoforgeDir." }

$extraJars = Get-ChildItem -LiteralPath $libraries -Recurse -Filter '*.jar' |
    Where-Object {
        $_.FullName -notlike "$neoforgeDir\*" -and
        $_.Name -notmatch '-(slim|extra)\.jar$'
    } |
    ForEach-Object FullName

$classpath = (($neoforgeJars + $extraJars + $curvyApi + $botaniaApi + $arsApi + $geckoApi + $jadeApi + $mbd2Api + $ldlib2Api + $pncApi + $arcanegridApi + $jeiApi + $ptApi + $cmnhCoreApi) -join ';')

$classes = Join-Path $buildDir 'classes'
$libs = Join-Path $buildDir 'libs'
if (Test-Path -LiteralPath $classes) {
    Remove-Item -LiteralPath $classes -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $classes, $libs | Out-Null

$javaFiles = Get-ChildItem -LiteralPath (Join-Path $project 'src\main\java') -Recurse -Filter '*.java' |
    ForEach-Object FullName
$javacArgs = @(
    '-encoding', 'UTF-8',
    '--release', '21',
    '-proc:none',
    '-nowarn',
    '-cp', $classpath,
    '-d', $classes
) + $javaFiles

Write-Host "Compiling $($javaFiles.Count) Java files against NeoForge 21.1.268, $($curvy.Name), $($botania.Name), $($ars.Name)..."
$previousEap = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
$compileOutput = & $javac @javacArgs 2>&1
$compileExit = $LASTEXITCODE
$ErrorActionPreference = $previousEap
$compileOutput | Set-Content -LiteralPath (Join-Path $buildDir 'javac.log') -Encoding UTF8
if ($compileOutput) { $compileOutput | Write-Host }
if ($compileExit -ne 0) {
    throw "javac failed with exit code $compileExit. See build\javac.log"
}

Copy-Item -Path (Join-Path $project 'src\main\resources\*') -Destination $classes -Recurse -Force

$versionMatch = Select-String -LiteralPath (Join-Path $project 'src\main\resources\META-INF\neoforge.mods.toml') `
    -Pattern '^version\s*=\s*"([^"]+)"' | Select-Object -First 1
if (-not $versionMatch) { throw 'Cannot read version from neoforge.mods.toml.' }
$version = $versionMatch.Matches[0].Groups[1].Value
Get-ChildItem -LiteralPath $libs -Filter 'CurvyMagic-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
$outJar = Join-Path $libs "CurvyMagic-$version.jar"
if (Test-Path -LiteralPath $outJar) { Remove-Item -LiteralPath $outJar -Force }

Push-Location $buildDir
try {
    & $jar --create --file $outJar -C $classes .
    if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }
} finally {
    Pop-Location
}
Write-Host "Built $outJar"
Write-Host ("Size: {0:N0} bytes" -f (Get-Item -LiteralPath $outJar).Length)
