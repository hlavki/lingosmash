<#
.SYNOPSIS
    On Windows: makes the Windows distribution's application with jpackage, and its zip.

.DESCRIPTION
    make-dist-windows.sh (on Linux) prepares app-build\ in the distribution: the jar (with the window's renderer
    for Windows), a Java runtime for it, llama.cpp's libraries and the version. jpackage, which only makes
    launchers for the platform it runs on, makes one application of them here, with two launchers on one
    runtime: lingosmash.exe, the command line (a console program), and lingosmash-ui.exe, the window. They go to
    the top of the distribution, app-build\ is removed, and the distribution is zipped.

        scripts\package-windows.ps1 [-Dist dist\lingosmash-windows-x64]

    jpackage is taken from JAVA_HOME (a JDK 25 or newer).
#>
param([string] $Dist = (Join-Path $PSScriptRoot '..\dist\lingosmash-windows-x64'))
$ErrorActionPreference = 'Stop'

$Dist = (Resolve-Path $Dist).Path
$build = Join-Path $Dist 'app-build'
if (-not (Test-Path (Join-Path $build 'runtime'))) { throw "$build has no runtime: run make-dist-windows.sh first" }
$appVersion = (Get-Content (Join-Path $build 'app-version') -TotalCount 1).Trim()
$jpackage = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\jpackage.exe' } else { 'jpackage' }

# the window: the second launcher, without a console
$window = Join-Path $build 'lingosmash-ui.properties'
Set-Content -Path $window -Encoding ascii -Value @('main-class=eu.hlavki.lingosmash.ui.UiMainKt', 'win-console=false')

$out = Join-Path $build 'out'
# '$APPDIR' is for jpackage's launchers, which replace it with app\: the folder above it holds native\. The
# encodings: Java takes the console's code page for its own messages at the start, before lingosmash sets UTF-8.
& $jpackage --type app-image --dest $out --name lingosmash --app-version $appVersion `
    --description 'LingoSmash: desktop translation, without the friction' --vendor LingoSmash `
    --runtime-image (Join-Path $build 'runtime') --input (Join-Path $build 'input') `
    --main-jar lingosmash-ui.jar --main-class eu.hlavki.lingosmash.MainKt --win-console `
    --add-launcher "lingosmash-ui=$window" --app-content (Join-Path $build 'content\native') `
    --java-options '--enable-native-access=ALL-UNNAMED' --java-options '--sun-misc-unsafe-memory-access=allow' `
    --java-options '-Dlingosmash.home=$APPDIR\..' `
    --java-options '-Dstdout.encoding=UTF-8' --java-options '-Dstderr.encoding=UTF-8'
if ($LASTEXITCODE -ne 0) { throw "jpackage failed ($LASTEXITCODE)" }

$app = Join-Path $out 'lingosmash'
# where lingosmash.home points: app\.. must hold native\lib
foreach ($file in @('lingosmash.exe', 'lingosmash-ui.exe', 'app\lingosmash-ui.jar', 'native\lib\llama.dll')) {
    if (-not (Test-Path (Join-Path $app $file))) { throw "jpackage's application has no $file" }
}
Get-ChildItem $app | Move-Item -Destination $Dist
Remove-Item -Recurse -Force $build

$zip = "$Dist.zip"
if (Test-Path $zip) { Remove-Item $zip }
# the distribution's folder at the top, and / in the names, as unzip on Linux expects
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory($Dist, $zip, [IO.Compression.CompressionLevel]::Optimal, $true)
"package-windows: $Dist, $zip"
