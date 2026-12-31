$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot
$clang="$env:ANDROID_HOME/ndk/27.3.13750724/toolchains/llvm/prebuilt/windows-x86_64/bin/aarch64-linux-android28-clang.cmd"
New-Item -Force -Type Directory out/lib/arm64-v8a,out/assets | Out-Null
& $clang -O2 -fPIE -pie runner.c -ldl -o out/lib/arm64-v8a/libflip.so
& $clang -O2 -shared -fPIC clipboard.c -o out/lib/arm64-v8a/libpojavexec_awt.so
Copy-Item checksums out/assets/checksums
javac --release 8 -Xlint:-options -d out/assets Bridge.java
$tools = Join-Path $env:ANDROID_HOME 'build-tools\36.0.0'
$jar = Join-Path $env:ANDROID_HOME 'platforms\android-35\android.jar'
$keys = Join-Path $env:LOCALAPPDATA 'FlipDroidSigning'
New-Item -Force -ItemType Directory $keys,out/classes | Out-Null
if (!(Test-Path "$keys\release.jks")) {
    $secret=[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    ConvertTo-SecureString $secret -AsPlainText -Force | ConvertFrom-SecureString | Set-Content "$keys\password"
    $env:FLIP_STORE=$secret
    keytool -genkeypair -keystore "$keys\release.jks" -storepass:env FLIP_STORE -alias player -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=FlipDroid"
}
try {
    $env:FLIP_STORE=[Net.NetworkCredential]::new('',(Get-Content "$keys\password" | ConvertTo-SecureString)).Password
    javac --release 11 -encoding UTF-8 -classpath $jar -d out/classes Player.java
    & "$tools\d8.bat" --release --min-api 28 --lib $jar --output out (Get-ChildItem out/classes -Recurse -Filter '*.class').FullName
    & "$tools\aapt.exe" package -f -M AndroidManifest.xml -S res -I $jar -A out/assets -F out/base.apk
    Push-Location out
    try {
        & "$tools\aapt.exe" add base.apk classes.dex lib/arm64-v8a/libflip.so lib/arm64-v8a/libpojavexec_awt.so
        & "$tools\zipalign.exe" -f -p 4 base.apk aligned.apk
        & "$tools\apksigner.bat" sign --ks "$keys\release.jks" --ks-pass env:FLIP_STORE --out FlipDroid.apk aligned.apk
        & "$tools\apksigner.bat" verify --print-certs FlipDroid.apk
    } finally { Pop-Location }
} finally { Remove-Item Env:FLIP_STORE -ErrorAction SilentlyContinue }
