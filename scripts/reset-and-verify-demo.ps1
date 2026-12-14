# Vérification de l'environnement belge historique. Pour la démo ivoirienne, utiliser demo.ps1 Test.
[CmdletBinding()]
param(
    [switch]$UseIntelliJDatabaseConfig,
    [switch]$ResetAdminDemoAccounts,
    [switch]$VerifyOnly,
    [string]$Backup
)
$ErrorActionPreference = 'Stop'

$previousPassword = [Environment]::GetEnvironmentVariable('DB_PASSWORD', 'Process')
$loadIntelliJ = $UseIntelliJDatabaseConfig -or [string]::IsNullOrEmpty($previousPassword)
try {
    if ($loadIntelliJ) {
        $idea = Join-Path (Split-Path $PSScriptRoot -Parent) '.idea/workspace.xml'
        try {
            $settings = [xml][IO.File]::ReadAllText($idea)
        } catch {
            throw 'Impossible de lire la configuration locale IntelliJ.'
        }
        $configurations = $settings.SelectNodes("//configuration[@name='GestionTransportApplication']")
        if ($configurations.Count -ne 1) {
            throw 'Une configuration IntelliJ nommee GestionTransportApplication est requise.'
        }
        $envs = @{}
        foreach ($entry in $configurations[0].SelectNodes('envs/env')) {
            $envs[$entry.GetAttribute('name')] = $entry.GetAttribute('value')
        }
        if ($envs['DB_URL'] -cnotmatch '^jdbc:postgresql://(localhost|127\.0\.0\.1):5440/transportService$' -or
            $envs['DB_USER'] -cne 'transport' -or [string]::IsNullOrEmpty($envs['DB_PASSWORD'])) {
            throw 'La configuration IntelliJ doit cibler transportService sur le port 5440 avec le role transport.'
        }
        [Environment]::SetEnvironmentVariable('DB_PASSWORD', $envs['DB_PASSWORD'], 'Process')
    }

    if (!$VerifyOnly) {
        $resetOptions = @{ VoyageursOnly = !$ResetAdminDemoAccounts }
        if ($Backup) { $resetOptions.Backup = $Backup }
        & (Join-Path $PSScriptRoot 'reset-demo-passwords.ps1') @resetOptions
    }
    & (Join-Path $PSScriptRoot 'verify-login.ps1') -AllDemoAccounts
} finally {
    if ($loadIntelliJ) {
        [Environment]::SetEnvironmentVariable('DB_PASSWORD', $previousPassword, 'Process')
    }
}
