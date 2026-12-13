// Exécution uniquement sur la démonstration ivoirienne isolée, avec ses identifiants locaux.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { chromium } = require(
  process.env.PLAYWRIGHT_MODULE ||
    "../.local-validation/ui/browser/node_modules/playwright",
);
if (
  !/^transport_demo_ci_[0-9a-f]{12}$/.test(
    process.env.VALIDATION_DATABASE || "",
  )
)
  throw Error("Base isolée obligatoire");
const front = "http://localhost:4200";
const output = process.env.GEOGRAPHIE_OUTPUT || "target/browser-geographie";
fs.mkdirSync(output, { recursive: true });

async function login(browser, account, admin = false) {
  const context = await browser.newContext({
    locale: "fr-CI",
    timezoneId: "Europe/Brussels",
    reducedMotion: "reduce",
  });
  const page = await context.newPage();
  await page.addInitScript(() =>
    localStorage.setItem("gestiontransport_language", "fr"),
  );
  await page.goto(front + (admin ? "/admin/login" : "/voyageur"), {
    waitUntil: "networkidle",
  });
  await page
    .locator(`[formcontrolname=${admin ? "email" : "matricule"}]`)
    .fill(account);
  await page
    .locator("[formcontrolname=password]")
    .fill(
      admin
        ? process.env.DEMO_ADMIN_PASSWORD
        : process.env.DEMO_VOYAGEUR_PASSWORD,
    );
  await page.locator("button[type=submit]").click();
  await page.waitForURL(admin ? "**/admin" : "**/voyageur/profile");
  return { context, page };
}

async function api(page, route, method = "GET", body, statuses = [200]) {
  const result = await page.evaluate(
    async ({ route, method, body }) => {
      const stored =
        localStorage.getItem("gestiontransport_voyageur_session") ||
        localStorage.getItem("gestiontransport_admin_session");
      const token = stored ? JSON.parse(stored).token : null;
      const headers = { "Content-Type": "application/json" };
      if (token) headers.Authorization = `Bearer ${token}`;
      const response = await fetch("/api" + route, {
        method,
        headers,
        ...(body ? { body: JSON.stringify(body) } : {}),
      });
      const text = await response.text();
      return { status: response.status, text };
    },
    { route, method, body },
  );
  assert.ok(
    statuses.includes(result.status),
    `${method} ${route} HTTP ${result.status}`,
  );
  return result.text ? JSON.parse(result.text) : null;
}

async function select(page, control, label, scope = page) {
  await scope.locator(`mat-select[formcontrolname=${control}]`).click();
  await page.getByRole("option", { name: label, exact: true }).click();
}

async function capture(page, name) {
  await page.evaluate(() => {
    document.activeElement?.blur();
    window.scrollTo({ top: 0, behavior: "instant" });
  });
  await page.waitForTimeout(150);
  await page.screenshot({ path: path.join(output, name), fullPage: true });
}

async function verifierModificationPrivee(owner, report) {
  const date = new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10);
  const point = { zone: "Zone fictive", lieu: "Lieu privé fictif du test" };
  const trip = await api(
    owner.page,
    "/trajets",
    "POST",
    {
      vehiculeId: 4,
      trajetDate: date + "T16:00:00",
      trajetType: "PRIVE",
      villeDepart: "ABIDJAN",
      villeArrivee: "BOUAKE",
      geographie: {
        typeDeplacement: "INTERURBAIN",
        depart: { ...point, communePrecision: "ADJAME" },
        arrivee: point,
      },
    },
    [201],
  );
  await owner.page.goto(front + "/voyageur/reservations", {
    waitUntil: "networkidle",
  });
  await owner.page.locator("mat-select").first().click();
  await owner.page
    .getByRole("option", { name: new RegExp("#" + trip.id + "\\b") })
    .click();
  const editor = owner.page.locator("app-trajet-localisation-editor");
  await editor.getByRole("checkbox").check();
  const lieu = editor.locator("[formcontrolname=lieu]").first();
  assert.equal(await lieu.inputValue(), point.lieu);
  await lieu.fill("Lieu privé modifié du test");
  const updated = owner.page.waitForResponse(
    (r) =>
      r.url().endsWith(`/api/trajets/${trip.id}`) &&
      r.request().method() === "PUT",
  );
  await owner.page.locator("form button[type=submit]").click();
  assert.equal((await updated).status(), 200);
  const saved = await api(owner.page, `/trajets/${trip.id}/rendez-vous`);
  assert.equal(saved.depart.lieu, "Lieu privé modifié du test");
  assert.equal(saved.depart.communePrecision, "ADJAME");
  await capture(owner.page, "modification-privee.png");
  report.modificationPrivee = true;
}

