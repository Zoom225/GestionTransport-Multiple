[CmdletBinding()]
param([switch]$Start, [switch]$TestParcours, [switch]$SkipDocker, [switch]$Resume)

$ErrorActionPreference = 'Stop'
if ($SkipDocker -and ($Start -or $TestParcours)) {
    throw '-SkipDocker compile uniquement Java et Angular ; retirer -Start/-TestParcours.'
}
if ($TestParcours) { $Start = $true }
$root = $PSScriptRoot
$logRoot = Join-Path $root ('.local-validation/compile-all/' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Force $logRoot | Out-Null
$results = New-Object 'System.Collections.Generic.List[object]'
$validationFile = Join-Path $root '.local-validation/compile-all/validations.json'
$validationKey = $null
$verified = $null
$savedEnvironment = @{}
foreach ($key in @('MAVEN_OPTS','JAVA_TOOL_OPTIONS','NODE_OPTIONS','NG_BUILD_MAX_WORKERS')) {
    $savedEnvironment[$key] = [Environment]::GetEnvironmentVariable($key,'Process')
}

function Protect-Output([string]$Line) {
    if ($Line -match 'Picked up JAVA_TOOL_OPTIONS|Authorization:|password_hash') { return '[sortie sensible masquee]' }
    foreach ($key in @('DB_PASSWORD','JWT_SECRET','DEMO_PASSWORD','DEMO_ADMIN_PASSWORD','DEMO_VOYAGEUR_PASSWORD','TFE_POSTGRES_PASSWORD')) {
        $secret = [Environment]::GetEnvironmentVariable($key,'Process')
        if ($secret -and $secret.Length -ge 4) { $Line = $Line.Replace($secret, '[masque]') }
    }
    $Line = $Line -replace '\beyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\b','[JWT masque]'
    $Line = $Line -replace '(https?://)[^/@\s:]+:[^/@\s]+@','$1[masque]@'
    return ($Line -replace '(?i)("?(?:password|JWT_SECRET|DB_PASSWORD|jwt\.secret)"?\s*[:=]\s*)("[^"]*"|[^\s,;]+)','$1[masque]')
}

function Get-CompilationInputs {
    @(Get-Item pom.xml,mvnw.cmd,Dockerfile,.dockerignore,scripts/test-all.ps1,scripts/schema-cote-ivoire.sql,scripts/schema-transport.sql,scripts/verifier-dependances-frontend.cjs) +
        @(Get-ChildItem src,.mvn,frontend/src,frontend/scripts,frontend/public,scripts/migrations -Recurse -File) +
        @(Get-ChildItem frontend -File | Where-Object Extension -in @('.json','.js','.cjs','.mjs'))
}

function Get-CompilationKey([bool]$Postgres) {
    $parts = @('version-cache=1', "postgres=$Postgres")
    foreach ($file in (Get-CompilationInputs | Sort-Object FullName -Unique)) {
        $parts += $file.FullName.Substring($root.Length) + ':' + (Get-FileHash -LiteralPath $file.FullName).Hash
    }
    foreach ($file in @('java-21.log','node-24.log')) { $parts += (Get-FileHash (Join-Path $logRoot $file)).Hash }
    foreach ($envValue in (Get-ChildItem Env: | Where-Object Name -match '^(JAVA_|MAVEN_|NODE_|NG_|DB_|JWT_|SPRING_|TRANSPORT_|RESERVATION_|RESTRICTION_|LATE_|NO_SHOW_|DRIVER_|APP_)' | Sort-Object Name)) {
        $parts += $envValue.Name + '=' + $envValue.Value
    }
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes(($parts -join "`n")))) }
    finally { $sha.Dispose() }
}

function Get-BuildArtifactsKey {
    $jar = Join-Path $root 'target/gestiontransport-multiple-0.0.1-SNAPSHOT.jar'
    $dist = Join-Path $root 'frontend/dist/frontend/browser'
    if (!(Test-Path $jar) -or !(Test-Path (Join-Path $dist 'index.html'))) { return '' }
    return ((@(Get-Item $jar) + @(Get-ChildItem $dist -Recurse -File) | Sort-Object FullName | ForEach-Object {
        $_.FullName.Substring($root.Length) + ':' + (Get-FileHash -LiteralPath $_.FullName).Hash
    }) -join "`n")
}

function Invoke-Native([string]$Program, [string[]]$Arguments, [string]$Log) {
    # Les avertissements stderr ne sont pas des echecs ; seul le code retour tranche.
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & $Program @Arguments 2>&1 | ForEach-Object {
            Protect-Output ([string]$_) | Out-File -LiteralPath $Log -Append -Encoding utf8
        }
        $code = $LASTEXITCODE
    } finally { $ErrorActionPreference = $previous }
    if ($code -ne 0) { throw "Code retour $code. Journal : $Log" }
}

