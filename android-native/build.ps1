param(
 [string]$Sdk = (Join-Path $env:LOCALAPPDATA 'Android\Sdk'),
 [string]$Platform = 'android-37.1',
 [string]$ToolsVersion = '36.1.0',
 [switch]$TestOnly
)
$ErrorActionPreference='Stop'
$m=$PSScriptRoot
$out=Join-Path $m 'build'
$classes=Join-Path $out 'classes'
$testClasses=Join-Path $out 'test-classes'
$dex=Join-Path $out 'dex'
foreach($d in @($out,$classes,$testClasses,$dex)){[void](New-Item -ItemType Directory -Force -Path $d)}
$core=Join-Path $m 'src\main\java\com\appdevmanwill\ntkrecorder\AudioCore.java'
$test=Join-Path $m 'tests\AudioCoreTest.java'
& javac --release 8 -encoding UTF-8 -d $testClasses $core $test
if($LASTEXITCODE -ne 0){throw 'Audio core tests did not compile'}
& java -cp $testClasses com.appdevmanwill.ntkrecorder.AudioCoreTest
if($LASTEXITCODE -ne 0){throw 'Audio core tests failed'}
if($TestOnly){return}
$sdkJar=Join-Path $Sdk "platforms\$Platform\android.jar"
$bt=Join-Path $Sdk "build-tools\$ToolsVersion"
if(!(Test-Path -LiteralPath $sdkJar) -or !(Test-Path -LiteralPath (Join-Path $bt 'aapt2.exe'))){throw 'Configure the installed Android SDK platform and build tools.'}
if(!$env:NTK_ANDROID_KEYSTORE -or !$env:NTK_ANDROID_KEYPASS){throw 'Set NTK_ANDROID_KEYSTORE and NTK_ANDROID_KEYPASS for the release key. Never commit a signing key.'}
$aapt=Join-Path $bt 'aapt2.exe'
& $aapt compile --dir (Join-Path $m 'res') -o (Join-Path $out 'res.zip')
if($LASTEXITCODE -ne 0){throw 'Resource compile failed'}
$resApk=Join-Path $out 'resources.apk'
& $aapt link -I $sdkJar --manifest (Join-Path $m 'AndroidManifest.xml') -o $resApk (Join-Path $out 'res.zip')
if($LASTEXITCODE -ne 0){throw 'Manifest/resource link failed'}
$src=@(Get-ChildItem -LiteralPath (Join-Path $m 'src') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
& javac --release 8 -encoding UTF-8 -classpath $sdkJar -d $classes @src
if($LASTEXITCODE -ne 0){throw 'Android Java compilation failed'}
$jar=Join-Path $out 'classes.jar'
& jar --create --file $jar -C $classes .
if($LASTEXITCODE -ne 0){throw 'Could not prepare Java classes'}
& (Join-Path $bt 'd8.bat') --lib $sdkJar --min-api 26 --output $dex $jar
if($LASTEXITCODE -ne 0){throw 'DEX conversion failed'}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip=[IO.Compression.ZipFile]::Open($resApk,[IO.Compression.ZipArchiveMode]::Update)
try{[void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,(Join-Path $dex 'classes.dex'),'classes.dex',[IO.Compression.CompressionLevel]::Optimal)}finally{$zip.Dispose()}
$aligned=Join-Path $out 'aligned.apk'
& (Join-Path $bt 'zipalign.exe') -f 4 $resApk $aligned
if($LASTEXITCODE -ne 0){throw 'APK alignment failed'}
$apk=Join-Path $out 'NTK-Recorder-Android-Preview-2.apk'
& (Join-Path $bt 'apksigner.bat') sign --ks $env:NTK_ANDROID_KEYSTORE --ks-key-alias recorder --ks-pass env:NTK_ANDROID_KEYPASS --out $apk $aligned
if($LASTEXITCODE -ne 0){throw 'APK signing failed'}
& (Join-Path $bt 'apksigner.bat') verify --verbose --print-certs $apk
if($LASTEXITCODE -ne 0){throw 'Invalid APK signature'}
& $aapt dump badging $apk | Select-String -Pattern '^package:|^sdkVersion:|^targetSdkVersion:|^uses-permission:|^launchable-activity:'
if($LASTEXITCODE -ne 0){throw 'APK metadata check failed'}
$sha=(Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
"$sha  NTK-Recorder-Android-Preview-2.apk" | Set-Content -LiteralPath (Join-Path $out 'SHA256SUMS.txt') -Encoding ASCII
Get-Item -LiteralPath $apk | Select-Object Name,Length


