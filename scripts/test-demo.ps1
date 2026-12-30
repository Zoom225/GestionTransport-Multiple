param([string]$AdminPassword, [string]$VoyageurPassword, [switch]$Parcours)
$ErrorActionPreference = 'Stop'
$base = if ($env:DEMO_VALIDATION_BASE_URL) { $env:DEMO_VALIDATION_BASE_URL } else { 'http://localhost:4200' }
$backend = if ($env:DEMO_VALIDATION_BACKEND_URL) { $env:DEMO_VALIDATION_BACKEND_URL } else { 'http://localhost:8080' }

function Assert($Condition, [string]$Message) {
    if (!$Condition) { throw $Message }
}

function Request([string]$Method, [string]$Url, [int[]]$Status, [string]$Token, $Payload, [hashtable]$ExtraHeaders) {
    $headers = @{ Origin = $base }
    if ($Token) { $headers.Authorization = "Bearer $Token" }
    if ($ExtraHeaders) { foreach ($key in $ExtraHeaders.Keys) { $headers[$key] = $ExtraHeaders[$key] } }
    $arguments = @{ UseBasicParsing=$true; Method=$Method; Uri=$Url; Headers=$headers; TimeoutSec=15 }
    if ($null -ne $Payload) {
        $arguments.ContentType='application/json; charset=utf-8'
        $arguments.Body=[Text.Encoding]::UTF8.GetBytes(($Payload | ConvertTo-Json -Depth 6 -Compress))
    }
    try { $response = Invoke-WebRequest @arguments }
    catch {
        $http = $_.Exception.Response
        if ($http -and [int]$http.StatusCode -in $Status) { return }
        if ($http) { throw "$Method $Url : HTTP $([int]$http.StatusCode), attendu $Status." }
        throw "$Method $Url : serveur indisponible."
    }
    Assert ([int]$response.StatusCode -in $Status) "$Method $Url : HTTP $($response.StatusCode), attendu $Status."
    $response
}

function Json($Response) {
    $json = [Text.Encoding]::UTF8.GetString($Response.RawContentStream.ToArray())
    ConvertFrom-Json -InputObject $json | ForEach-Object { $_ }
}

$cors = Request OPTIONS "$backend/api/voyageurs/me" 200 '' $null @{
    'Access-Control-Request-Method'='GET'; 'Access-Control-Request-Headers'='Authorization'
}
Assert ($cors.Headers['Access-Control-Allow-Origin'] -eq $base) 'Origine CORS locale absente.'
Request OPTIONS "$backend/api/voyageurs/me" 403 '' $null @{
    Origin='http://localhost:56660'; 'Access-Control-Request-Method'='GET'
} | Out-Null
Request GET "$backend/swagger-ui/index.html" 200 | Out-Null
$api = Json (Request GET "$backend/v3/api-docs" 200)
Assert ($api.paths.'/api/trajets/public' -and $api.paths.'/api/paiements/reservation/{reservationId}/pay') 'Contrat OpenAPI incomplet.'
Request GET "$base/api/voyageurs/me" 401 | Out-Null

$sessions = @{}
$accounts = [ordered]@{
    G1001='GLOBAL'; S10001='AGENCE'; L10001='LIBRE'; F10002='LIBRE'
    'admin@transport.com'='GLOBAL'; 'admin.lyon@transport.com'='AGENCE'
}
foreach ($account in $accounts.Keys) {
    $admin = $account.Contains('@')
    $field = if ($admin) { 'email' } else { 'matricule' }
    $path = if ($admin) { 'auth/login' } else { 'voyageurs/login' }
    $password = if ($admin) { $AdminPassword } else { $VoyageurPassword }
    $body = @{ $field=$account; password=$password }
    $session = Json (Request POST "$base/api/$path" 200 '' $body)
    $category = if ($admin) { $session.role } else { $session.typeVoyageur }
    Assert ($session.token -and $category -eq $accounts[$account]) "JWT ou profil invalide pour $account."
    $body.password = [guid]::NewGuid().ToString()
    Request POST "$base/api/$path" 401 '' $body | Out-Null
    $allowed = if ($admin) { 'voyageurs' } else { 'voyageurs/me' }
    $denied = if ($admin) { 'voyageurs/me' } else { 'voyageurs' }
    Request GET "$base/api/$allowed" 200 $session.token | Out-Null
    Request GET "$base/api/$denied" 403 $session.token | Out-Null
    $sessions[$account] = $session
    Write-Output "$account OK (200, 401, JWT, profil et 403)"
}

