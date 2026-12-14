<#
.SYNOPSIS
    On Windows: makes the window of a Windows distribution with jpackage, and its zip.

.DESCRIPTION
    make-dist-windows.sh (on Linux) prepares ui-build\ in the distribution: the window's jar with the Windows
    renderer and a Java runtime for it. jpackage, which only runs on Windows, makes ui\ of them: a launcher,
    ui\lingosmash-ui.exe, with the jar and the runtime. Then the distribution is zipped again, with ui\.

        scripts\package-ui-windows.ps1 [-Dist dist\lingosmash-windows-x64]

    jpackage is taken from JAVA_HOME (a JDK 25 or newer).
#>
param([string] $Dist = (Join-Path $PSScriptRoot '..\dist\lingosmash-windows-x64'))
$ErrorActionPreference = 'Stop'

$Dist = (Resolve-Path $Dist).Path
$build = Join-Path $Dist 'ui-build'
if (-not (Test-Path (Join-Path $build 'runtime'))) { throw "$build has no runtime: run make-dist-windows.sh with the window's Windows jar" }
$appVersion = (Get-Content (Join-Path $build 'app-version') -TotalCount 1).Trim()
$jpackage = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\jpackage.exe' } else { 'jpackage' }

# '$APPDIR' is for jpackage's launcher, which replaces it with ui\app: the distribution is two levels up.
& $jpackage --type app-image --dest (Join-Path $build 'out') --name lingosmash-ui --app-version $appVersion `
    --description 'LingoSmash: desktop translation, without the friction' --vendor LingoSmash `
    --runtime-image (Join-Path $build 'runtime') --input (Join-Path $build 'input') `
    --main-jar lingosmash-ui.jar --main-class eu.hlavki.lingosmash.ui.UiMainKt `
    --java-options '--enable-native-access=ALL-UNNAMED' --java-options '-Dlingosmash.home=$APPDIR\..\..'
if ($LASTEXITCODE -ne 0) { throw "jpackage failed ($LASTEXITCODE)" }

$ui = Join-Path $Dist 'ui'
if (Test-Path $ui) { Remove-Item -Recurse -Force $ui }
Move-Item (Join-Path $build 'out\lingosmash-ui') $ui
Remove-Item -Recurse -Force $build

$zip = "$Dist.zip"
if (Test-Path $zip) { Remove-Item $zip }
# the distribution's folder at the top, and / in the names, as unzip on Linux expects
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory($Dist, $zip, [IO.Compression.CompressionLevel]::Optimal, $true)
"package-ui-windows: $ui, $zip"
