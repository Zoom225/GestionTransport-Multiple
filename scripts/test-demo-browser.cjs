// Parcours navigateur réels, uniquement contre la nouvelle démonstration isolée.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const lieux = require('../src/main/resources/geographie/lieux-rendez-vous.json');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || '../.local-validation/ui/browser/node_modules/playwright');
if (!/^transport_demo_ci_[0-9a-f]{12}$/.test(process.env.VALIDATION_DATABASE || '')) throw Error('Base ivoirienne isolée obligatoire');
const front=process.env.DEMO_VALIDATION_BASE_URL || 'http://localhost:4200';
const output='target/browser-ivoire';
fs.mkdirSync(output,{recursive:true});
(async()=>{
  const browser=await chromium.launch({headless:true, ...(process.env.EDGE_PATH ? {executablePath:process.env.EDGE_PATH}: {})});
  const report={profils:[],pages:[],erreurs:[],timezone:'Europe/Brussels',api:'réelle'};
  try {
    for (const account of ['G1001','S10001','L10001','F10002','admin@transport.com','admin.lyon@transport.com']) {
      const admin=account.includes('@');
      const context=await browser.newContext({timezoneId:'Europe/Brussels',locale:'fr-CI'});
      const page=await context.newPage();
      page.on('pageerror',error=>report.erreurs.push(error.message));
      page.on('console',message=>{if(message.type()==='error')report.erreurs.push(message.text());});
      page.on('response',response=>{if(response.status()>=500)report.erreurs.push(`HTTP ${response.status()}`);});
      await page.goto(front+(admin?'/admin/login':'/voyageur'),{waitUntil:'networkidle'});
      await page.locator(`[formcontrolname=${admin?'email':'matricule'}]`).fill(account);
      await page.locator('[formcontrolname=password]').fill(admin?process.env.DEMO_ADMIN_PASSWORD:process.env.DEMO_VOYAGEUR_PASSWORD);
      await page.locator('button[type=submit]').click();
      await page.waitForURL(admin?'**/admin':'**/voyageur/profile');
      await page.waitForLoadState('networkidle');
      if(account==='F10002') {
        const fin=await page.evaluate(async()=>{
          const session=JSON.parse(localStorage.getItem('gestiontransport_voyageur_session'));
          const response=await fetch('/api/voyageurs/me',{headers:{Authorization:`Bearer ${session.token}`}});
          return (await response.json()).participation.finSuspension;
        });
        const [date,heure]=new Date(fin).toISOString().split('T');
        const [annee,mois,jour]=date.split('-');
        assert.ok((await page.locator('main').innerText()).includes(`${jour}/${mois}/${annee} ${heure.slice(0,8)}`),'Heure ivoirienne de suspension affichée depuis la Belgique');
        report.heureIvoirienneDepuisBelgique=true;
      }
      for (const width of [375,768,1440]) {
        await page.setViewportSize({width,height:900});
        assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'Débordement horizontal');
        const text=await page.locator('main').innerText();
        assert.ok(!/€|\bEUR\b|Bruxelles|Belgique/.test(text),'Ancien contenu actif');
        await page.screenshot({path:path.join(output,`${account.split('@')[0]}-${width}.png`),fullPage:true});
        report.pages.push({account,width});
      }
      if(account==='G1001') {
        await page.goto(front+'/voyageur/trajets/new',{waitUntil:'networkidle'});
        for(const [control,label] of [['villeDepart','Yopougon'],['villeArrivee','Plateau'],['agenceId','Agence Mobilité Abidjan'],['vehiculeId','Citroën C3'],['typeTrajet','PUBLIC']]){
          await page.locator(`mat-select[formcontrolname=${control}]`).click();
          await page.getByRole('option',{name:label,exact:true}).click();
        }
        await page.locator('[formcontrolname=date]').fill(new Date(Date.now()+2*86400000).toISOString().slice(0,10));
        await page.locator('[formcontrolname=heureDebut]').fill('18:00');
        const points = ['osm-w302522522', 'osm-w331571796'].map(id => lieux.find(lieu => lieu.id === id));
        for (const [index, point] of points.entries()) {
          const champ = page.locator('app-location-details').nth(index)
            .getByRole('combobox', { name: /^Rechercher le lieu/ });
          await champ.fill(point.nom);
          await page.getByRole('option', { name: `${point.nom} · ${point.type}`, exact: true }).click();
        }
        const response=page.waitForResponse(r=>r.url().endsWith('/api/trajets')&&r.request().method()==='POST');
        await page.locator('button[type=submit]').click();
        const creation=await response;
        assert.equal(creation.status(),201);
        assert.equal((await creation.json()).prixParPassager,2500);
        report.creationTrajetDepuisInterface=true;
      }
      if(account==='L10001') {
        await page.goto(front+'/voyageur/trajets',{waitUntil:'networkidle'});
        const trip=await page.evaluate(async()=>{
          const response=await fetch('/api/trajets/public?depart=YOPOUGON&arrivee=PLATEAU');
          return (await response.json()).find(t=>t.id===1);
        });
        const [annee,mois,jour]=trip.date.split('-');
        assert.ok((await page.locator('[data-trajet-id="1"]').innerText()).includes(`${jour}/${mois}/${annee}`),'Jour ivoirien du trajet conservé dans un navigateur belge');
        // Deux sessions distinctes sur le trajet public de G1001, sans recharger le chauffeur.
        const driver=await browser.newPage({locale:'fr-CI'});
        await driver.goto(front+'/voyageur');
        await driver.locator('[formcontrolname=matricule]').fill('G1001');
        await driver.locator('[formcontrolname=password]').fill(process.env.DEMO_VOYAGEUR_PASSWORD);
        await driver.locator('button[type=submit]').click();
        await driver.waitForURL('**/voyageur/profile');
        const ready=driver.waitForResponse(r=>r.url().endsWith('/reservations/voyageur/alertes'));
        await driver.goto(front+'/voyageur/reservations');
        assert.equal((await ready).status(),200);
        const response=page.waitForResponse(r=>r.url().endsWith('/api/reservations')&&r.request().method()==='POST');
        await page.locator('[data-trajet-id="1"]').getByRole('button',{name:'Rejoindre le voyage',exact:true}).click();
        const reservationResponse=await response;
        assert.equal(reservationResponse.status(),201);
        const reservation=await reservationResponse.json();
        await driver.locator('[aria-controls="notifications"]').click();
        const alerts=driver.locator('#notifications');
        await alerts.getByText('Nouvelle demande',{exact:false}).waitFor();
        await page.goto(front+'/voyageur/reservations');
        const card=page.locator('mat-card').filter({has:page.locator('mat-card-title').filter({hasText:new RegExp('#'+reservation.id+'\\b')})});
        const pay=page.waitForResponse(r=>r.url().endsWith(`/api/paiements/reservation/${reservation.id}/pay`)&&r.request().method()==='POST');
        await card.getByRole('button',{name:/Payer/}).click();
        const paid=await pay;
        assert.equal(paid.status(),200);
        await alerts.getByText('Réservation confirmée',{exact:false}).waitFor();
        assert.equal((await paid.json()).montant,2500);
        await card.getByText(/Confirmee|Confirmée|Confirmed/,{exact:true}).waitFor();
        await page.screenshot({path:path.join(output,'paiement-confirme.png'),fullPage:true});
        await card.getByRole('button',{name:/Annuler/}).click();
        const cancel=page.waitForResponse(r=>r.url().endsWith(`/api/reservations/${reservation.id}/cancel`)&&r.request().method()==='PATCH');
        await card.getByRole('button',{name:'Confirmer',exact:true}).click();
        assert.ok([200,204].includes((await cancel).status()));
        await card.getByText(/Remboursé|Rembourse|Refunded/,{exact:true}).waitFor();
        await page.screenshot({path:path.join(output,'remboursement.png'),fullPage:true});
        await page.goto(front+'/voyageur/payments',{waitUntil:'networkidle'});
        assert.ok((await page.locator('main').innerText()).includes('FCFA'));
        await alerts.getByText('Réservation annulée',{exact:false}).waitFor();
        await driver.close();
        report.notificationsChauffeurDeuxSessions=true;
        report.reservationPaiementConfirmationRemboursementDepuisInterface=true;
      }
      // Suppression de la session côté client, puis connexion à nouveau par le formulaire.
      await page.evaluate(()=>{localStorage.removeItem('gestiontransport_voyageur_session');localStorage.removeItem('gestiontransport_admin_session');});
      await page.goto(front+(admin?'/admin/login':'/voyageur'),{waitUntil:'networkidle'});
      await page.locator(`[formcontrolname=${admin?'email':'matricule'}]`).fill(account);
      await page.locator('[formcontrolname=password]').fill(admin?process.env.DEMO_ADMIN_PASSWORD:process.env.DEMO_VOYAGEUR_PASSWORD);
      await page.locator('button[type=submit]').click();
      await page.waitForURL(admin?'**/admin':'**/voyageur/profile');
      report.profils.push(account);
      await context.close();
    }
    const page=await browser.newPage({timezoneId:'Europe/Brussels'});
    await page.goto(front,{waitUntil:'networkidle'});
    for(const width of [375,768,1440]){
      await page.setViewportSize({width,height:900});
      assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
      await page.screenshot({path:path.join(output,`accueil-${width}.png`),fullPage:true});
    }
    assert.deepEqual(report.erreurs,[]);
    assert.equal(report.profils.length,6);
  } finally {
    fs.writeFileSync(path.join(output,'rapport.json'),JSON.stringify(report,null,2));
    await browser.close();
  }
  console.log('Six connexions/reconnexions, 18 vues authentifiées et accueil responsive vérifiés sur API réelle.');
})().catch(error=>{
  const secrets=[process.env.DEMO_ADMIN_PASSWORD,process.env.DEMO_VOYAGEUR_PASSWORD].filter(Boolean);
  console.error(secrets.reduce((message,secret)=>message.replaceAll(secret,'[masqué]'),error.message));
  process.exitCode=1;
});
