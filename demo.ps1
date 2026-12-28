[CmdletBinding(SupportsShouldProcess, ConfirmImpact='High')]
param(
    [ValidateSet('Prepare','Start','Stop','Status','Backup','Restore','Reset','Test','Open','Help')]
    [string]$Action = 'Help',
    [string]$BackupFile,
    [switch]$Identifiants,
    [switch]$Parcours
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$local = Join-Path $root '.local-validation/ci-demo'
$stateFile = Join-Path $local 'database.txt'
$secretFile = Join-Path $local 'identifiants.clixml'
$composeFile = Join-Path $root 'docker-compose.yml'
$dbUser = 'transport_demo'
$demoJvmTimezone = '-Duser.timezone=Africa/Abidjan'
$baseUrl = 'http://127.0.0.1:4200'
$backendUrl = 'http://127.0.0.1:8080'
$services = [ordered]@{ backend = 8080; frontend = 4200 }

function Invoke-Tool([string]$Executable, [string[]]$Arguments, [string]$Failure) {
    # Les outils natifs peuvent écrire leur progression sur stderr.
    $previousPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & $Executable @Arguments
        $code = $LASTEXITCODE
    } finally { $ErrorActionPreference = $previousPreference }
    if ($code -ne 0) { throw $Failure }
}

function Invoke-Docker { Invoke-Tool 'docker' $args 'Commande Docker échouée.' }

function Invoke-Compose { Invoke-Docker compose --project-directory $root -f $composeFile @args }

function New-Secret {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes); [Convert]::ToBase64String($bytes) }
    finally { $rng.Dispose(); [Array]::Clear($bytes, 0, $bytes.Length) }
}

function Get-Secret([string]$Key, $Source = $secrets) { [Net.NetworkCredential]::new('', $Source[$Key]).Password }

function Assert-DemoDatabase([string]$Database) {
    if ($Database -cnotmatch '^transport_demo_ci_[0-9a-f]{12}$') { throw 'Nom de base TFE invalide.' }
}

function Get-ActiveDatabase {
    $database = [IO.File]::ReadAllText($stateFile).Trim()
    Assert-DemoDatabase $database
    $database
}

function Get-AccountSecretFile([string]$Database) {
    Assert-DemoDatabase $Database
    Join-Path $local "identifiants-$Database.clixml"
}

function Get-AccountSecrets([string]$Database) {
    $file = Get-AccountSecretFile $Database
    $accounts = if (Test-Path -LiteralPath $file) { Import-Clixml -LiteralPath $file } else { $secrets }
    if ($accounts['Admin'] -isnot [Security.SecureString] -or $accounts['Voyageur'] -isnot [Security.SecureString]) {
        throw 'Les identifiants chiffrés de cette copie sont indisponibles.'
    }
    $accounts
}

function Get-ConfiguredAccounts {
    $names = [ordered]@{ Admin = 'DEMO_ADMIN_PASSWORD'; Voyageur = 'DEMO_VOYAGEUR_PASSWORD' }
    $file = Join-Path $root '.env'
    $values = @{}
    if (Test-Path -LiteralPath $file) {
        foreach ($line in (Get-Content -LiteralPath $file -Encoding UTF8)) {
            if ($line -cmatch '^\s*(DEMO_ADMIN_PASSWORD|DEMO_VOYAGEUR_PASSWORD)=(.*)$') {
                $values[$Matches[1]] = $Matches[2]
            }
        }
    }
    $accounts = @{}
    foreach ($key in $names.Keys) {
        $name = $names[$key]
        $value = [Environment]::GetEnvironmentVariable($name, 'Process')
        if ($null -eq $value) { $value = $values[$name] }
        if ([string]::IsNullOrWhiteSpace($value)) { throw "Renseigner $name dans le fichier local .env." }
        $accounts[$key] = ConvertTo-SecureString $value -AsPlainText -Force
    }
    $accounts
}

function Set-ActiveDatabase([string]$Database) {
    Assert-DemoDatabase $Database
    $temporary = "$stateFile.tmp"
    [IO.File]::WriteAllText($temporary, $Database)
    if (Test-Path -LiteralPath $stateFile) { [IO.File]::Replace($temporary, $stateFile, "$stateFile.previous") }
    else { [IO.File]::Move($temporary, $stateFile) }
}

