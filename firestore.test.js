const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_distri_01";
const BOB_UID = "bob_distri_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Eau minérale 1.5L",
      sku: "EAU-15",
      category: "Boissons",
      unit: "Pack",
      purchasePrice: 12.0,
      salePrice: 18.0,
      stockQty: 50,
      minStockAlert: 10,
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );
});

test("Cross-user isolation blocks Bob from accessing Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Huile tournesol 5L",
      sku: "HUI-5L",
      category: "Épicerie",
      unit: "Bidon",
      purchasePrice: 45.0,
      salePrice: 58.0,
      stockQty: 30,
      minStockAlert: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      stockQty: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Product CRUD rejects ghost fields, id field, negative stock, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Reject redundant @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_bad_id").set({
      id: "prod_bad_id",
      userId: ALICE_UID,
      name: "Sucre 1kg",
      sku: "SUC-1",
      category: "Épicerie",
      unit: "Carton",
      purchasePrice: 10,
      salePrice: 14,
      stockQty: 20,
      minStockAlert: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject negative stock
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_neg").set({
      userId: ALICE_UID,
      name: "Sucre 1kg",
      sku: "SUC-1",
      category: "Épicerie",
      unit: "Carton",
      purchasePrice: 10,
      salePrice: 14,
      stockQty: -3,
      minStockAlert: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_fut").set({
      userId: ALICE_UID,
      name: "Sucre 1kg",
      sku: "SUC-1",
      category: "Épicerie",
      unit: "Carton",
      purchasePrice: 10,
      salePrice: 14,
      stockQty: 5,
      minStockAlert: 2,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );

  // Valid create + partial stock update + immutable createdAt guard
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_ok").set({
      userId: ALICE_UID,
      name: "Lait UHT 1L",
      sku: "LAI-1L",
      category: "Produits laitiers",
      unit: "Carton",
      purchasePrice: 80,
      salePrice: 96,
      stockQty: 40,
      minStockAlert: 8,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_ok").update({
      stockQty: 55,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_ok").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Supplier purchase, seller, client credit, and sales mirror Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("users").doc(ALICE_UID);
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    base.collection("suppliers").doc("sup_1").set({
      userId: ALICE_UID,
      name: "Grossiste Atlas",
      phone: "0600000001",
      city: "Casablanca",
      notes: "",
      totalPurchased: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    base.collection("purchases").doc("pur_1").set({
      userId: ALICE_UID,
      reference: "ACH-20261224-01",
      supplierId: "sup_1",
      supplierName: "Grossiste Atlas",
      dateStr: "2026-12-24",
      items: [{ productId: "prod_1", productName: "Lait UHT", qty: 20, unitPrice: 80, lineTotal: 1600 }],
      totalAmount: 1600,
      amountPaid: 1000,
      paymentStatus: "PARTIEL",
      notes: "Livraison matin",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    base.collection("clients").doc("cli_1").set({
      userId: ALICE_UID,
      name: "Épicerie Benali",
      phone: "0612345678",
      zone: "Centre",
      creditLimit: 5000,
      creditBalance: 600,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    base.collection("creditPayments").doc("pay_1").set({
      userId: ALICE_UID,
      clientId: "cli_1",
      clientName: "Épicerie Benali",
      sellerId: "",
      sellerName: "",
      amount: 200,
      type: "REGLEMENT",
      dateStr: "2026-12-24",
      notes: "Versement espèces",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Immutable creditPayments cannot be updated
  await assertFails(
    base.collection("creditPayments").doc("pay_1").update({
      amount: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Sales create
  await assertSucceeds(
    base.collection("sales").doc("sale_1").set({
      userId: ALICE_UID,
      reference: "VTE-20261224-01",
      sellerId: "sel_1",
      sellerName: "Karim",
      clientId: "cli_1",
      clientName: "Épicerie Benali",
      dateStr: "2026-12-24",
      items: [{ productId: "prod_1", productName: "Lait UHT", qty: 5, unitPrice: 96, lineTotal: 480 }],
      totalAmount: 480,
      cashAmount: 280,
      creditAmount: 200,
      paymentType: "MIXTE",
      loadingSlipId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Loading slip transitions EN_COURS -> CLOTURE and locks terminal state", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const slipRef = aliceDb.collection("users").doc(ALICE_UID).collection("loadingSlips").doc("bc_1");
  const ts = new Date(Date.now() - 8000);

  // Cannot create directly as CLOTURE
  await assertFails(
    slipRef.set({
      userId: ALICE_UID,
      reference: "BC-20261224-01",
      dateStr: "2026-12-24",
      sellerId: "sel_1",
      sellerName: "Karim",
      vehicle: "Van 04",
      routeZone: "Secteur Nord",
      status: "CLOTURE",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", unitPrice: 96, loadedQty: 10, returnedQty: 0, damagedQty: 0, soldQty: 10 }],
      totalLoadedValue: 960,
      totalSoldValue: 960,
      cashCollected: 960,
      creditSalesTotal: 0,
      varianceAmount: 0,
      returnNotes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create EN_COURS
  await assertSucceeds(
    slipRef.set({
      userId: ALICE_UID,
      reference: "BC-20261224-01",
      dateStr: "2026-12-24",
      sellerId: "sel_1",
      sellerName: "Karim",
      vehicle: "Van 04",
      routeZone: "Secteur Nord",
      status: "EN_COURS",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", unitPrice: 96, loadedQty: 10, returnedQty: 0, damagedQty: 0, soldQty: 0 }],
      totalLoadedValue: 960,
      totalSoldValue: 0,
      cashCollected: 0,
      creditSalesTotal: 0,
      varianceAmount: 0,
      returnNotes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Close with return after route
  await assertSucceeds(
    slipRef.update({
      status: "CLOTURE",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", unitPrice: 96, loadedQty: 10, returnedQty: 2, damagedQty: 0, soldQty: 8 }],
      totalSoldValue: 768,
      cashCollected: 568,
      creditSalesTotal: 200,
      varianceAmount: 0,
      returnNotes: "2 cartons retournés en bon état",
      closedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: reject modification after CLOTURE
  await assertFails(
    slipRef.update({
      returnNotes: "Tamper attempt",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Stock movements are append-only immutable audit logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const movRef = aliceDb.collection("users").doc(ALICE_UID).collection("stockMovements").doc("mov_1");
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    movRef.set({
      userId: ALICE_UID,
      productId: "p1",
      productName: "Lait UHT",
      type: "CHARGEMENT",
      qtyDelta: -10,
      reference: "BC-20261224-01",
      note: "Départ tournée Karim",
      dateStr: "2026-12-24",
      createdAt: ts,
    })
  );

  await assertFails(movRef.update({ qtyDelta: 10 }));

  // New GMS stock movement types
  const gmsOutRef = aliceDb.collection("users").doc(ALICE_UID).collection("stockMovements").doc("mov_gms_out");
  await assertSucceeds(
    gmsOutRef.set({
      userId: ALICE_UID,
      productId: "p1",
      productName: "Lait UHT",
      type: "LIVRAISON_GMS",
      qtyDelta: -12,
      reference: "GMS-261225-01",
      note: "Livraison Marjane sans valeur",
      dateStr: "2026-12-25",
      createdAt: ts,
    })
  );

  const gmsInRef = aliceDb.collection("users").doc(ALICE_UID).collection("stockMovements").doc("mov_gms_in");
  await assertSucceeds(
    gmsInRef.set({
      userId: ALICE_UID,
      productId: "p1",
      productName: "Lait UHT",
      type: "RECUP_FOURNISSEUR",
      qtyDelta: 12,
      reference: "GMS-261225-01",
      note: "Récupération marchandise équivalente",
      dateStr: "2026-12-25",
      createdAt: ts,
    })
  );
});

test("Supermarket delivery transitions EN_ATTENTE -> PARTIEL -> RECUPERE with terminal lock and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const delRef = aliceDb.collection("users").doc(ALICE_UID).collection("supermarketDeliveries").doc("gms_1");
  const ts = new Date(Date.now() - 8000);

  // Cannot create directly as RECUPERE
  await assertFails(
    delRef.set({
      userId: ALICE_UID,
      reference: "GMS-261225-01",
      dateStr: "2026-12-25",
      storeName: "Marjane",
      supplierId: "sup_1",
      supplierName: "Grossiste Atlas",
      status: "RECUPERE",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", deliveredQty: 10, recoveredQty: 10 }],
      deliveryNotes: "BL 102",
      recoveryNotes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid create EN_ATTENTE
  await assertSucceeds(
    delRef.set({
      userId: ALICE_UID,
      reference: "GMS-261225-01",
      dateStr: "2026-12-25",
      storeName: "Marjane",
      supplierId: "sup_1",
      supplierName: "Grossiste Atlas",
      status: "EN_ATTENTE",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", deliveredQty: 10, recoveredQty: 0 }],
      deliveryNotes: "BL 102 sans valeur",
      recoveryNotes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Isolation checks
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("supermarketDeliveries").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("supermarketDeliveries").doc("gms_1").get());

  // Partial recovery EN_ATTENTE -> PARTIEL
  await assertSucceeds(
    delRef.update({
      status: "PARTIEL",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", deliveredQty: 10, recoveredQty: 4 }],
      recoveryNotes: "1ère tranche récupérée",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Full recovery PARTIEL -> RECUPERE (requires recoveredAt)
  await assertFails(
    delRef.update({
      status: "RECUPERE",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", deliveredQty: 10, recoveredQty: 10 }],
      recoveryNotes: "Tout récupéré",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    delRef.update({
      status: "RECUPERE",
      items: [{ productId: "p1", productName: "Lait", unit: "Carton", deliveredQty: 10, recoveredQty: 10 }],
      recoveryNotes: "Solde récupéré BL-F 88",
      recoveredAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal lock: reject further updates after RECUPERE
  await assertFails(
    delRef.update({
      recoveryNotes: "Modification interdite",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
