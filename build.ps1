param($kit=$env:ANDROID_HOME)
$ErrorActionPreference="Stop"
$kit=(Resolve-Path $kit).Path
if (!$env:JAVA_HOME) {throw "Set JAVA_HOME to JDK 17"}
$env:PATH="$env:JAVA_HOME\bin;$kit\build-tools\35.0.0;$env:PATH"
$jar="$kit\platforms\android-35\android.jar"
function Invoke-BuildStep($exe){ & $exe @args; if($LASTEXITCODE){throw $exe} }
New-Item -ItemType Directory -Force build | Out-Null
Invoke-BuildStep javac.exe -encoding UTF-8 --release 8 -classpath $jar -d build diagnostic\Check.java
Invoke-BuildStep d8.bat --lib $jar --min-api 21 --output build build\local\drive\usbcheck\Check.class
Invoke-BuildStep aapt.exe package -f -M diagnostic\AndroidManifest.xml -I $jar -F build\raw.apk
Push-Location build
try {Invoke-BuildStep aapt.exe add raw.apk classes.dex} finally {Pop-Location}
Invoke-BuildStep zipalign.exe -f 4 build\raw.apk build\aligned.apk
if(!(Test-Path build\local.jks)){
 $env:USBKEY=[guid]::NewGuid().ToString()
 Set-Content build\password.txt $env:USBKEY -Encoding ascii
 Invoke-BuildStep keytool.exe -genkeypair -keystore build\local.jks "-storepass:env" USBKEY -alias usb -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Local USB Check"
}
Invoke-BuildStep apksigner.bat sign --v4-signing-enabled false --ks build\local.jks --ks-pass file:build/password.txt --out CarLink-Check.apk build\aligned.apk
foreach($file in 'CarLink-Check.apk'){
 Invoke-BuildStep apksigner.bat verify --verbose $file
}




