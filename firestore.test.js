const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_999";
const ADMIN_EMAIL = "ihwalmaulana09@gmail.com";
const CUSTOMER_UID = "customer_uid_202";
const OTHER_UID = "other_uid_303";
const STORE_ID = "restodeks_main";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function adminContext() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function validUserPayload(uid) {
  const ts = pastDate(8000);
  return {
    userId: uid,
    displayName: "Siti Rahma",
    email: "siti@example.com",
    phone: "08123456789",
    defaultOrderType: "DINE_IN",
    registered: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validStorePayload(ownerId = ADMIN_UID) {
  const ts = pastDate(8000);
  return {
    ownerId,
    name: "RestoDeks Nusantara",
    tagline: "Cita Rasa Autentik & Dapur Real-Time",
    open: true,
    publicListing: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMenuPayload(ownerId = ADMIN_UID) {
  const ts = pastDate(8000);
  return {
    ownerId,
    storeId: STORE_ID,
    name: "Nasi Goreng Kampung Spesial",
    description: "Nasi goreng rempah dengan telur mata sapi dan sate ayam.",
    category: "MAKANAN",
    price: 38000,
    available: true,
    published: true,
    photoPreset: "preset:makanan",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validOrderPayload(customerId = CUSTOMER_UID) {
  const ts = pastDate(8000);
  return {
    orderCode: "RD-1042",
    storeId: STORE_ID,
    storeOwnerId: ADMIN_UID,
    customerId,
    customerName: "Siti Rahma",
    customerPhone: "08123456789",
    orderType: "DINE_IN",
    tableNumber: "Meja 04",
    notes: "Tidak pedas, kuah dipisah",
    paymentMethod: "CASH",
    paymentStatus: "UNPAID",
    status: "PENDING",
    items: [
      {
        menuItemId: "menu_1",
        name: "Nasi Goreng Kampung Spesial",
        price: 38000,
        quantity: 2,
        subtotal: 76000,
        itemNote: "Telur matang",
      },
    ],
    itemCount: 2,
    totalAmount: 76000,
    dateKey: "2026-11-22",
    createdAt: ts,
    updatedAt: ts,
  };
}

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(unauthDb.collection("stores").doc(STORE_ID).get());
  await assertFails(unauthDb.collection("menu_items").where("published", "==", true).get());
  await assertFails(unauthDb.collection("orders").where("customerId", "==", CUSTOMER_UID).get());
  await assertFails(unauthDb.collection("notifications").where("recipientId", "==", CUSTOMER_UID).get());
});

test("Customer registration profile isolates PII and blocks role injection", async () => {
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(
    customerDb.collection("users").doc(CUSTOMER_UID).set(validUserPayload(CUSTOMER_UID))
  );
  await assertSucceeds(customerDb.collection("users").doc(CUSTOMER_UID).get());

  // Cross-user read & role escalation denied
  await assertFails(otherDb.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(
    customerDb.collection("users").doc(CUSTOMER_UID).update({
      role: "admin",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    customerDb.collection("admins").doc(CUSTOMER_UID).set({ grantedAt: pastDate(1000) })
  );
});

test("Strict RBAC: ONLY Admin can manage stores & menu_items; Pembeli can only read published menus", async () => {
  const adminDb = adminContext();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  // Customer CANNOT create store or menu items
  await assertFails(
    customerDb.collection("stores").doc(STORE_ID).set(validStorePayload(CUSTOMER_UID))
  );
  await assertFails(
    customerDb.collection("menu_items").doc("cust_menu").set(validMenuPayload(CUSTOMER_UID))
  );

  // Admin creates store & menu item
  await assertSucceeds(adminDb.collection("stores").doc(STORE_ID).set(validStorePayload()));
  await assertSucceeds(adminDb.collection("menu_items").doc("menu_1").set(validMenuPayload()));

  // Customer reads published menu items (matches Kotlin query)
  await assertSucceeds(
    customerDb
      .collection("menu_items")
      .where("storeId", "==", STORE_ID)
      .where("published", "==", true)
      .get()
  );

  // Unfiltered menu query rejected for customer
  await assertFails(customerDb.collection("menu_items").get());

  // Customer CANNOT update availability or delete menu
  await assertFails(
    customerDb.collection("menu_items").doc("menu_1").update({
      available: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(customerDb.collection("menu_items").doc("menu_1").delete());

  // Admin updates availability & deletes menu
  await assertSucceeds(
    adminDb.collection("menu_items").doc("menu_1").update({
      available: false,
      price: 42000,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    adminDb.collection("menu_items").doc("bad_future").set({
      ...validMenuPayload(),
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );
  await assertSucceeds(adminDb.collection("menu_items").doc("menu_1").delete());
});

test("Strict RBAC: Pembeli places/cancels own PENDING orders; ONLY Admin progresses kitchen status", async () => {
  const adminDb = adminContext();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Customer places PENDING CASH order
  await assertSucceeds(customerDb.collection("orders").doc("order_1").set(validOrderPayload()));

  // Customer cannot skip PENDING or mark PAID on create
  await assertFails(
    customerDb.collection("orders").doc("order_skip").set({
      ...validOrderPayload(),
      status: "COMPLETED",
    })
  );

  // Customer reads own orders; Admin reads all store orders; Other user denied
  await assertSucceeds(
    customerDb.collection("orders").where("customerId", "==", CUSTOMER_UID).get()
  );
  await assertSucceeds(adminDb.collection("orders").where("storeId", "==", STORE_ID).get());
  await assertFails(otherDb.collection("orders").doc("order_1").get());
  await assertFails(customerDb.collection("orders").get());

  // Customer CANNOT advance own order to PROCESSING or COMPLETED
  await assertFails(
    customerDb.collection("orders").doc("order_1").update({
      status: "PROCESSING",
      updatedAt: pastDate(2000),
    })
  );

  // Admin cannot shortcut PENDING -> COMPLETED
  await assertFails(
    adminDb.collection("orders").doc("order_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(2000),
    })
  );

  // Admin advances PENDING -> PROCESSING -> COMPLETED + PAID
  await assertSucceeds(
    adminDb.collection("orders").doc("order_1").update({
      status: "PROCESSING",
      updatedAt: pastDate(2000),
    })
  );
  // Customer cannot cancel once PROCESSING
  await assertFails(
    customerDb.collection("orders").doc("order_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc("order_1").update({
      status: "COMPLETED",
      paymentStatus: "PAID",
      updatedAt: pastDate(1000),
    })
  );

  // Customer can cancel a separate PENDING order
  await assertSucceeds(customerDb.collection("orders").doc("order_2").set(validOrderPayload()));
  await assertSucceeds(
    customerDb.collection("orders").doc("order_2").update({
      status: "CANCELLED",
      updatedAt: pastDate(1000),
    })
  );
});

test("Real-time notifications route strictly between ADMIN_INBOX and customer UID", async () => {
  const adminDb = adminContext();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(customerDb.collection("orders").doc("order_1").set(validOrderPayload()));

  const kitchenNotif = {
    recipientId: "ADMIN_INBOX",
    senderId: CUSTOMER_UID,
    storeId: STORE_ID,
    orderId: "order_1",
    orderCode: "RD-1042",
    title: "Pesanan Baru #RD-1042",
    message: "Siti Rahma memesan 2 item (Dine-in Meja 04)",
    eventType: "NEW_ORDER",
    read: false,
    createdAt: pastDate(3000),
    updatedAt: pastDate(3000),
  };

  // Customer sends NEW_ORDER to ADMIN_INBOX -> allowed
  await assertSucceeds(customerDb.collection("notifications").doc("n1").set(kitchenNotif));

  // Customer CANNOT read ADMIN_INBOX notifications or spoof STATUS_COMPLETED to another user
  await assertFails(
    customerDb.collection("notifications").where("recipientId", "==", "ADMIN_INBOX").get()
  );
  await assertFails(
    customerDb.collection("notifications").doc("n_spoof").set({
      ...kitchenNotif,
      recipientId: OTHER_UID,
      eventType: "STATUS_COMPLETED",
    })
  );

  // Admin reads ADMIN_INBOX and notifies customer of STATUS_PROCESSING
  await assertSucceeds(
    adminDb.collection("notifications").where("recipientId", "==", "ADMIN_INBOX").get()
  );
  await assertSucceeds(
    adminDb.collection("notifications").doc("n2").set({
      ...kitchenNotif,
      recipientId: CUSTOMER_UID,
      senderId: ADMIN_UID,
      eventType: "STATUS_PROCESSING",
      title: "Pesanan Diproses",
      message: "Dapur mulai memasak pesanan Anda",
    })
  );
  await assertSucceeds(
    customerDb.collection("notifications").where("recipientId", "==", CUSTOMER_UID).get()
  );
});

test("Spoofed unverified admin email is rejected", async () => {
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  await assertSucceeds(customerDb.collection("orders").doc("order_1").set(validOrderPayload()));

  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedDb.collection("orders").doc("order_1").get());
  await assertFails(
    spoofedDb.collection("menu_items").doc("m_spoof").set(validMenuPayload("spoof_uid"))
  );
});
