<#
.SYNOPSIS
    Downloads a translation model into the models folder next to this script.

.DESCRIPTION
    .\get-model.ps1                      Hy-MT3 7B, the default model (3.9 GB)
    .\get-model.ps1 hymt3-1.8b           Hy-MT3 1.8B (1.3 GB): faster, weaker
    .\get-model.ps1 translategemma-4b    TranslateGemma 4B (2.5 GB): lingosmash.cmd needs --from with it

    An interrupted download continues where it stopped (models\<file>.part). Size and SHA-256 are
    checked before the file gets its name; a model that is there and correct is not downloaded again.
    The same models as get-model.sh of the project (a test there keeps the two lists equal).

    Windows blocks .ps1 files by default: get-model.cmd runs this script without changing that.
#>
param(
    [ValidateSet('hymt3-7b', 'hymt3-1.8b', 'translategemma-4b')]
    [string] $Model = 'hymt3-7b'
)
$ErrorActionPreference = 'Stop'

$models = @{
    'hymt3-7b' = @{
        File    = 'Hy-MT3-7B-IQ2.gguf'
        Url     = 'https://huggingface.co/tencent/Hy-MT3-7B-GGUF/resolve/main/Hy-MT3-7B-IQ2.gguf'
        Bytes   = 3868365664
        Sha256  = '78a1aea29301d7aab917ce9fe29ed22f37713ea4c2a61bd0459d307930977e50'
        Licence = 'Apache-2.0'
    }
    'hymt3-1.8b' = @{
        File    = 'Hy-MT3-1.8B-Q4_K_M.gguf'
        Url     = 'https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/main/Hy-MT3-1.8B-Q4_K_M.gguf'
        Bytes   = 1348432160
        Sha256  = 'bae6e591103654ff43ef0de7d1492f6e6df1f955505f6bb2cc52e86fc399a942'
        Licence = 'Apache-2.0'
    }
    'translategemma-4b' = @{
        File    = 'translategemma-4b-it.Q4_K_M.gguf'
        Url     = 'https://huggingface.co/mradermacher/translategemma-4b-it-GGUF/resolve/main/translategemma-4b-it.Q4_K_M.gguf'
        Bytes   = 2489909760
        Sha256  = '81200d03e843d2ec1ece6eeafe7d13cb6e5211e1fcd336ade55790b683a08330'
        Licence = 'Gemma Terms of Use'
    }
}
$m = $models[$Model]
$dir = Join-Path $PSScriptRoot 'models'
$dest = Join-Path $dir $m.File
$part = "$dest.part"

function Say([string] $text) { Write-Host "get-model: $text" }

# expected size and SHA-256 (Get-FileHash gives upper case; -eq ignores case)
function Test-Model([string] $path) {
    ((Get-Item -LiteralPath $path).Length -eq $m.Bytes) -and
        ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -eq $m.Sha256)
}

if (Test-Path -LiteralPath $dest) {
    Say "verifying $dest"
    if (-not (Test-Model $dest)) { throw "$dest is not the expected file (size or SHA-256 differs); delete it and run again" }
    Say "$($m.File) is up to date (licence: $($m.Licence))"
    exit 0
}

New-Item -ItemType Directory -Force -Path $dir | Out-Null
$have = 0
if (Test-Path -LiteralPath $part) { $have = (Get-Item -LiteralPath $part).Length }
if ($have -gt $m.Bytes) {
    Remove-Item -LiteralPath $part
    $have = 0
}
if ($have -lt $m.Bytes) {
    if ($have -gt 0) { Say "resuming $($m.File) at byte $have of $($m.Bytes)" }
    else { Say "downloading $($m.Url) ($($m.Bytes) bytes)" }
    # curl.exe, not curl: in Windows PowerShell "curl" is Invoke-WebRequest, which cannot resume.
    # curl.exe comes with Windows 10 (since 1803) and 11.
    if (Get-Command curl.exe -ErrorAction SilentlyContinue) {
        & curl.exe --fail --location --continue-at - --retry 3 --proto '=https' --tlsv1.2 --output $part $m.Url
        if ($LASTEXITCODE -ne 0) { throw "download failed or was interrupted (curl exit code $LASTEXITCODE); run the same command again to resume" }
    } else {
        $ProgressPreference = 'SilentlyContinue' # its progress bar makes Invoke-WebRequest many times slower
        Invoke-WebRequest -Uri $m.Url -OutFile $part -UseBasicParsing
    }
}

Say "verifying $($m.File)"
if (-not (Test-Model $part)) {
    Remove-Item -LiteralPath $part
    throw "the downloaded file has the wrong size or SHA-256 (expected $($m.Bytes) bytes, $($m.Sha256)); removed it, run again"
}
Move-Item -LiteralPath $part -Destination $dest
Say "$dest ready (licence: $($m.Licence))"