async function verifierConservation(owner, passenger, tripId, reservation) {
  const trip = await api(owner.page, `/trajets/${tripId}`);
  const points = await api(owner.page, `/trajets/${tripId}/rendez-vous`);
  await api(owner.page, `/trajets/${tripId}`, "PUT", {
    vehiculeId: trip.vehiculeId,
    organisateurId: trip.organisateurId,
    date: trip.date,
    heureDebut: trip.heureDebut,
    typeTrajet: trip.typeTrajet,
    villeDepart: trip.villeDepart,
    villeArrivee: trip.villeArrivee,
    geographie: {
      ...points,
      depart: {
        ...points.depart,
        instructions: "Instruction de démonstration modifiée",
      },
    },
  });
  const reservations = await api(
    passenger.page,
    `/reservations/voyageur/${reservation.voyageurId}`,
  );
  const saved = reservations.find((r) => r.id === reservation.id);
  assert.equal(saved.statut, "CONFIRMEE");
  assert.equal(saved.paiement.statut, "PAYE");
  assert.equal(saved.paiement.montant, 2500);
  const detail = await api(passenger.page, `/trajets/${tripId}/rendez-vous`);
  assert.equal(
    detail.depart.instructions,
    "Instruction de démonstration modifiée",
  );
}

async function verifierAdministration(browser, trajetId, report) {
  for (const account of ["admin@transport.com", "admin.lyon@transport.com"]) {
    const admin = await login(browser, account, true);
    const rendezVous = await api(
      admin.page,
      `/trajets/${trajetId}/rendez-vous`,
    );
    if (account === "admin.lyon@transport.com") {
      await api(admin.page, "/trajets/3/rendez-vous", "GET", null, [403]);
    } else {
      await api(admin.page, "/trajets/3/rendez-vous");
    }
    await admin.page.goto(front + "/admin/trajets", {
      waitUntil: "networkidle",
    });
    await admin.page.getByLabel("Type de déplacement", { exact: true }).click();
    await admin.page
      .getByRole("option", { name: "District autonome d’Abidjan", exact: true })
      .click();
    const card = admin.page
      .locator(".adm-trajet-card")
      .filter({ hasText: "Yopougon → Cocody" })
      .first();
    await card
      .getByRole("button", { name: "Afficher les lieux exacts", exact: true })
      .click();
    await card.getByText(rendezVous.depart.lieu, { exact: true }).waitFor();
    await capture(
      admin.page,
      account.startsWith("admin@") ? "admin-global.png" : "admin-agence.png",
    );
    await admin.context.close();
  }
  report.perimetresAdministratifs = true;
}

async function verifierRecherche(browser, report) {
  const context = await browser.newContext({
    locale: "fr-CI",
    reducedMotion: "reduce",
  });
  const page = await context.newPage();
  await page.addInitScript(() =>
    localStorage.setItem("gestiontransport_language", "fr"),
  );
  await page.goto(front, { waitUntil: "networkidle" });
  const response = page.waitForResponse(
    (r) =>
      r.url().includes("/api/trajets/public") &&
      r.url().includes("typeDeplacement=INTERURBAIN") &&
      r.url().includes("arrivee=ABIDJAN"),
  );
  await page.locator(".destination-card").first().click();
  assert.equal((await response).status(), 200);
  assert.ok(
    (
      await page
        .locator("mat-select[formcontrolname=typeDeplacement]")
        .innerText()
    ).includes("Interurbain"),
  );
  assert.equal(
    (
      await page.locator("mat-select[formcontrolname=arrivee]").innerText()
    ).trim(),
    "Abidjan",
  );
  await page.locator("mat-select[formcontrolname=typeDeplacement]").click();
  await page
    .getByRole("option", { name: "District autonome d’Abidjan", exact: true })
    .click();
  assert.ok(
    !(
      await page.locator("mat-select[formcontrolname=arrivee]").innerText()
    ).includes("Abidjan"),
  );
  await capture(page, "recherche.png");
  report.rechercheModes = true;
  await context.close();
}