$globalAdmin = $sessions['admin@transport.com'].token
$localAdmin = $sessions['admin.lyon@transport.com'].token
$globalTrips = @(Json (Request GET "$base/api/trajets" 200 $globalAdmin))
$localTrips = @(Json (Request GET "$base/api/trajets" 200 $localAdmin))
Assert ($localTrips.Count -gt 0 -and $globalTrips.Count -gt $localTrips.Count) 'Périmètre des administrateurs invalide.'
# Le périmètre d'agence est contrôlé par une exception métier (HTTP 400).
Request GET "$base/api/trajets/agence/2" 400 $localAdmin | Out-Null
$trip = @(Json (Request GET "$base/api/trajets/public?depart=YOPOUGON&arrivee=PLATEAU" 200))
Assert ($trip.Count -eq 1 -and $trip[0].id -eq 1 -and $trip[0].prixParPassager -eq 2500) 'Trajet de référence absent.'
Assert ($trip[0].villeDepartLibelle -eq 'Yopougon' -and $trip[0].villeArriveeLibelle -eq 'Plateau') 'Libellés du catalogue absents.'
$penalise = $sessions['F10002']
$sanctions = @(Json (Request GET "$base/api/voyageurs/me/sanctions" 200 $penalise.token))
Assert ($sanctions.Count -eq 1 -and $sanctions[0].motif -and $sanctions[0].debut -and $sanctions[0].fin -and $sanctions[0].montant -eq 10000) 'Historique de sanction incomplet.'
Write-Output 'CORS, proxy, Swagger, OpenAPI, agences, recherche et sanction OK.'

if (!$Parcours) { return }
$lieux = @(Json (Request GET "$base/api/trajets/lieux" 200))
Assert ($lieux.Count -eq 119) 'Catalogue des lieux ivoiriens incomplet.'
$pointAbobo = $lieux | Where-Object id -eq 'osm-n1140749261'
$pointYopougon = $lieux | Where-Object id -eq 'osm-w302522522'
$libre = $sessions['L10001']
$agence = $sessions['S10001']
$global = $sessions['G1001']
$profilLibre = Json (Request GET "$base/api/voyageurs/me" 200 $libre.token)
$profilAgence = Json (Request GET "$base/api/voyageurs/me" 200 $agence.token)
Assert (!$profilLibre.agenceId -and $profilAgence.agenceId -eq 1) 'Rattachement des profils de référence incohérent.'
$reservations = @(Json (Request GET "$base/api/reservations/voyageur/$($libre.id)" 200 $libre.token))
$pending = $reservations | Where-Object { $_.trajetId -eq 1 -and $_.statut -eq 'EN_ATTENTE' }
Assert ($pending -and $pending.paiement.montant -eq 2500) 'Lancer Reset pour préparer le paiement temporaire.'
Assert (@($reservations | Where-Object statut -eq 'EXPIREE').Count -eq 1) 'Historique expiré absent.'

Request POST "$base/api/reservations" 400 $penalise.token @{trajetId=1; voyageurId=$penalise.id} | Out-Null
Request POST "$base/api/reservations" 400 $agence.token @{trajetId=3; voyageurId=$agence.id} | Out-Null
Request POST "$base/api/reservations" 400 $libre.token @{trajetId=3; voyageurId=$libre.id} | Out-Null
Request POST "$base/api/reservations" 400 $agence.token @{trajetId=5; voyageurId=$agence.id} | Out-Null
$stale = @(Json (Request GET "$base/api/reservations/voyageur/$($agence.id)" 200 $agence.token)) |
    Where-Object { $_.trajetId -eq 10 -and $_.statut -eq 'EN_ATTENTE' }
Assert ($stale) 'Réservation de contrôle du délai absente.'
Request POST "$base/api/paiements/reservation/$($stale.id)/pay" 400 $agence.token @{} | Out-Null
$historiqueAgence = @(Json (Request GET "$base/api/reservations/voyageur/$($agence.id)" 200 $agence.token))
Assert (@($historiqueAgence | Where-Object { $_.statut -eq 'ANNULEE' -and $_.paiement.statut -eq 'REMBOURSE' }).Count -eq 1) 'Historique du remboursement absent.'

