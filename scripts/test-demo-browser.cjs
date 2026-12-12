// Parcours navigateur réels, uniquement contre la nouvelle démonstration isolée.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || '../.local-validation/ui/browser/node_modules/playwright');
if (!/^transport_demo_ci_[0-9a-f]{12}$/.test(process.env.VALIDATION_DATABASE || '')) throw Error('Base ivoirienne isolée obligatoire');
const front='http://localhost:4200';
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
})().catch(error=>{console.error(error.message);process.exitCode=1;});
