const assert = require('node:assert/strict');
const { execFileSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || '../.local-validation/ui/browser/node_modules/playwright');

const root = path.resolve(__dirname, '..');
const state = path.join(root, '.local-validation/ci-demo/database.txt');
const database = fs.readFileSync(state, 'utf8').trim();
assert.match(database, /^transport_demo_ci_[0-9a-f]{12}$/);
assert.ok(process.env.DEMO_VOYAGEUR_PASSWORD, 'Charger le mot de passe fictif du lanceur dans la session.');
const front = process.env.DEMO_VALIDATION_BASE_URL || 'http://localhost:4200';
const back = process.env.DEMO_VALIDATION_BACKEND_URL || 'http://localhost:8080';
const output = path.join(root, '.local-validation/remboursement-tfe', database);
const amount = /(?:2[\s,]?500\s*FCFA|FCFA\s*2[\s,]?500)/;
const report = { database, etapes: [] };
fs.mkdirSync(output, { recursive: true });

function psql(db, role, query) {
  const sql = `BEGIN READ ONLY; ${query}; ROLLBACK;`;
  return execFileSync('docker', [
    'compose', 'exec', '-T', 'postgres', 'psql', '-XqAt', '-U', role, '-d', db, '-v', 'ON_ERROR_STOP=1', '-c', sql
  ], { cwd: root, encoding: 'utf8', timeout: 15000 }).trim();
}

const role = psql('postgres', 'transport', "SELECT 1 FROM pg_roles WHERE rolname='transport_demo'") === '1'
  ? 'transport_demo' : 'transport';
const read = (query) => JSON.parse(psql(database, role, query));

function reservationState(id) {
  assert.ok(Number.isSafeInteger(id) && id > 0);
  return read(`SELECT json_build_object(
    'reservation', r.statut, 'paiement', p.statut, 'paiementId', p.id, 'montant', p.montant,
    'datePaiement', p.date_paiement, 'passagers', t.nb_passagers_actuels,
    'confirmations', (SELECT count(*) FROM reservations c WHERE c.trajet_id=t.id AND c.statut='CONFIRMEE'),
    'ecritures', (SELECT count(*) FROM paiements h WHERE h.reservation_id=r.id))
    FROM reservations r JOIN paiements p ON p.reservation_id=r.id JOIN trajets t ON t.id=r.trajet_id
    JOIN voyageurs v ON v.id=r.voyageur_id WHERE r.id=${id} AND v.matricule='G1001'`);
}

function observe(stage, id, reservation, paiement, passagers) {
  const snapshot = reservationState(id);
  assert.equal(snapshot.reservation, reservation);
  assert.equal(snapshot.paiement, paiement);
  assert.equal(snapshot.montant, 2500);
  assert.equal(snapshot.passagers, passagers);
  assert.equal(snapshot.confirmations, passagers);
  assert.equal(snapshot.ecritures, 1);
  report.etapes.push({ stage, ...snapshot });
  return snapshot;
}

function statusAsG1001(page, method, url) {
  return page.evaluate(async ({ method, url }) => {
    const session = JSON.parse(localStorage.getItem('gestiontransport_voyageur_session'));
    const response = await fetch(url, {
      method,
      headers: { Authorization: `Bearer ${session.token}`, 'Content-Type': 'application/json' },
      body: '{}'
    });
    return response.status;
  }, { method, url });
}

