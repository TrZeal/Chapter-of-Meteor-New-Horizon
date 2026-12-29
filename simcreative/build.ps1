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
if (-not (Test-Path -LiteralPath $javac)) {
    throw "javac not found at $javac. Pass -Jdk <JDK 21 directory>."
}
if (-not (Test-Path -LiteralPath $jar)) {
    throw "jar tool not found at $jar."
}

$libraries = Join-Path $PackDir 'libraries'
$versionDir = Get-ChildItem -LiteralPath (Join-Path $PackDir 'versions') -Directory |
    Where-Object { $_.Name -like 'Chapter Of Meteor*' } |
    Select-Object -First 1
if (-not $versionDir) { throw "Instance directory not found under $PackDir\versions." }
$modsDir = Join-Path $versionDir.FullName 'mods'

$buildDir = Join-Path $project 'build'
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null

function Find-ModJar([string]$Filter, [string]$ExcludeRegex = '(sources|javadoc)') {
    $found = Get-ChildItem -LiteralPath $modsDir -Filter $Filter |
        Where-Object { -not $ExcludeRegex -or $_.Name -notmatch $ExcludeRegex } |
        Select-Object -First 1
    if (-not $found) { throw "Required mod jar matching '$Filter' not found in $modsDir." }
    return $found
}

function Sync-ApiJar($srcFile, $dstPath) {
    if (-not (Test-Path -LiteralPath $dstPath) -or (Get-Item -LiteralPath $dstPath).Length -ne $srcFile.Length) {
        Copy-Item -LiteralPath $srcFile.FullName -Destination $dstPath -Force
    }
}

$avaritia = Find-ModJar '*Re-Avaritia-neoforge-*.jar'
$jade = Find-ModJar '*Jade-1.21.1-NeoForge-*.jar' '(sources|javadoc|JadeAddons)'
$curvy = Find-ModJar 'curvy_pipes-*.jar'
$botania = Find-ModJar 'botania-*.jar'
$ars = Find-ModJar '*ars_nouveau-*.jar'
$gecko = Find-ModJar '*geckolib-*.jar'
$mbd2 = Find-ModJar '*Multiblocked2-*.jar'
$ldlib2 = Find-ModJar '*ldlib2-*.jar'
$pnc = Find-ModJar '*pneumaticcraft-repressurized-*.jar'
$jei = Find-ModJar '*jei-*.jar'
$portaltransform = Find-ModJar '*portaltransform-*.jar'
$sbackpacks = Find-ModJar '*sophisticatedbackpacks-*.jar'
$score = Find-ModJar '*sophisticatedcore-*.jar'
$l2artifacts = Find-ModJar 'l2artifacts-*.jar'
$l2library = Find-ModJar 'l2library-*.jar'
$curios = Find-ModJar 'curios-neoforge-*.jar'

$vendorArcaneGrid = Get-Item -LiteralPath (Join-Path $project 'vendor\arcanegrid-1.0.1.jar') -ErrorAction Stop

$apiPairs = @(
    @($avaritia, 'avaritia-api.jar'),
    @($jade, 'jade-api.jar'),
    @($curvy, 'curvy-pipes-api.jar'),
    @($botania, 'botania-api.jar'),
    @($ars, 'ars-nouveau-api.jar'),
    @($gecko, 'geckolib-api.jar'),
    @($mbd2, 'mbd2-api.jar'),
    @($ldlib2, 'ldlib2-api.jar'),
    @($pnc, 'pnc-api.jar'),
    @($jei, 'jei-api.jar'),
    @($portaltransform, 'portaltransform-api.jar'),
    @($sbackpacks, 'sophisticatedbackpacks-api.jar'),
    @($score, 'sophisticatedcore-api.jar'),
    @($l2artifacts, 'l2artifacts-api.jar'),
    @($l2library, 'l2library-api.jar'),
    @($curios, 'curios-api.jar'),
    @($vendorArcaneGrid, 'arcanegrid-api.jar')
)
$apiJars = @()
foreach ($pair in $apiPairs) {
    $dst = Join-Path $buildDir $pair[1]
    Sync-ApiJar $pair[0] $dst
    $apiJars += $dst
}

$neoforgeDir = Join-Path $libraries 'net\neoforged\neoforge\21.1.268'
$neoforgeJars = Get-ChildItem -LiteralPath $neoforgeDir -Filter '*.jar' |
    Sort-Object Name -Descending |
    ForEach-Object FullName
if ($neoforgeJars.Count -eq 0) {
    throw "NeoForge 21.1.268 jars not found in $neoforgeDir."
}

$extraJars = Get-ChildItem -LiteralPath $libraries -Recurse -Filter '*.jar' |
    Where-Object {
        $_.FullName -notlike "$neoforgeDir\*" -and
        $_.Name -notmatch '-(slim|extra)\.jar$'
    } |
    ForEach-Object FullName

$classpath = (($neoforgeJars + $extraJars + $apiJars) -join ';')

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

Write-Host "Compiling $($javaFiles.Count) unified CMNHcore Java files against NeoForge 21.1.268 + mod APIs..."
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

# Bundle Arcane Grid via NeoForge official Jar-in-Jar
$jarjarDir = Join-Path $classes 'META-INF\jarjar'
New-Item -ItemType Directory -Force -Path $jarjarDir | Out-Null
Copy-Item -LiteralPath $vendorArcaneGrid.FullName -Destination (Join-Path $jarjarDir 'arcanegrid-1.0.1.jar') -Force

$versionMatch = Select-String -LiteralPath (Join-Path $project 'src\main\resources\META-INF\neoforge.mods.toml') `
    -Pattern '^version\s*=\s*"([^"]+)"' | Select-Object -First 1
if (-not $versionMatch) { throw 'Cannot read version from neoforge.mods.toml.' }
$version = $versionMatch.Matches[0].Groups[1].Value
Get-ChildItem -LiteralPath $libs -Filter 'CMNHcore-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
Get-ChildItem -LiteralPath $libs -Filter 'simcreative-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
$outJar = Join-Path $libs "CMNHcore-$version.jar"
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
