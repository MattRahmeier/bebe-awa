# Creates the Google Play upload key (first run only) and builds the signed .aab.
# The password is typed here, never written to disk.
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$key = Join-Path $root 'signing_keys\upload-keystore'
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr" }

if (-not $env:KEYSTORE_PASSWORD) {
    $secure = Read-Host 'Senha da chave (6 caracteres ou mais)' -AsSecureString
    $env:KEYSTORE_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password
    if (-not (Test-Path $key)) {
        $again = Read-Host 'Repita a senha' -AsSecureString
        if ([Net.NetworkCredential]::new('', $again).Password -cne $env:KEYSTORE_PASSWORD) {
            $env:KEYSTORE_PASSWORD = $null
            throw 'As senhas nao sao iguais.'
        }
    }
}
$env:KEY_PASSWORD = $env:KEYSTORE_PASSWORD
$env:KEY_ALIAS = 'upload'

try {
    if (-not (Test-Path $key)) {
        New-Item -ItemType Directory -Force (Split-Path $key) | Out-Null
        & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore $key -storetype PKCS12 -alias upload `
            -keyalg RSA -keysize 4096 -validity 10000 -dname 'CN=Bebe Awa' -storepass:env KEYSTORE_PASSWORD
        if ($LASTEXITCODE) { throw 'Nao foi possivel criar a chave.' }
    }
    Push-Location $root
    try { & .\gradlew.bat :app:bundlePlayRelease -q } finally { Pop-Location }
    if ($LASTEXITCODE) { throw 'A compilacao falhou.' }
    $aab = Join-Path $root 'play-store\BebeAwa.aab'
    Copy-Item (Join-Path $root 'app\build\outputs\bundle\playRelease\app-play-release.aab') $aab -Force
    Write-Host "`nPronto: $aab"
    Write-Host "Guarde uma copia de $key e da senha em lugar seguro."
} finally {
    $env:KEYSTORE_PASSWORD = $null; $env:KEY_PASSWORD = $null
}