(async () => {
  const browser = await chromium.launch({
    headless: true,
    ...(process.env.EDGE_PATH ? { executablePath: process.env.EDGE_PATH } : {}),
  });
  const report = {
    creations: [],
    largeurs: [],
    erreurs: [],
    confidentialite: false,
    paiementRemboursement: false,
  };
  try {
    const owner = await login(browser, "G1001");
    owner.page.on("pageerror", (error) => report.erreurs.push(error.message));
    const catalogue = await api(owner.page, "/trajets/villes");
    assert.equal(catalogue.length, 40);
    assert.equal(
      catalogue.filter((v) => v.typeDeplacement === "DISTRICT_ABIDJAN").length,
      13,
    );
    const cases = [
      {
        mode: "DISTRICT_ABIDJAN",
        depart: "Yopougon",
        arrivee: "Cocody",
        zoneDepart: "Niangon",
        zoneArrivee: "Angré",
        days: 1,
        hour: "08:00",
      },
      {
        mode: "INTERURBAIN",
        depart: "Abidjan",
        arrivee: "Bouaké",
        communeDepart: "Adjamé",
        zoneDepart: "Secteur gare",
        zoneArrivee: "Commerce",
        days: 5,
        hour: "08:00",
      },
      {
        mode: "INTERURBAIN",
        depart: "Yamoussoukro",
        arrivee: "Abidjan",
        communeArrivee: "Marcory",
        zoneDepart: "Centre-ville",
        zoneArrivee: "Zone 4",
        days: 5,
        hour: "10:00",
      },
      {
        mode: "INTERURBAIN",
        depart: "Korhogo",
        arrivee: "San-Pédro",
        zoneDepart: "Centre-ville",
        zoneArrivee: "Zone portuaire",
        days: 5,
        hour: "12:00",
      },
    ];
    for (const [index, scenario] of cases.entries()) {
      const page = owner.page;
      await page.goto(front + "/voyageur/trajets/new", {
        waitUntil: "networkidle",
      });
      await page.getByLabel("Type de déplacement", { exact: true }).click();
      await page
        .getByRole("option", {
          name:
            scenario.mode === "INTERURBAIN"
              ? "Autres destinations ivoiriennes — Interurbain"
              : "District autonome d’Abidjan",
          exact: true,
        })
        .click();
      await page.locator("mat-select[formcontrolname=villeDepart]").click();
      assert.equal(
        await page
          .getByRole("option", {
            name: scenario.mode === "INTERURBAIN" ? "Yopougon" : "Bouaké",
            exact: true,
          })
          .count(),
        0,
      );
      if (scenario.mode === "DISTRICT_ABIDJAN")
        assert.equal(
          await page
            .getByRole("option", { name: "Abidjan", exact: true })
            .count(),
          0,
        );
      await page.keyboard.press("Escape");
      await select(page, "villeDepart", scenario.depart);
      await select(page, "villeArrivee", scenario.arrivee);
      await select(page, "agenceId", "Agence Mobilité Abidjan");
      await select(page, "vehiculeId", "Citroën C3");
      const date = new Date(Date.now() + scenario.days * 86400000)
        .toISOString()
        .slice(0, 10);
      await page.locator("[formcontrolname=date]").fill(date);
      await page.locator("[formcontrolname=heureDebut]").fill(scenario.hour);
      const depart = page.locator("app-location-details").nth(0);
      const arrivee = page.locator("app-location-details").nth(1);
      if (scenario.communeDepart)
        await select(page, "communePrecision", scenario.communeDepart, depart);
      if (scenario.communeArrivee)
        await select(
          page,
          "communePrecision",
          scenario.communeArrivee,
          arrivee,
        );
      await depart.locator("[formcontrolname=zone]").fill(scenario.zoneDepart);
      await arrivee
        .locator("[formcontrolname=zone]")
        .fill(scenario.zoneArrivee);
      const erreurLieu = (point) =>
        point.locator("mat-error").filter({ hasText: "Indiquez un lieu identifiable" });
      if (index === 0) {
        await page.locator("button[type=submit]").click();
        await erreurLieu(depart).waitFor({ state: "visible" });
        await erreurLieu(arrivee).waitFor({ state: "visible" });
      }
      await depart
        .locator("[formcontrolname=lieu]")
        .fill(`Départ confidentiel du scénario ${index}`);
      if (index === 0) {
        await page.locator("button[type=submit]").click();
        await erreurLieu(depart).waitFor({ state: "hidden" });
        await erreurLieu(arrivee).waitFor({ state: "visible" });
      }
      await arrivee
        .locator("[formcontrolname=lieu]")
        .fill(`Dépose confidentielle du scénario ${index}`);
      for (const width of [
        320, 360, 375, 390, 430, 768, 1024, 1280, 1440, 1920, 2560,
      ]) {
        await page.setViewportSize({ width, height: 1000 });
        assert.ok(
          await page.evaluate(
            () => document.documentElement.scrollWidth <= innerWidth,
          ),
        );
        report.largeurs.push({ index, width });
      }
      await page.setViewportSize({ width: 1440, height: 1000 });
      await capture(page, `creation-${index}.png`);
      const response = page.waitForResponse(
        (r) =>
          r.url().endsWith("/api/trajets") && r.request().method() === "POST",
      );
      await page.locator("button[type=submit]").click();
      const created = await response;
      assert.equal(created.status(), 201);
      const trip = await created.json();
      assert.equal(trip.geographie.typeDeplacement, scenario.mode);
      assert.ok(!JSON.stringify(trip).includes("confidentiel"));
      const detail = await api(page, `/trajets/${trip.id}/rendez-vous`);
      assert.equal(
        detail.depart.lieu,
        `Départ confidentiel du scénario ${index}`,
      );
      report.creations.push(trip.id);
    }
    const first = report.creations[0];
    await verifierModificationPrivee(owner, report);
    const point = { zone: "Zone du test", lieu: "Lieu du test" };
    const invalid = {
      vehiculeId: 4,
      trajetDate:
        new Date(Date.now() + 86400000).toISOString().slice(0, 10) +
        "T08:00:00",
      trajetType: "PUBLIC",
      villeDepart: "YOPOUGON",
      villeArrivee: "BOUAKE",
      geographie: {
        typeDeplacement: "DISTRICT_ABIDJAN",
        depart: point,
        arrivee: point,
      },
    };
    await api(owner.page, "/trajets", "POST", invalid, [400]);
    await api(
      owner.page,
      "/trajets",
      "POST",
      {
        ...invalid,
        geographie: { ...invalid.geographie, typeDeplacement: "INTERURBAIN" },
      },
      [400],
    );
    const legacy = await api(owner.page, "/trajets/8/rendez-vous");
    assert.equal(legacy.depart, null);
    assert.equal(legacy.arrivee, null);
    const passenger = await login(browser, "L10001");
    await api(
      passenger.page,
      `/trajets/${first}/rendez-vous`,
      "GET",
      null,
      [403],
    );
    const publicResults = await api(
      passenger.page,
      "/trajets/public?typeDeplacement=DISTRICT_ABIDJAN",
    );
    assert.ok(!JSON.stringify(publicResults).includes("confidentiel"));
    await passenger.page.goto(front + "/voyageur/trajets", {
      waitUntil: "networkidle",
    });
    const reservationResponse = passenger.page.waitForResponse(
      (r) =>
        r.url().endsWith("/api/reservations") &&
        r.request().method() === "POST",
    );
    await passenger.page
      .locator(`[data-trajet-id="${first}"]`)
      .getByRole("button", { name: "Réserver", exact: true })
      .click();
    const reservationHttp = await reservationResponse;
    assert.equal(reservationHttp.status(), 201);
    const reservation = await reservationHttp.json();
    await passenger.page.goto(front + "/voyageur/reservations", {
      waitUntil: "networkidle",
    });
    const card = passenger.page.locator("mat-card").filter({
      has: passenger.page
        .locator("mat-card-title")
        .filter({ hasText: new RegExp("#" + reservation.id + "\\b") }),
    });
    const paymentResponse = passenger.page.waitForResponse(
      (r) =>
        r.url().endsWith(`/api/paiements/reservation/${reservation.id}/pay`) &&
        r.request().method() === "POST",
    );
    await card.getByRole("button", { name: /Payer/ }).click();
    const payment = await paymentResponse;
    assert.equal(payment.status(), 200);
    assert.equal((await payment.json()).montant, 2500);
    await verifierConservation(owner, passenger, first, reservation);
    report.reservationPaiementPreserves = true;
    await card
      .getByRole("button", { name: "Afficher les lieux exacts", exact: true })
      .click();
    await card
      .getByText("Départ confidentiel du scénario 0", { exact: true })
      .waitFor();
    await capture(passenger.page, "rendez-vous-confirme.png");
    await api(
      passenger.page,
      "/reservations",
      "POST",
      { trajetId: first, voyageurId: reservation.voyageurId },
      [400],
    );
    const cancelResponse = passenger.page.waitForResponse(
      (r) =>
        r.url().endsWith(`/api/reservations/${reservation.id}/cancel`) &&
        r.request().method() === "PATCH",
    );
    await card.getByRole("button", { name: /Annuler/ }).click();
    assert.ok([200, 204].includes((await cancelResponse).status()));
    await card.getByText(/Remboursé|Rembourse/, { exact: true }).waitFor();
    await api(
      passenger.page,
      `/trajets/${first}/rendez-vous`,
      "GET",
      null,
      [403],
    );
    await capture(passenger.page, "remboursement.png");
    report.confidentialite = true;
    report.paiementRemboursement = true;
    await verifierAdministration(browser, first, report);
    await verifierRecherche(browser, report);
    assert.deepEqual(report.erreurs, []);
    console.log(
      "Quatre trajets persistés, confidentialité, 44 vues et paiement/remboursement vérifiés.",
    );
  } finally {
    fs.writeFileSync(
      path.join(output, "rapport.json"),
      JSON.stringify(report, null, 2),
    );
    await browser.close();
  }
})().catch((error) => {
  console.error(error.message);
  process.exitCode = 1;
});