function Invoke-Stage([string]$Name, [scriptblock]$Action) {
    $log = Join-Path $logRoot ($Name + '.log')
    if ($Resume -and $verified -and $Name -in @('backend','tests-frontend','build-frontend')) {
        $proof = $verified.results | Where-Object { $_.Etape -eq $Name -and $_.Etat -eq 'OK' }
        if ($proof -and (Test-Path -LiteralPath $proof.Journal)) {
            $results.Add([pscustomobject]@{Etape=$Name;Etat='OK';Secondes=0;Journal=$proof.Journal;Reutilise=$true;Preuve=$verified.preuve})
            Write-Host "[$Name] OK (validation precedente reutilisee ; sources et artefacts identiques)"
            return $true
        }
    }
    Write-Host "[$Name] En cours..."
    $timer = [Diagnostics.Stopwatch]::StartNew()
    try {
        & $Action $log
        $results.Add([pscustomobject]@{Etape=$Name;Etat='OK';Secondes=[math]::Round($timer.Elapsed.TotalSeconds);Journal=$log})
        Write-Host "[$Name] OK"
        return $true
    } catch {
        $message = Protect-Output $_.Exception.Message
        $message | Out-File -LiteralPath $log -Append -Encoding utf8
        $results.Add([pscustomobject]@{Etape=$Name;Etat='ECHEC';Secondes=[math]::Round($timer.Elapsed.TotalSeconds);Journal=$log})
        Write-Host "[$Name] ECHEC : $message" -ForegroundColor Red
        return $false
    }
}

function Test-FrontendDependencies {
    # Node sait lire la cle JSON vide du lockfile, contrairement a PowerShell 5.1.
    & node.exe (Join-Path $root 'scripts/verifier-dependances-frontend.cjs') | Out-Null
    if ($LASTEXITCODE -gt 1) { throw 'Verification du verrou frontend impossible.' }
    return $LASTEXITCODE -eq 0
}