function Start-Database {
    Invoke-Docker info --format '{{.ServerVersion}}' | Out-Null
    Invoke-Compose up -d --wait --wait-timeout 90 postgres | Out-Null
    $container = Invoke-Compose ps -q postgres
    if ($container -notmatch '^[a-f0-9]{12,64}$') { throw 'Conteneur PostgreSQL TFE indisponible.' }
    $labels = Invoke-Docker inspect --format '{{json .Config.Labels}}' $container | ConvertFrom-Json
    if ($labels.'be.gestiontransport.environment' -ne 'ci-demo') { throw 'Conteneur PostgreSQL TFE non reconnu.' }
    $legacyRole = Invoke-Docker exec $container psql -XAt -U transport -d postgres -v ON_ERROR_STOP=1 -c "SELECT 1 FROM pg_roles WHERE rolname = 'transport_demo'"
    $script:dbUser = if ($legacyRole -eq '1') { 'transport_demo' } else { 'transport' }
    $container
}

function Get-DemoDatabasePassword([string]$Container) {
    if ($dbUser -eq 'transport_demo') { return (Get-Secret 'Postgres') }
    Invoke-Docker exec $Container printenv POSTGRES_PASSWORD
}

function Invoke-Sql([string]$Container, [string]$Database, [string]$Query) {
    Assert-DemoDatabase $Database
    Invoke-Docker exec $Container psql -X -U $dbUser -d $Database -v ON_ERROR_STOP=1 -Atc $Query
}

