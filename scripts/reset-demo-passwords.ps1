[CmdletBinding()]
param(
    [string]$Backup,
    [switch]$IncludePenalise,
    [switch]$VoyageursOnly
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'demo-password-input.ps1')
Set-Location (Split-Path $PSScriptRoot -Parent)
if (!$env:DB_PASSWORD) { throw 'Lancez reset-and-verify-demo.ps1 pour charger la configuration PostgreSQL IntelliJ.' }
if ([string]::IsNullOrWhiteSpace($Backup) -or !(Test-Path -LiteralPath $Backup -PathType Leaf)) { throw 'Sauvegarde introuvable ; aucune modification.' }
if (!(Get-Command java -ErrorAction SilentlyContinue) -or !(Get-Command jar -ErrorAction SilentlyContinue)) { throw 'Java 21 et jar sont requis.' }
$testContainer = 'transport-restore-' + [guid]::NewGuid().ToString('N')
$tempPath = Join-Path ([IO.Path]::GetTempPath()) ('transport-reset-' + [guid]::NewGuid().ToString('N'))
$resetMutex = [Threading.Mutex]::new($false, 'Local\GestionTransport.DemoPasswordReset')
$ownsMutex = $false
$cleanupRequired = $false
try {
    try { $ownsMutex = $resetMutex.WaitOne(0) }
    catch [Threading.AbandonedMutexException] { $ownsMutex = $true }
    if (!$ownsMutex -or (Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" |
            Where-Object { $_.CommandLine -match '\bDemoPasswordReset\.java\b' })) {
        throw 'Une reinitialisation est deja en cours. Terminez-la ou interrompez-la dans son terminal.'
    }
    $cleanupRequired = $true
    Write-Host 'Restauration de la sauvegarde dans un conteneur isole...'
    & docker run -d --name $testContainer --network none -e POSTGRES_USER=restore_test -e POSTGRES_HOST_AUTH_METHOD=trust -e POSTGRES_DB=restore_test postgres:15 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Impossible de creer le conteneur de restauration isole.' }
    $ready = $false
    for ($i = 0; $i -lt 30; $i++) {
        & docker exec $testContainer pg_isready -U restore_test -d restore_test *> $null
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
        Start-Sleep -Seconds 1
    }
    if (!$ready) { throw 'Base de restauration indisponible.' }
    & docker cp $Backup "${testContainer}:/tmp/backup.dump"
    if ($LASTEXITCODE -ne 0) { throw 'Copie de la sauvegarde impossible.' }
    & docker exec $testContainer pg_restore --exit-on-error -U restore_test -d restore_test --no-owner --no-acl /tmp/backup.dump
    if ($LASTEXITCODE -ne 0) { throw 'La restauration de la sauvegarde a echoue.' }
    $counts = & docker exec $testContainer psql -X -U restore_test -d restore_test -At -c "SELECT (SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'), (SELECT count(*) FROM information_schema.table_constraints WHERE constraint_schema='public' AND constraint_type='FOREIGN KEY')"
    if ($LASTEXITCODE -ne 0 -or $counts -ne '10|15') { throw 'La sauvegarde restauree ne contient pas les 10 tables et 15 cles etrangeres attendues.' }
    Write-Host 'Sauvegarde restauree et controlee sur une base isolee.'
    Write-Host 'Compilation Maven en cours. Aucune saisie pendant cette etape.'
    & .\mvnw.cmd -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw "Compilation de l'application impossible." }
    $archive = Resolve-Path -LiteralPath 'target/gestiontransport-multiple-0.0.1-SNAPSHOT.jar'
    New-Item -ItemType Directory -Path $tempPath | Out-Null
    Push-Location $tempPath
    try { & jar xf $archive; if ($LASTEXITCODE -ne 0) { throw 'Extraction des dépendances impossible.' } } finally { Pop-Location }
    $classpath = "$tempPath\BOOT-INF\classes;$tempPath\BOOT-INF\lib\*"
    $accounts = @('G1001', 'S10001', 'L10001')
    $resetArgs = @('--stdin')
    if ($IncludePenalise) { $accounts += 'F10002'; $resetArgs += '--include-penalise' }
    if ($VoyageursOnly) { $resetArgs += '--voyageurs-only' }
    else { $accounts += @('admin@transport.com', 'admin.lyon@transport.com') }
    Write-Host 'Saisissez et confirmez les mots de passe (10 caracteres minimum, 72 octets UTF-8 maximum).'
    $passwordLines = $null
    try {
        $passwordLines = @(foreach ($account in $accounts) {
            Read-DemoPasswordLine "Nouveau mot de passe pour $account"
            Read-DemoPasswordLine "Confirmation pour $account"
        })
        Write-Host 'Application de la transaction sur transportService...'
        $passwordLines | & java '-Dfile.encoding=UTF-8' --class-path $classpath scripts/DemoPasswordReset.java @resetArgs
    } finally {
        if ($passwordLines) { [Array]::Clear($passwordLines, 0, $passwordLines.Length) }
    }
    if ($LASTEXITCODE -ne 0) { throw 'Reinitialisation echouee ou annulee. Consultez le message ci-dessus.' }
} finally {
    try {
        if ($cleanupRequired) {
            & docker rm -f $testContainer 2>$null | Out-Null
            if (Test-Path -LiteralPath $tempPath) {
                Remove-Item -LiteralPath $tempPath -Recurse -Force
            }
        }
    } finally {
        if ($ownsMutex) { $resetMutex.ReleaseMutex() }
        $resetMutex.Dispose()
    }
}
