$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$Out = Join-Path $Root "build\desktop-preview"
$Source = Join-Path $Root "desktop-preview\PulseCourierPreview.java"

New-Item -ItemType Directory -Force -Path $Out | Out-Null
& javac -encoding UTF-8 -d $Out $Source
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Start-Process -FilePath "java" -ArgumentList @("-cp", "`"$Out`"", "PulseCourierPreview")