async function main() {
  const trip = read(`SELECT json_build_object('id',id,'passagers',nb_passagers_actuels,
    'date',date_debut::date::text,'heure',to_char(date_debut,'HH24:MI'))
    FROM trajets WHERE ville_depart='YAMOUSSOUKRO' AND ville_arrivee='BOUAKE'
    AND date_debut::date = (CURRENT_TIMESTAMP AT TIME ZONE 'Africa/Abidjan')::date + 18`);
  assert.equal(read(`SELECT to_json(count(*)) FROM pg_stat_activity WHERE datname=current_database()
    AND application_name='PostgreSQL JDBC Driver'`) > 0, true, 'Démarrer la base de présentation avec demo.ps1.');

  const browser = await chromium.launch({ headless: true, ...(process.env.EDGE_PATH
    ? { executablePath: process.env.EDGE_PATH } : {}) });
  try {
    const page = await browser.newPage({ locale: 'fr-CI', timezoneId: 'Europe/Brussels', viewport: { width: 1440, height: 900 } });
    const faults = [];
    page.on('pageerror', (error) => faults.push(error.message));
    await page.goto(front + '/voyageur');
    await page.locator('[formcontrolname=matricule]').fill('G1001');
    await page.locator('[formcontrolname=password]').fill(process.env.DEMO_VOYAGEUR_PASSWORD);
    await page.locator('button[type=submit]').click();
    await page.waitForURL('**/voyageur/profile');
    await page.goto(front + '/voyageur/trajets');
    const search = page.locator('app-trajet-search');
    for (const [control, option] of [
      ['typeDeplacement', /Interurbain/], ['depart', 'Yamoussoukro'], ['arrivee', 'Bouaké']
    ]) {
      await search.locator(`[formcontrolname=${control}]`).click();
      await page.getByRole('option', { name: option }).click();
    }
    await search.locator('[formcontrolname=date]').fill(trip.date);
    const searched = page.waitForResponse((response) =>
      response.url().includes('/api/trajets/public?') && new URL(response.url()).searchParams.get('date') === trip.date);
    await search.locator('button[type=submit]').click();
    const results = await (await searched).json();
    assert.ok(results.some((result) => result.id === trip.id));
    const tripCard = page.locator(`[data-trajet-id="${trip.id}"]`);
    const available = `Places passagers disponibles : ${4 - trip.passagers} sur 4`;
    await tripCard.getByText(available, { exact: true }).waitFor();

    const created = page.waitForResponse((response) =>
      response.url().endsWith('/api/reservations') && response.request().method() === 'POST');
    await tripCard.getByRole('button', { name: 'Rejoindre le voyage', exact: true }).click();
    const creation = await created;
    assert.equal(creation.status(), 201);
    const booking = await creation.json();
    const initial = observe('Réservation', booking.id, 'EN_ATTENTE', 'EN_ATTENTE', trip.passagers);
    assert.equal(initial.datePaiement, null);

    await page.goto(front + '/voyageur/reservations');
    const card = page.locator('mat-card').filter({
      has: page.locator('mat-card-title').filter({ hasText: new RegExp(`#${booking.id}\\b`) })
    });
    const [y, m, d] = trip.date.split('-');
    assert.match(await card.locator('mat-card-subtitle').innerText(), new RegExp(`${d}/${m}/${y} ${trip.heure}`));
    const payUrl = `/api/paiements/reservation/${booking.id}/pay`;
    const paid = page.waitForResponse((response) =>
      response.url().endsWith(payUrl) && response.request().method() === 'POST');
    await card.getByRole('button', { name: 'Payer', exact: true }).click();
    const payment = await paid;
    assert.equal(payment.status(), 200);
    assert.equal((await payment.json()).statut, 'PAYE');
    const confirmed = observe('Paiement et confirmation', booking.id, 'CONFIRMEE', 'PAYE', trip.passagers + 1);
    assert.equal(confirmed.paiementId, initial.paiementId);
    assert.ok(confirmed.datePaiement);
    await card.getByText(/^Confirm[eé]e$/).waitFor();
    await card.screenshot({ path: path.join(output, 'paiement-confirme.png') });
    assert.equal(await statusAsG1001(page, 'POST', payUrl), 400);
    assert.deepEqual(reservationState(booking.id), confirmed);

    const past = read(`SELECT to_json(r.id) FROM reservations r JOIN trajets t ON t.id=r.trajet_id
      JOIN voyageurs v ON v.id=r.voyageur_id WHERE v.matricule='G1001' AND r.statut='CONFIRMEE'
      AND t.date_debut < CURRENT_TIMESTAMP AT TIME ZONE 'Africa/Abidjan' ORDER BY r.id LIMIT 1`);
    const historical = reservationState(past);
    assert.equal(await statusAsG1001(page, 'PATCH', `/api/reservations/${past}/cancel`), 400);
    assert.deepEqual(reservationState(past), historical);

    await card.getByRole('button', { name: 'Annuler', exact: true }).click();
    await card.getByText('Confirmer l’annulation de cette réservation ?').waitFor();
    assert.deepEqual(reservationState(booking.id), confirmed);
    const cancelUrl = `/api/reservations/${booking.id}/cancel`;
    const cancelled = page.waitForResponse((response) =>
      response.url().endsWith(cancelUrl) && response.request().method() === 'PATCH');
    await card.getByRole('button', { name: 'Confirmer', exact: true }).click();
    assert.equal((await cancelled).status(), 204);
    const refunded = observe('Annulation et remboursement', booking.id, 'ANNULEE', 'REMBOURSE', trip.passagers);
    assert.equal(refunded.paiementId, confirmed.paiementId);
    assert.equal(refunded.datePaiement, confirmed.datePaiement);
    assert.equal(await statusAsG1001(page, 'PATCH', cancelUrl), 400);
    assert.deepEqual(reservationState(booking.id), refunded);
    report.refusDoublePaiementDoubleAnnulationEtDepartPasse = true;
    await page.getByRole('status').filter({ hasText: /remboursé dans le cadre de la simulation/ }).waitFor();
    await card.getByText('Annulée', { exact: true }).waitFor();
    await card.getByText('Remboursé', { exact: true }).waitFor();
    assert.match(await card.innerText(), amount);
    for (const action of ['Payer', 'Annuler']) {
      assert.equal(await card.getByRole('button', { name: action, exact: true }).isDisabled(), true);
    }
    await card.screenshot({ path: path.join(output, 'remboursement.png') });
    await page.setViewportSize({ width: 375, height: 850 });
    await card.screenshot({ path: path.join(output, 'remboursement-mobile.png') });
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    await page.reload();
    await card.getByText('Remboursé', { exact: true }).waitFor();
    await page.goto(front + '/voyageur/payments');
    const history = page.locator('.pay-card').filter({
      has: page.locator('.pay-card-id').filter({ hasText: new RegExp(`#${refunded.paiementId}\\b`) })
    });
    await history.getByText('Remboursé', { exact: true }).waitFor();
    assert.match(await history.innerText(), amount);
    await page.goto(front + '/voyageur/trajets');
    await tripCard.getByText(available, { exact: true }).waitFor();

    const swagger = await page.request.get(back + '/v3/api-docs');
    assert.equal(swagger.status(), 200);
    const api = (await swagger.json()).paths;
    assert.ok(api['/api/reservations'].post
      && api['/api/paiements/reservation/{reservationId}/pay'].post
      && api['/api/reservations/{id}/cancel'].patch);
    await page.goto(back + '/swagger-ui/index.html');
    await page.locator('#swagger-ui .opblock').filter({ hasText: '/api/reservations/{id}/cancel' }).waitFor();
    assert.deepEqual(faults, []);
    report.reservationId = booking.id;
    report.historiqueRechargementPlacesEtSwagger = true;
  } finally {
    await browser.close();
  }
}

main().then(() => console.log('Parcours G1001, historique, places, Swagger et PostgreSQL validés.'))
  .catch((error) => {
    console.error(error.message.replaceAll(process.env.DEMO_VOYAGEUR_PASSWORD, '[masqué]'));
    process.exitCode = 1;
  })
  .finally(() => fs.writeFileSync(path.join(output, 'rapport.json'), JSON.stringify(report, null, 2)));