Push-Location $root
try {
    if (!$env:MAVEN_OPTS) { $env:MAVEN_OPTS = '-Xmx512m' }
    if (!$env:JAVA_TOOL_OPTIONS) { $env:JAVA_TOOL_OPTIONS = '-Xmx768m' }
    if (!$env:NODE_OPTIONS) { $env:NODE_OPTIONS = '--max-old-space-size=1536' }
    $env:NG_BUILD_MAX_WORKERS = '1'
    $javaOk = Invoke-Stage 'java-21' {
        param($log)
        $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { (Get-Command java.exe).Source }
        Invoke-Native $java @('-version') $log
        if ((Get-Content -Raw $log) -notmatch 'version "21\.') { throw 'Java 21 requis ; verifier JAVA_HOME.' }
        if (!(Test-Path './mvnw.cmd')) { throw 'Maven Wrapper absent.' }
    }
    $nodeOk = Invoke-Stage 'node-24' {
        param($log)
        Invoke-Native 'node.exe' @('--version') $log
        if ((Get-Content -Raw $log) -notmatch '(?m)^v24\.') { throw 'Node.js 24 requis.' }
        Invoke-Native 'npm.cmd' @('--version') $log
    }
    $dockerOk = $false
    if (!$SkipDocker) {
        $dockerOk = Invoke-Stage 'docker' { param($log) Invoke-Native 'docker.exe' @('info') $log }
        if ($dockerOk) {
            $imageOk = Invoke-Stage 'image-docker' {
                param($log)
                $inputs = @(Get-Item Dockerfile,pom.xml,.dockerignore) + @(Get-ChildItem src -Recurse -File)
                $content = ($inputs | Sort-Object FullName | ForEach-Object { $_.FullName.Substring($root.Length) + ':' + (Get-FileHash -LiteralPath $_.FullName).Hash }) -join "`n"
                $sha = [Security.Cryptography.SHA256]::Create()
                try { $hash = [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($content))) } finally { $sha.Dispose() }
                $cache = Join-Path $root '.local-validation/compile-all/image.json'
                $ErrorActionPreference = 'Continue'
                $imageId = & docker.exe image inspect --format '{{.Id}}' gestiontransport:local 2>$null
                $ErrorActionPreference = 'Stop'
                if ($LASTEXITCODE -eq 0 -and (Test-Path $cache)) {
                    $saved = Get-Content -Raw $cache | ConvertFrom-Json
                    if ($saved.hash -eq $hash -and $saved.id -eq [string]$imageId) {
                        'Image existante identique aux sources : reutilisee.' | Out-File $log
                        return
                    }
                }
                Invoke-Native 'docker.exe' @('build','--tag','gestiontransport:local','.') $log
                $imageId = & docker.exe image inspect --format '{{.Id}}' gestiontransport:local
                if ($LASTEXITCODE) { throw 'Image construite introuvable.' }
                @{hash=$hash;id=[string]$imageId} | ConvertTo-Json | Set-Content -LiteralPath $cache -Encoding utf8
            }
        }
    } else { Write-Host 'Docker et PostgreSQL exclus explicitement (-SkipDocker).' }
    if ($javaOk -and $nodeOk) {
        $validationKey = Get-CompilationKey $dockerOk
        if ($Resume -and (Test-Path $validationFile)) {
            $candidate = Get-Content -Raw $validationFile | ConvertFrom-Json
            if ($candidate.key -eq $validationKey -and $candidate.artifacts -eq (Get-BuildArtifactsKey)) { $verified = $candidate }
            else { Write-Host 'Preuve de reprise invalidee : validations executees normalement.' }
        }
        elseif ($Resume) { Write-Host 'Aucune empreinte anterieure : validation complete obligatoire avant la premiere reprise.' }
    }
    $backendOk = $false
    if ($javaOk) {
        $backendOk = Invoke-Stage 'backend' {
            param($log)
            if ($dockerOk) {
                # Ce script execute deja clean verify avec PostgreSQL isole.
                Invoke-Native 'powershell.exe' @('-NoProfile','-File','./scripts/test-all.ps1','-NoIdeConfig') $log
            } else {
                Invoke-Native './mvnw.cmd' @('clean','verify') $log
                Write-Host 'Backend compile ; tests PostgreSQL opt-in non valides sans Docker.'
            }
        }
    }
    $frontendOk = $false
    if ($nodeOk) {
        $dependenciesOk = Invoke-Stage 'dependances-frontend' {
            param($log)
            if (!(Test-FrontendDependencies)) { Invoke-Native 'npm.cmd' @('--prefix','frontend','ci') $log }
            else { 'Dependances du verrou presentes : reutilisees.' | Out-File $log }
        }
        if ($dependenciesOk) {
            $testsOk = Invoke-Stage 'tests-frontend' { param($log) Invoke-Native 'npm.cmd' @('--prefix','frontend','test') $log }
            $buildOk = Invoke-Stage 'build-frontend' { param($log) Invoke-Native 'npm.cmd' @('--prefix','frontend','run','build') $log }
            $frontendOk = $testsOk -and $buildOk
        }
    }
    if ($Start) {
        if ($dockerOk -and $imageOk -and $backendOk -and $frontendOk) {
            $startOk = Invoke-Stage 'demarrage' {
                param($log)
                $actions = @('Prepare','Start','Status')
                if ($TestParcours) { $actions += 'Test' }
                # L'invocation directe laisse au lanceur la gestion des serveurs persistants.
                foreach ($action in $actions) {
                    & (Join-Path $root 'demo.ps1') -Action $action -Parcours:($action -eq 'Test') *>&1 |
                        ForEach-Object { Protect-Output ([string]$_) | Out-File -LiteralPath $log -Append -Encoding utf8 }
                }
            }
        } else {
            $results.Add([pscustomobject]@{Etape='demarrage';Etat='BLOQUE';Secondes=0;Journal='Prerequis ou compilation en echec'})
        }
    }
} finally {
    $proofRows = @($results | Where-Object { $_.Etape -in @('backend','tests-frontend','build-frontend') -and $_.Etat -eq 'OK' })
    if ($validationKey -and $proofRows.Count -eq 3 -and (Get-CompilationKey $dockerOk) -eq $validationKey) {
        @{key=$validationKey;artifacts=(Get-BuildArtifactsKey);results=$proofRows;preuve=(Join-Path $logRoot 'bilan.json')} |
            ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $validationFile -Encoding utf8
    }
    foreach ($key in $savedEnvironment.Keys) { [Environment]::SetEnvironmentVariable($key,$savedEnvironment[$key],'Process') }
    Pop-Location
    $results | Format-Table Etape,Etat,Secondes -AutoSize | Out-Host
    $results | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $logRoot 'bilan.json') -Encoding utf8
    Write-Host "Journaux locaux : $logRoot"
}
if (@($results | Where-Object Etat -ne 'OK').Count) { exit 1 }
exit 0
