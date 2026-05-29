param(
    [string]$SdkDir = "$env:LOCALAPPDATA\Android\Sdk",
    [string]$Api = "36",
    [string]$BuildTools = "36.1.0"
)

$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$AndroidJar = Join-Path $SdkDir "platforms\android-$Api\android.jar"
$ToolsDir = Join-Path $SdkDir "build-tools\$BuildTools"
$Aapt2 = Join-Path $ToolsDir "aapt2.exe"
$D8 = Join-Path $ToolsDir "d8.bat"
$Zipalign = Join-Path $ToolsDir "zipalign.exe"
$Apksigner = Join-Path $ToolsDir "apksigner.bat"

foreach ($Path in @($AndroidJar, $Aapt2, $D8, $Zipalign, $Apksigner)) {
    if (!(Test-Path $Path)) {
        throw "Missing Android build dependency: $Path"
    }
}

$Out = Join-Path $Root "build\manual"
$CompiledRes = Join-Path $Out "compiled-res"
$Gen = Join-Path $Out "gen"
$Classes = Join-Path $Out "classes"
$ClassesJar = Join-Path $Out "classes.jar"
$Dex = Join-Path $Out "dex"
$UnsignedApk = Join-Path $Out "pulse-courier-unsigned.apk"
$PackedApk = Join-Path $Out "pulse-courier-packed.apk"
$AlignedApk = Join-Path $Out "pulse-courier-aligned.apk"
$FinalDir = Join-Path $Root "app\build\outputs\apk\debug"
$FinalApk = Join-Path $FinalDir "pulse-courier-debug.apk"
$Keystore = Join-Path $Out "debug.keystore"

Remove-Item -LiteralPath $Out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $CompiledRes, $Gen, $Classes, $Dex, $FinalDir | Out-Null

& $Aapt2 compile --dir (Join-Path $Root "app\src\main\res") -o $CompiledRes
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$FlatFiles = Get-ChildItem -LiteralPath $CompiledRes -Filter "*.flat" | ForEach-Object { $_.FullName }
& $Aapt2 link -o $UnsignedApk -I $AndroidJar --manifest (Join-Path $Root "app\src\main\AndroidManifest.xml") --java $Gen --auto-add-overlay $FlatFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$JavaFiles = @()
$JavaFiles += Get-ChildItem -LiteralPath (Join-Path $Root "app\src\main\java") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
$JavaFiles += Get-ChildItem -LiteralPath $Gen -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
& javac -encoding UTF-8 -source 8 -target 8 -classpath $AndroidJar -d $Classes $JavaFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Push-Location $Classes
try {
    & jar cf $ClassesJar .
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}

& $D8 --lib $AndroidJar --min-api 23 --output $Dex $ClassesJar
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Copy-Item -LiteralPath $UnsignedApk -Destination $PackedApk -Force
Push-Location $Dex
try {
    & jar uf $PackedApk classes.dex
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}

if (!(Test-Path $Keystore)) {
    & keytool -genkeypair -v -keystore $Keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Safehorizons,C=VN"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

& $Zipalign -f -p 4 $PackedApk $AlignedApk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

& $Apksigner sign --ks $Keystore --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out $FinalApk $AlignedApk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

& $Apksigner verify --verbose $FinalApk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "APK built: $FinalApk"
