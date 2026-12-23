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
$ae2 = Get-ChildItem -LiteralPath $modsDir -Filter '*appliedenergistics2-*.jar' |
    Where-Object { $_.Name -notmatch '(sources|javadoc)' } |
    Select-Object -First 1
if (-not $ae2) {
    throw "AE2 jar not found in $modsDir."
}
$jade = Get-ChildItem -LiteralPath $modsDir -Filter '*.jar' |
    Where-Object { $_.Name -like '*Jade-1.21.1-NeoForge-*' -and $_.Name -notlike '*JadeAddons*' } |
    Select-Object -First 1
if (-not $jade) {
    throw "Jade 1.21.1 NeoForge jar not found in $modsDir (needed to compile the optional integration)."
}
$buildDir = Join-Path $project 'build'
# The installed Jade file name starts with "[玉 🔍] ". On Windows, javac cannot
# reliably consume that emoji in a command-line classpath, so compile against
# an ASCII-path copy of the very same jar. It is a compile-time dependency only.
$jadeCompileJar = Join-Path $buildDir 'jade-api.jar'
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null
Copy-Item -LiteralPath $jade.FullName -Destination $jadeCompileJar -Force
$avaritia = Get-ChildItem -LiteralPath $modsDir -Filter '*Re-Avaritia-neoforge-*.jar' |
    Where-Object { $_.Name -notmatch '(sources|javadoc)' } |
    Select-Object -First 1
if (-not $avaritia) {
    throw "Re-Avaritia jar not found in $modsDir (needed to compile the cosmic tint model loader)."
}
$avaritiaCompileJar = Join-Path $buildDir 'avaritia-api.jar'
Copy-Item -LiteralPath $avaritia.FullName -Destination $avaritiaCompileJar -Force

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

$classpath = (($neoforgeJars + $extraJars + $ae2.FullName + $jadeCompileJar + $avaritiaCompileJar) -join ';')

$build = $buildDir
$classes = Join-Path $build 'classes'
$libs = Join-Path $build 'libs'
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

Write-Host "Compiling $($javaFiles.Count) Java files against NeoForge 21.1.268, $($ae2.Name) and $($jade.Name)..."
$previousEap = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
$compileOutput = & $javac @javacArgs 2>&1
$compileExit = $LASTEXITCODE
$ErrorActionPreference = $previousEap
$compileOutput | Set-Content -LiteralPath (Join-Path $build 'javac.log') -Encoding UTF8
if ($compileOutput) { $compileOutput | Write-Host }
if ($compileExit -ne 0) {
    throw "javac failed with exit code $compileExit. See build\javac.log"
}

Copy-Item -Path (Join-Path $project 'src\main\resources\*') -Destination $classes -Recurse -Force

$versionMatch = Select-String -LiteralPath (Join-Path $project 'src\main\resources\META-INF\neoforge.mods.toml') `
    -Pattern '^version\s*=\s*"([^"]+)"' | Select-Object -First 1
if (-not $versionMatch) { throw 'Cannot read version from neoforge.mods.toml.' }
$version = $versionMatch.Matches[0].Groups[1].Value
Get-ChildItem -LiteralPath $libs -Filter 'CMNHcore-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
Get-ChildItem -LiteralPath $libs -Filter 'simcreative-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
$outJar = Join-Path $libs "CMNHcore-$version.jar"
if (Test-Path -LiteralPath $outJar) { Remove-Item -LiteralPath $outJar -Force }
Push-Location $build
try {
    & $jar --create --file $outJar -C $classes .
    if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }
} finally {
    Pop-Location
}
Write-Host "Built $outJar"
Write-Host ("Size: {0:N0} bytes" -f (Get-Item -LiteralPath $outJar).Length)