# Le trajet interurbain de Bouaké à J+18 est réservable par GLOBAL.
$billetGlobal = Json (Request POST "$base/api/reservations" 201 $global.token @{trajetId=7; voyageurId=$global.id})
Request POST "$base/api/reservations" 400 $global.token @{trajetId=7; voyageurId=$global.id} | Out-Null
Request POST "$base/api/paiements/reservation/$($billetGlobal.id)/pay" 200 $global.token @{} | Out-Null
$confirmationGlobal = Json (Request GET "$base/api/reservations/$($billetGlobal.id)" 200 $global.token)
Assert ($confirmationGlobal.statut -eq 'CONFIRMEE' -and $confirmationGlobal.paiement.montant -eq 2500) 'Confirmation GLOBAL absente.'
Request PATCH "$base/api/reservations/$($billetGlobal.id)/cancel" @(200,204) $global.token @{} | Out-Null
$annulationGlobal = Json (Request GET "$base/api/reservations/$($billetGlobal.id)" 200 $global.token)
Assert ($annulationGlobal.statut -eq 'ANNULEE' -and $annulationGlobal.paiement.statut -eq 'REMBOURSE') 'Remboursement GLOBAL absent.'

$payment = Json (Request POST "$base/api/paiements/reservation/$($pending.id)/pay" 200 $libre.token @{})
Assert ($payment.statut -eq 'PAYE' -and $payment.montant -eq 2500) 'Paiement simulé non validé.'
$after = Json (Request GET "$base/api/reservations/$($pending.id)" 200 $libre.token)
Assert ($after.statut -eq 'CONFIRMEE') 'Réservation non confirmée.'
$points = Json (Request GET "$base/api/trajets/1/rendez-vous" 200 $libre.token)
Assert ($points.depart.lieu -eq $pointYopougon.nom -and $points.depart.zone -eq $pointYopougon.zone -and $points.arrivee.lieu) 'Rendez-vous exacts de la fixture absents.'
Request POST "$base/api/paiements/reservation/$($pending.id)/pay" 400 $libre.token @{} | Out-Null
Request PATCH "$base/api/reservations/$($pending.id)/cancel" @(200,204) $libre.token @{} | Out-Null
$after = Json (Request GET "$base/api/reservations/$($pending.id)" 200 $libre.token)
Assert ($after.statut -eq 'ANNULEE' -and $after.paiement.statut -eq 'REMBOURSE') 'Remboursement simulé absent.'
$created = Json (Request POST "$base/api/reservations" 201 $agence.token @{trajetId=1; voyageurId=$agence.id})
Assert ($created.statut -eq 'EN_ATTENTE' -and $created.paiement.montant -eq 2500) 'Nouvelle réservation incohérente.'
Request PATCH "$base/api/reservations/$($created.id)/cancel" @(200,204) $agence.token @{} | Out-Null

$localDate = [DateTimeOffset]::UtcNow.Date
$newTrip = @{vehiculeId=4; trajetDate=$localDate.AddDays(2).AddHours(13).ToString('s')
    trajetType='PUBLIC'; villeDepart='ABOBO'; villeArrivee='YOPOUGON'
    geographie=@{typeDeplacement='DISTRICT_ABIDJAN'; depart=@{zone=$pointAbobo.zone;lieu=$pointAbobo.nom};arrivee=@{zone=$pointYopougon.zone;lieu=$pointYopougon.nom}}}
Request POST "$base/api/trajets" 400 $penalise.token $newTrip | Out-Null
Request POST "$base/api/trajets" 201 $global.token $newTrip | Out-Null
$trajetAgence = $newTrip.Clone()
$trajetAgence.vehiculeId = 3
Request POST "$base/api/trajets" 400 $agence.token $trajetAgence | Out-Null
$trajetAgence.vehiculeId = 2
Request POST "$base/api/trajets" 201 $agence.token $trajetAgence | Out-Null

$prive = $newTrip.Clone()
$prive.trajetDate = $localDate.AddDays(2).AddHours(16).ToString('s')
$prive.trajetType = 'PRIVE'
$prive.consentementFinancier = $true
$trajetInvite = Json (Request POST "$base/api/trajets" 201 $global.token $prive)
$invitation = @{trajetId=$trajetInvite.id; inviteeMatricules=@('S10001')}
Request POST "$base/api/reservations/private-invites" 403 $libre.token $invitation | Out-Null
$invites = @(Json (Request POST "$base/api/reservations/private-invites" 201 $global.token $invitation))
Assert ($invites.Count -eq 1 -and $invites[0].statut -eq 'EN_ATTENTE') 'Invitation privée absente.'

Request POST "$base/api/trajets/8/sanction/pay" @(200,204) $penalise.token @{} | Out-Null
$after = @(Json (Request GET "$base/api/voyageurs/me/sanctions" 200 $penalise.token))
Assert ($after[0].payee -and $after[0].active) 'La régularisation doit conserver la suspension en cours.'
Request POST "$base/api/reservations" 400 $penalise.token @{trajetId=1; voyageurId=$penalise.id} | Out-Null
Write-Output 'Réservation, paiement à 2 500 FCFA, refus de doublon, confirmation, annulation, remboursement, création et régularisation OK.'
