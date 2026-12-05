[CmdletBinding()]
param([switch]$AllDemoAccounts)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'demo-password-input.ps1')
Set-Location (Split-Path $PSScriptRoot -Parent)
$tempPath = Join-Path ([IO.Path]::GetTempPath()) ('transport-verify-' + [guid]::NewGuid().ToString('N'))
try {
    Write-Host 'Preparation du verificateur HTTP et BCrypt...'
    & .\mvnw.cmd -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Compilation impossible.' }
    $archive = Resolve-Path -LiteralPath 'target/gestiontransport-multiple-0.0.1-SNAPSHOT.jar'
    New-Item -ItemType Directory -Path $tempPath | Out-Null
    Push-Location $tempPath
    try { & jar xf $archive; if ($LASTEXITCODE -ne 0) { throw 'Extraction impossible.' } } finally { Pop-Location }
    $classpath = "$tempPath\BOOT-INF\classes;$tempPath\BOOT-INF\lib\*"
    $accounts = if ($AllDemoAccounts) { @('G1001', 'S10001', 'L10001', 'admin@transport.com', 'admin.lyon@transport.com') } else { @((Read-Host 'Matricule ou e-mail de demonstration').Trim()) }
    $failed = @()
    foreach ($account in $accounts) {
        if ($account -cnotin @('G1001', 'S10001', 'L10001', 'F10002', 'admin@transport.com', 'admin.lyon@transport.com')) {
            throw 'Compte hors perimetre.'
        }
        if (!$env:DB_PASSWORD) { throw 'Configuration PostgreSQL indisponible. Utilisez reset-and-verify-demo.ps1.' }
        $passwordLine = Read-DemoPasswordLine "Mot de passe actuel de $account pour la verification"
        try {
            $passwordLine | & java '-Dfile.encoding=UTF-8' --class-path $classpath scripts/VerifyLogin.java $account --stdin
            if ($LASTEXITCODE -ne 0) { $failed += $account }
        } finally {
            $passwordLine = $null
        }
    }
    if ($failed.Count) { throw "Verification en echec : $($failed -join ', ')" }
} finally {
    if (Test-Path -LiteralPath $tempPath) { Remove-Item -LiteralPath $tempPath -Recurse -Force }
}