function Assert-Schema([string]$Container, [string]$Database) {
    $shape = Invoke-Sql $Container $Database @'
SELECT
    (SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'),
    (SELECT count(*) FROM information_schema.table_constraints WHERE constraint_schema='public' AND constraint_type='FOREIGN KEY'),
    (SELECT count(*) FROM information_schema.columns WHERE table_schema='public'
        AND (table_name, column_name) IN (('paiements','montant'),('voyageurs','solde'),
            ('vehicules','prix'),('trajets','prix_total'),('trajets','prix_par_passager'))
        AND data_type='numeric' AND numeric_precision=19 AND numeric_scale=2);
'@
    if ($shape -ne '11|17|5') { throw "Schéma de démonstration inattendu ($shape)." }
}

function New-Database([string]$Container) {
    $database = 'transport_demo_ci_' + [guid]::NewGuid().ToString('N').Substring(0,12)
    Invoke-Docker exec $Container createdb -U $dbUser $database | Out-Null
    $database
}

function New-DemoFixture([string]$Container) {
    $accounts = Get-ConfiguredAccounts
    $java = Get-Java
    Build-App $java
    $database = New-Database $Container
    Get-Content -Raw -Encoding UTF8 (Join-Path $root 'scripts/schema-cote-ivoire.sql') |
        docker exec -i $Container psql -Xq -U $dbUser -d $database -v ON_ERROR_STOP=1 --single-transaction -f - | Out-Null
    if ($LASTEXITCODE) { throw 'Installation du schéma échouée.' }
    $env:DB_URL = "jdbc:postgresql://localhost:5454/$database"
    $env:DB_USER = $dbUser
    $env:JWT_SECRET = Get-Secret 'Jwt'
    $env:DEMO_ADMIN_PASSWORD = Get-Secret 'Admin' $accounts
    $env:DEMO_VOYAGEUR_PASSWORD = Get-Secret 'Voyageur' $accounts
    $env:DEMO_LOCAL_CREDENTIALS = 'true'
    $env:APP_SCHEDULING_ENABLED = 'false'
    try {
        $env:DB_PASSWORD = Get-DemoDatabasePassword $Container
        Invoke-Tool $java @('-Xmx512m',$demoJvmTimezone,'-jar',(Join-Path $local 'gestiontransport.jar'),
            '--spring.profiles.active=demo-fixture','--spring.main.web-application-type=none') 'Initialisation JPA échouée.' | Out-Null
    } finally {
        foreach ($key in @('DB_URL','DB_USER','DB_PASSWORD','JWT_SECRET','DEMO_ADMIN_PASSWORD','DEMO_VOYAGEUR_PASSWORD','DEMO_LOCAL_CREDENTIALS','APP_SCHEDULING_ENABLED')) {
            [Environment]::SetEnvironmentVariable($key,$oldEnvironment[$key],'Process')
        }
    }
    Assert-Schema $Container $database
    $accounts | Export-Clixml -LiteralPath (Get-AccountSecretFile $database)
    Set-ActiveDatabase $database
    Write-Host "Jeu de démonstration préparé dans $database."
}

function Get-ManagedProcess([string]$Service) {
    $file = Join-Path $local "$Service.json"
    if (!(Test-Path -LiteralPath $file)) { return }
    $record = Get-Content -Raw -LiteralPath $file | ConvertFrom-Json
    $process = Get-Process -Id $record.pid -ErrorAction SilentlyContinue
    if ($process -and $process.StartTime.ToUniversalTime().ToString('o') -eq $record.start) { $process }
}

function Assert-Ports {
    foreach ($service in $services.Keys) {
        $managed = Get-ManagedProcess $service
        $owners = @(Get-NetTCPConnection -State Listen -LocalPort $services[$service] -ErrorAction SilentlyContinue |
            Where-Object LocalAddress -in @('127.0.0.1','0.0.0.0','::') |
            Select-Object -ExpandProperty OwningProcess -Unique)
        if ($owners.Count -and (!$managed -or ($owners | Where-Object { $_ -ne $managed.Id }))) {
            throw "Port $($services[$service]) occupé par PID $($owners -join ', '). Arrêter le serveur depuis son lanceur."
        }
    }
}

function Stop-Servers {
    foreach ($service in @('frontend','backend')) {
        $process = Get-ManagedProcess $service
        if ($process) {
            Stop-Process -Id $process.Id
            if (!$process.WaitForExit(10000)) { throw "Arrêt de $service incomplet." }
        }
        $record = Join-Path $local "$service.json"
        if (Test-Path -LiteralPath $record) { Remove-Item -LiteralPath $record }
    }
}

function Start-Server([string]$Service, [string]$Executable, [string]$Arguments, [string]$Directory) {
    $launch = @{
        FilePath = $Executable; ArgumentList = $Arguments; WorkingDirectory = $Directory
        WindowStyle = 'Hidden'; PassThru = $true
        RedirectStandardOutput = (Join-Path $local "$Service.log")
        RedirectStandardError = (Join-Path $local "$Service-error.log")
    }
    $process = Start-Process @launch
    @{ pid = $process.Id; start = $process.StartTime.ToUniversalTime().ToString('o') } |
        ConvertTo-Json | Set-Content -LiteralPath (Join-Path $local "$Service.json")
}

function Wait-Http([string]$Url, [string]$Service) {
    $deadline = (Get-Date).AddSeconds(300)
    do {
        if (!(Get-ManagedProcess $Service)) { throw "$service arrêté. Consulter .local-validation/ci-demo." }
        try {
            $response = Invoke-WebRequest -UseBasicParsing -Uri $Url -TimeoutSec 5
            if ($response.StatusCode -eq 200) { return }
        } catch { Start-Sleep -Seconds 1 }
    } while ((Get-Date) -lt $deadline)
    throw "$service indisponible sur $Url."
}

function Get-Java {
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { (Get-Command java.exe).Source }
    try {
        $ErrorActionPreference = 'Continue'
        $versionLines = @(& $java -version 2>&1 | ForEach-Object { [string]$_ })
        $javaExitCode = $LASTEXITCODE
    }
    finally { $ErrorActionPreference = 'Stop' }
    # JAVA_TOOL_OPTIONS peut preceder la version : analyser la vraie ligne du JDK.
    if ($javaExitCode -ne 0 -or !($versionLines -match '^(java|openjdk) version "21\.')) {
        throw 'Configurer JAVA_HOME vers le JDK 21.'
    }
    $java
}

function Build-App([string]$Java) {
    $env:JAVA_HOME = Split-Path (Split-Path $Java)
    $archive = Join-Path $root 'target/gestiontransport-multiple-0.0.1-SNAPSHOT.jar'
    $buildStamp = Join-Path $local 'backend-build.txt'
    $sources = @(Get-Item pom.xml) + @(Get-ChildItem src/main,.mvn -File -Recurse)
    $inputHash = ((Get-FileHash -LiteralPath $sources.FullName).Hash -join '')
    $demoArchive = Join-Path $local 'gestiontransport.jar'
    if (!(Test-Path $demoArchive) -or !(Test-Path $buildStamp) -or (Get-Content -Raw $buildStamp) -ne $inputHash) {
        Invoke-Tool '.\mvnw.cmd' @('-B','-ntp','-DskipTests','package') 'Assemblage Maven échoué.'
        Copy-Item -LiteralPath $archive -Destination $demoArchive -Force
        [IO.File]::WriteAllText($buildStamp, $inputHash)
    }
}

function Install-Frontend {
    $lockHash = (Get-FileHash frontend/package-lock.json).Hash
    $stamp = Join-Path $local 'frontend-lock.txt'
    if (!(Test-Path frontend/node_modules/@angular/cli/bin/ng.js) -or
        !(Test-Path $stamp) -or (Get-Content -Raw $stamp) -ne $lockHash) {
        & node.exe (Join-Path $root 'scripts/verifier-dependances-frontend.cjs') | Out-Null
        if ($LASTEXITCODE -gt 1) { throw 'Verification du verrou frontend impossible.' }
        if ($LASTEXITCODE -eq 0) {
            [IO.File]::WriteAllText($stamp, $lockHash)
            return
        }
        Push-Location frontend
        try {
            # L'installation utilise le lockfile. L'audit reste un contrôle séparé.
            Invoke-Tool 'npm.cmd' @('ci','--prefer-offline','--no-audit','--no-fund') 'Installation npm échouée.'
        }
        finally { Pop-Location }
        [IO.File]::WriteAllText($stamp, $lockHash)
    }
}

function Start-App {
    Assert-Ports
    $java = Get-Java
    $node = (Get-Command node.exe).Source
    if ((& $node --version) -notmatch '^v24\.') { throw 'Node.js 24 est requis.' }
    Get-Command npm.cmd | Out-Null
    $container = Start-Database
    if (!(Test-Path $stateFile)) { New-DemoFixture $container }
    $database = Get-ActiveDatabase
    if (!(Get-ManagedProcess backend)) {
        Build-App $java
        $env:DB_URL = "jdbc:postgresql://localhost:5454/$database"
        $env:DB_USER = $dbUser
        $env:DB_PASSWORD = Get-DemoDatabasePassword $container
        $env:JWT_SECRET = Get-Secret 'Jwt'
        $env:SPRING_PROFILES_ACTIVE = 'dev'
        $env:DEMO_DATA_ENABLED = 'false'
        $env:APP_SCHEDULING_ENABLED = 'false'
        $env:RESERVATION_PAYMENT_TTL = 'PT30M'
        $arguments = '-Xmx512m {0} -jar "{1}" --server.address=127.0.0.1 --server.port=8080' -f
            $demoJvmTimezone, (Join-Path $local 'gestiontransport.jar')
        try { Start-Server backend $java $arguments $root }
        finally {
            foreach ($key in @('DB_PASSWORD','JWT_SECRET')) {
                [Environment]::SetEnvironmentVariable($key,$oldEnvironment[$key],'Process')
            }
        }
    }
    Wait-Http "$backendUrl/actuator/health" backend
    Wait-Http "$backendUrl/swagger-ui/index.html" backend
    Wait-Http "$backendUrl/v3/api-docs" backend
    if (!(Get-ManagedProcess frontend)) {
        Build-Frontend
        Start-Server frontend $node 'scripts/serve-demo.cjs' $root
    }
    Wait-Http "$baseUrl/api/trajets/public" frontend
    Show-Links
    $future = @(Invoke-RestMethod "$backendUrl/api/trajets/public")
    if ($future.Count -eq 0) { Write-Warning 'Plus de trajet public à venir. Arrêter la démo, puis lancer Reset.' }
}

function Build-Frontend {
    $sources = @(Get-ChildItem frontend/src,frontend/scripts -File -Recurse) +
        @(Get-ChildItem frontend -File | Where-Object Extension -in @('.json','.js','.cjs','.mjs'))
    $inputHash = ((Get-FileHash -LiteralPath ($sources | Sort-Object FullName).FullName).Hash -join '')
    $stamp = Join-Path $local 'frontend-build.txt'
    if ((Test-Path frontend/dist/frontend/browser/index.html) -and (Test-Path $stamp) -and
        (Get-Content -Raw $stamp) -eq $inputHash -and
        (Get-Content -Raw frontend/dist/frontend/browser/index.html).Contains('<meta name="transport-api-base-url" content="/api">')) { return }
    Install-Frontend
    $previousApi = $env:TRANSPORT_API_BASE_URL
    $previousVercel = $env:VERCEL_ENV
    Push-Location frontend
    try {
        $env:TRANSPORT_API_BASE_URL = $null
        $env:VERCEL_ENV = $null
        Invoke-Tool 'npm.cmd' @('run','build') 'Compilation Angular échouée.'
    } finally {
        $env:TRANSPORT_API_BASE_URL = $previousApi
        $env:VERCEL_ENV = $previousVercel
        Pop-Location
    }
    [IO.File]::WriteAllText($stamp,$inputHash)
}

function Get-Fingerprint([string]$Container, [string]$Database) {
    foreach ($table in @('administrateurs','agences','indisponibilites_service','paiements',
            'reservations','restrictions','trajets','vehicules','voyageurs')) {
        Invoke-Sql $Container $Database "SELECT '$table', count(*), md5(coalesce(jsonb_agg(to_jsonb(t) ORDER BY id)::text,'[]')) FROM public.$table t"
    }
}

function Assert-Stopped {
    if (Get-ManagedProcess backend) { throw 'Lancer Stop avant de changer ou sauvegarder la base active.' }
}

function Save-Demo {
    Assert-Stopped
    $container = Start-Database
    $database = Get-ActiveDatabase
    $archive = Join-Path $local ("tfe-{0}.dump" -f (Get-Date -Format 'yyyyMMdd-HHmmssfff'))
    Invoke-Docker exec $container pg_dump -U $dbUser -d $database -Fc -f /tmp/tfe-backup.dump | Out-Null
    Invoke-Docker cp "${container}:/tmp/tfe-backup.dump" $archive | Out-Null
    $manifest = @{ sha256 = (Get-FileHash $archive).Hash; rows = @(Get-Fingerprint $container $database) }
    $accountFile = Get-AccountSecretFile $database
    if (Test-Path -LiteralPath $accountFile) {
        Copy-Item -LiteralPath $accountFile -Destination "$archive.identifiants.clixml"
        $manifest.identifiantsSha256 = (Get-FileHash -LiteralPath "$archive.identifiants.clixml").Hash
    }
    $manifest | ConvertTo-Json | Set-Content -LiteralPath "$archive.json"
    Write-Host "Sauvegarde locale : $archive"
}

function Restore-Demo {
    Assert-Stopped
    if (!$BackupFile) { throw 'Fournir -BackupFile avec le dump créé par Backup.' }
    $archive = (Resolve-Path -LiteralPath $BackupFile).Path
    $manifest = Get-Content -Raw -LiteralPath "$archive.json" | ConvertFrom-Json
    if ((Get-FileHash $archive).Hash -ne $manifest.sha256) { throw 'Empreinte SHA-256 incorrecte.' }
    $accountHash = $manifest.PSObject.Properties['identifiantsSha256']
    $accounts = if ($accountHash) {
        $accountFile = "$archive.identifiants.clixml"
        if (!(Test-Path -LiteralPath $accountFile) -or
                (Get-FileHash -LiteralPath $accountFile).Hash -ne $accountHash.Value) {
            throw 'Fichier chiffré des identifiants absent ou différent du manifeste.'
        }
        $stored = Import-Clixml -LiteralPath $accountFile
        if ($stored['Admin'] -isnot [Security.SecureString] -or $stored['Voyageur'] -isnot [Security.SecureString]) {
            throw 'Fichier chiffré des identifiants invalide.'
        }
        $stored
    }
    $container = Start-Database
    $database = New-Database $container
    Invoke-Docker cp $archive "${container}:/tmp/tfe-restore.dump" | Out-Null
    Invoke-Docker exec $container pg_restore -U $dbUser -d $database --no-owner --no-acl --exit-on-error --single-transaction /tmp/tfe-restore.dump | Out-Null
    Assert-Schema $container $database
    if (Compare-Object @($manifest.rows) @(Get-Fingerprint $container $database)) { throw 'Comparaison des données restaurées échouée.' }
    if ($accounts) { $accounts | Export-Clixml -LiteralPath (Get-AccountSecretFile $database) }
    Set-ActiveDatabase $database
    Write-Host "Sauvegarde vérifiée et restaurée dans $database."
}

function Show-Links {
    Write-Host "Accueil     $baseUrl"
    Write-Host "Voyageur    $baseUrl/voyageur"
    Write-Host "Admin       $baseUrl/admin/login"
    Write-Host "Swagger     $backendUrl/swagger-ui/index.html"
}

if ($Action -eq 'Help') {
    Write-Output 'demo.ps1 Prepare | Start | Stop | Status | Backup | Restore | Reset | Test | Open | Help'
    Write-Output 'Restore : -BackupFile <chemin>. Open -Identifiants affiche les mots de passe fictifs dans ce terminal.'
    return
}

if ($BackupFile) { $BackupFile = (Resolve-Path -LiteralPath $BackupFile).Path }
New-Item -ItemType Directory -Force $local | Out-Null
Push-Location $root
$lock = $null
$environmentKeys = @('DB_PASSWORD','JAVA_HOME','DB_URL','DB_USER','JWT_SECRET',
    'SPRING_PROFILES_ACTIVE','DEMO_DATA_ENABLED','DEMO_ADMIN_PASSWORD','DEMO_VOYAGEUR_PASSWORD',
    'DEMO_LOCAL_CREDENTIALS','DEMO_VALIDATION_BASE_URL','DEMO_VALIDATION_BACKEND_URL',
    'APP_SCHEDULING_ENABLED','RESERVATION_PAYMENT_TTL')
$oldEnvironment = @{}
foreach ($key in $environmentKeys) { $oldEnvironment[$key] = [Environment]::GetEnvironmentVariable($key,'Process') }
try {
    $lock = [IO.File]::Open((Join-Path $local 'operation.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    if (!(Test-Path $secretFile)) {
        if (Test-Path $stateFile) { throw 'Le fichier local des identifiants est manquant.' }
        $newSecrets = @{}
        foreach ($key in @('Postgres','Jwt')) {
            $newSecrets[$key] = ConvertTo-SecureString (New-Secret) -AsPlainText -Force
        }
        $newSecrets | Export-Clixml -LiteralPath $secretFile
    }
    $secrets = Import-Clixml -LiteralPath $secretFile
    switch ($Action) {
        Prepare {
            $container = Start-Database
            if (Test-Path $stateFile) { Assert-Schema $container (Get-ActiveDatabase); Write-Host (Get-ActiveDatabase) }
            else { New-DemoFixture $container }
        }
        Start { Start-App }
        Stop {
            Stop-Servers
            Invoke-Compose stop postgres | Out-Null
        }
        Status {
            Invoke-Compose ps
            if (Test-Path $stateFile) { Write-Host "Base active : $(Get-ActiveDatabase)" }
            foreach ($service in $services.Keys) {
                $process = Get-ManagedProcess $service
                if ($process) { Write-Host "${service} : PID $($process.Id)" }
                else { Write-Host "${service} : arrêté" }
            }
        }
        Backup { Save-Demo }
        Restore { Restore-Demo }
        Reset {
            Assert-Stopped
            $target = Get-ActiveDatabase
            if ($PSCmdlet.ShouldProcess($target, 'Créer un nouveau jeu fictif et le sélectionner')) {
                New-DemoFixture (Start-Database)
            }
        }
        Test {
            Assert-Ports
            Wait-Http "$backendUrl/actuator/health" backend
            Wait-Http "$baseUrl/api/trajets/public" frontend
            $accounts = Get-AccountSecrets (Get-ActiveDatabase)
            $env:DEMO_VALIDATION_BASE_URL = $baseUrl
            $env:DEMO_VALIDATION_BACKEND_URL = $backendUrl
            & (Join-Path $root 'scripts/test-demo.ps1') (Get-Secret 'Admin' $accounts) (Get-Secret 'Voyageur' $accounts) -Parcours:$Parcours
        }
        Open {
            if ($Identifiants) {
                $accounts = Get-AccountSecrets (Get-ActiveDatabase)
                Write-Host ('Administrateurs : ' + (Get-Secret 'Admin' $accounts))
                Write-Host ('Voyageurs : ' + (Get-Secret 'Voyageur' $accounts))
            }
            Show-Links
            Start-Process $baseUrl
        }
    }
} finally {
    if ($lock) { $lock.Dispose() }
    foreach ($key in $environmentKeys) { [Environment]::SetEnvironmentVariable($key,$oldEnvironment[$key],'Process') }
    Pop-Location
}
