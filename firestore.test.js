const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SELLER_UID = "seller_abc123";
const OTHER_UID = "other_xyz789";
const BUYER_UID = "buyer_qwe456";
const ADMIN_UID = "admin_owner01";
const ADMIN_EMAIL = "usencan23@gmail.com";
const DEV_UID = "dev_owner01";
const DEV_EMAIL = "hppapaksamsung@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function verifiedDb(uid, email = "user@example.com") {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: true })
    .firestore();
}

function unverifiedDb(uid, email = "user@example.com") {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: false })
    .firestore();
}

function validStorePayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    ownerId,
    storeName: "Warung Etam Berkah",
    slug: "warung-etam-berkah",
    tagline: "Kebutuhan harian warga Muara Bengkal",
    location: "Muara Bengkal",
    whatsappNumber: "081234567890",
    bankAccountInfo: "BRI 1234-5678-9012",
    freeShippingThreshold: 150000,
    defaultShippingFee: 15000,
    active: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated user can list active stores but cannot create or modify stores", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("stores").where("active", "==", true).get());
  await assertSucceeds(unauthDb.collection("stores").doc(SELLER_UID).get());
  await assertFails(unauthDb.collection("stores").get());
  await assertFails(unauthDb.collection("stores").doc(OTHER_UID).set(validStorePayload(OTHER_UID)));
});

test("Verified user can create own store account matching JoembeRepository.saveStoreProfile", async () => {
  const sellerDb = verifiedDb(SELLER_UID, "seller@gmail.com");
  await assertSucceeds(
    sellerDb.collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID))
  );

  // Partial update matching JoembeRepository.saveStoreProfile(isNew = false)
  await assertSucceeds(
    sellerDb.collection("stores").doc(SELLER_UID).update({
      storeName: "Warung Etam Maju",
      slug: "warung-etam-maju",
      tagline: "Sembako lengkap Muara Bengkal",
      location: "Muara Bengkal Ulu",
      whatsappNumber: "081299998888",
      bankAccountInfo: "",
      freeShippingThreshold: 100000,
      defaultShippingFee: 10000,
      active: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Unverified user, mismatched storeId, and tampered future timestamps are denied on store create", async () => {
  const unvDb = unverifiedDb(SELLER_UID, "seller@gmail.com");
  await assertFails(unvDb.collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID)));

  const sellerDb = verifiedDb(SELLER_UID, "seller@gmail.com");
  // Cannot create store under another user's ID
  await assertFails(sellerDb.collection("stores").doc(OTHER_UID).set(validStorePayload(OTHER_UID)));
  // Cannot create with future timestamp
  await assertFails(
    sellerDb.collection("stores").doc(SELLER_UID).set(
      validStorePayload(SELLER_UID, { createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );
  // Cannot create with extra unexpected key (@DocumentId `id`)
  await assertFails(
    sellerDb.collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID, { id: SELLER_UID }))
  );
  // Cannot create with active = false
  await assertFails(
    sellerDb.collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID, { active: false }))
  );
});

test("Other user cannot modify seller store; admin can toggle store active", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID));
  });

  const otherDb = verifiedDb(OTHER_UID, "other@gmail.com");
  await assertFails(
    otherDb.collection("stores").doc(SELLER_UID).update({
      storeName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const adminDb = verifiedDb(ADMIN_UID, ADMIN_EMAIL);
  await assertSucceeds(
    adminDb.collection("stores").doc(SELLER_UID).update({
      active: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("stores").get());
});

test("Seller with store can create/update/list own products; seller without store cannot", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID));
  });

  const now = new Date(Date.now() - 1000);
  const productPayload = (ownerId) => ({
    name: "Kopi Bubuk Etam",
    category: "Kopi & Teh",
    description: "Kopi robusta sangrai lokal khas Muara Bengkal.",
    material: "Biji Kopi 250g",
    price: 45000,
    stock: 20,
    imageUrl: "",
    variants: ["Halus", "Kasar"],
    featured: false,
    active: true,
    storeId: ownerId,
    storeName: "Warung Etam Berkah",
    ownerId,
    createdAt: now,
    updatedAt: now,
  });

  const sellerDb = verifiedDb(SELLER_UID, "seller@gmail.com");
  await assertSucceeds(sellerDb.collection("products").doc("kopi-etam-1").set(productPayload(SELLER_UID)));
  await assertSucceeds(sellerDb.collection("products").where("ownerId", "==", SELLER_UID).get());

  // User without store cannot create products
  const otherDb = verifiedDb(OTHER_UID, "other@gmail.com");
  await assertFails(otherDb.collection("products").doc("kopi-other-1").set(productPayload(OTHER_UID)));
});

test("Buyer can create order + items + private profile atomically and cancel while pending", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID));
  });

  const buyerDb = verifiedDb(BUYER_UID, "buyer@gmail.com");
  const now = new Date(Date.now() - 1000);
  const orderRef = buyerDb.collection("orders").doc("ord-123456");
  const itemRef = orderRef.collection("items").doc("item-1");
  const profileRef = buyerDb.collection("users").doc(BUYER_UID).collection("private").doc("profile");

  const batch = buyerDb.batch();
  batch.set(orderRef, {
    orderNumber: "KRS-ABC123",
    buyerId: BUYER_UID,
    buyerEmail: "buyer@gmail.com",
    storeId: SELLER_UID,
    storeName: "Warung Etam Berkah",
    sellerId: SELLER_UID,
    customerName: "Budi Santoso",
    phone: "081234567890",
    address: "Jl. Poros Muara Bengkal No. 12 RT 03",
    city: "Kutai Timur",
    postalCode: "75656",
    paymentMethod: "COD",
    notes: "",
    subtotal: 45000,
    shippingFee: 15000,
    total: 60000,
    itemCount: 1,
    status: "Menunggu Konfirmasi",
    trackingNumber: "",
    createdAt: now,
    updatedAt: now,
  });
  batch.set(itemRef, {
    orderId: "ord-123456",
    productId: "kopi-etam-1",
    productName: "Kopi Bubuk Etam",
    variant: "Halus",
    unitPrice: 45000,
    quantity: 1,
    lineTotal: 45000,
    createdAt: now,
  });
  batch.set(profileRef, {
    fullName: "Budi Santoso",
    phone: "081234567890",
    address: "Jl. Poros Muara Bengkal No. 12 RT 03",
    city: "Kutai Timur",
    postalCode: "75656",
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(buyerDb.collection("orders").where("buyerId", "==", BUYER_UID).get());
  await assertSucceeds(
    orderRef.update({ status: "Dibatalkan", updatedAt: new Date(Date.now() - 500) })
  );

  // Other user cannot read buyer's order or profile
  const otherDb = verifiedDb(OTHER_UID, "other@gmail.com");
  await assertFails(otherDb.collection("orders").doc("ord-123456").get());
  await assertFails(otherDb.collection("users").doc(BUYER_UID).collection("private").doc("profile").get());
});

test("Dev account (hppapaksamsung@gmail.com) can manage display settings and delete other stores and products", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID));
    const now = new Date(Date.now() - 1000);
    await db.collection("products").doc("prod-other-1").set({
      name: "Barang Toko Lain",
      category: "Kopi & Teh",
      description: "Produk milik toko lain.",
      material: "Kemasan 200g",
      price: 25000,
      stock: 5,
      imageUrl: "",
      variants: ["Standar"],
      featured: false,
      active: true,
      storeId: SELLER_UID,
      storeName: "Warung Etam Berkah",
      ownerId: SELLER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("productImages").doc("prod-other-1").set({
      productId: "prod-other-1",
      storeId: SELLER_UID,
      ownerId: SELLER_UID,
      dataUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAg=",
      mimeType: "image/jpeg",
      width: 100,
      height: 100,
      active: true,
      updatedAt: now,
    });
  });

  const displayPayload = {
    headlineText: "JOEMBE Muara Bengkal",
    subheadlineText: "Belanja hemat setiap hari",
    announcementText: "Promo ongkir khusus akhir pekan!",
    themePreset: "samudra",
    headlineRgbAnimation: true,
    showStoreChips: true,
    showStoryBanner: true,
    storyTitle: "Belanja lokal lebih dekat.",
    showFooter: true,
    gridColumnsPhone: 2,
    updatedAt: new Date(Date.now() - 500),
  };

  // Non-dev admin & regular user cannot write /appSettings/display
  const adminDb = verifiedDb(ADMIN_UID, ADMIN_EMAIL);
  const sellerDb = verifiedDb(SELLER_UID, "seller@gmail.com");
  await assertFails(adminDb.collection("appSettings").doc("display").set(displayPayload));
  await assertFails(sellerDb.collection("appSettings").doc("display").set(displayPayload));

  // Unverified dev email is denied
  const unvDevDb = unverifiedDb(DEV_UID, DEV_EMAIL);
  await assertFails(unvDevDb.collection("appSettings").doc("display").set(displayPayload));

  // Verified dev account can write /appSettings/display and public can read it
  const devDb = verifiedDb(DEV_UID, DEV_EMAIL);
  await assertSucceeds(devDb.collection("appSettings").doc("display").set(displayPayload));
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("appSettings").doc("display").get());
  await assertFails(unauthDb.collection("appSettings").get());

  // Invalid themePreset is denied
  await assertFails(
    devDb.collection("appSettings").doc("display").update({
      themePreset: "invalid_color",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Dev account can delete another store's product, image, and store account
  await assertSucceeds(devDb.collection("products").doc("prod-other-1").delete());
  await assertSucceeds(devDb.collection("productImages").doc("prod-other-1").delete());
  await assertSucceeds(devDb.collection("stores").doc(SELLER_UID).delete());

  // Seller cannot delete own store account
  await assertFails(sellerDb.collection("stores").doc(SELLER_UID).delete());
});

test("Public catalog supports paginated createdAt desc query and productImages allows up to 280,000 chars (<200KB JPEG)", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID));
    const now = Date.now() - 10_000;
    await db.collection("products").doc("prod-page-1").set({
      name: "Kopi Paginasi 1",
      category: "Kopi & Teh",
      description: "Produk uji pagination halaman pertama.",
      material: "Kemasan 250g",
      price: 30000,
      stock: 10,
      imageUrl: "",
      variants: ["Standar"],
      featured: false,
      active: true,
      storeId: SELLER_UID,
      storeName: "Warung Etam Berkah",
      ownerId: SELLER_UID,
      createdAt: new Date(now),
      updatedAt: new Date(now),
    });
    await db.collection("products").doc("prod-page-2").set({
      name: "Kopi Paginasi 2",
      category: "Kopi & Teh",
      description: "Produk uji pagination halaman kedua.",
      material: "Kemasan 250g",
      price: 35000,
      stock: 8,
      imageUrl: "",
      variants: ["Standar"],
      featured: false,
      active: true,
      storeId: SELLER_UID,
      storeName: "Warung Etam Berkah",
      ownerId: SELLER_UID,
      createdAt: new Date(now + 1000),
      updatedAt: new Date(now + 1000),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const page1 = await assertSucceeds(
    unauthDb.collection("products")
      .where("active", "==", true)
      .orderBy("createdAt", "desc")
      .limit(1)
      .get()
  );
  if (page1.empty) throw new Error("Expected page1 document");
  const lastDoc = page1.docs[page1.docs.length - 1];
  await assertSucceeds(
    unauthDb.collection("products")
      .where("active", "==", true)
      .orderBy("createdAt", "desc")
      .startAfter(lastDoc)
      .limit(1)
      .get()
  );

  // Store-scoped paginated query & slug lookup (used by web /toko/[slug])
  await assertSucceeds(
    unauthDb.collection("stores").where("slug", "==", "warung-etam-berkah").where("active", "==", true).limit(1).get()
  );
  await assertSucceeds(
    unauthDb.collection("products")
      .where("active", "==", true)
      .where("storeId", "==", SELLER_UID)
      .orderBy("createdAt", "desc")
      .limit(20)
      .get()
  );

  // 800px <200KB JPEG (~260,000 base64 chars) is allowed; >280,000 chars is denied
  const sellerDb = verifiedDb(SELLER_UID, "seller@gmail.com");
  const nowDate = new Date(Date.now() - 500);
  const validLargeDataUrl = "data:image/jpeg;base64," + "A".repeat(250_000);
  const tooLargeDataUrl = "data:image/jpeg;base64," + "A".repeat(285_000);
  await assertSucceeds(
    sellerDb.collection("productImages").doc("prod-page-1").set({
      productId: "prod-page-1",
      storeId: SELLER_UID,
      ownerId: SELLER_UID,
      dataUrl: validLargeDataUrl,
      mimeType: "image/jpeg",
      width: 800,
      height: 600,
      active: true,
      updatedAt: nowDate,
    })
  );
  await assertFails(
    sellerDb.collection("productImages").doc("prod-page-2").set({
      productId: "prod-page-2",
      storeId: SELLER_UID,
      ownerId: SELLER_UID,
      dataUrl: tooLargeDataUrl,
      mimeType: "image/jpeg",
      width: 800,
      height: 600,
      active: true,
      updatedAt: nowDate,
    })
  );
});

test("Daily visitor presence and product view analytics allow validated tracking writes and Dev-only reads", async () => {
  const dateKey = "2026-12-25";
  const visitorId = "app_1234567890abcdef";
  const now = new Date(Date.now() - 1000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const visitorRef = unauthDb
    .collection("analyticsDaily").doc(dateKey)
    .collection("visitors").doc(visitorId);
  const productViewRef = unauthDb
    .collection("analyticsDaily").doc(dateKey)
    .collection("productViews").doc("kopi-etam-1");

  // Unauthenticated visitor can create online heartbeat & update to offline / +1 view
  await assertSucceeds(
    visitorRef.set({
      dateKey,
      visitorId,
      label: "Pengunjung #cdef",
      source: "app",
      online: true,
      signedIn: false,
      viewCount: 0,
      firstSeenAt: now,
      lastSeenAt: now,
    })
  );
  await assertSucceeds(
    visitorRef.update({
      label: "Budi",
      source: "app",
      online: false,
      signedIn: true,
      viewCount: 1,
      lastSeenAt: new Date(Date.now() - 500),
    })
  );
  // Cannot jump viewCount by +5 or read visitors list
  await assertFails(
    visitorRef.update({
      viewCount: 6,
      lastSeenAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(unauthDb.collection("analyticsDaily").doc(dateKey).collection("visitors").get());

  // Unauthenticated visitor can create & increment daily product views by +1
  await assertSucceeds(
    productViewRef.set({
      dateKey,
      productId: "kopi-etam-1",
      productName: "Kopi Bubuk Etam",
      storeName: "JOEMBE",
      category: "Kopi & Teh",
      imageUrl: "",
      views: 1,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    productViewRef.update({
      productName: "Kopi Bubuk Etam",
      storeName: "JOEMBE",
      category: "Kopi & Teh",
      imageUrl: "",
      views: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Cannot forge +100 views
  await assertFails(
    productViewRef.update({
      views: 102,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Invalid source or dateKey denied
  await assertFails(
    unauthDb.collection("analyticsDaily").doc("invalid-date").collection("visitors").doc(visitorId).set({
      dateKey: "invalid-date",
      visitorId,
      label: "Test",
      source: "app",
      online: true,
      signedIn: false,
      viewCount: 0,
      firstSeenAt: now,
      lastSeenAt: now,
    })
  );

  // Regular seller & non-dev admin CANNOT read analytics
  const sellerDb = verifiedDb(SELLER_UID, "seller@gmail.com");
  const adminDb = verifiedDb(ADMIN_UID, ADMIN_EMAIL);
  await assertFails(sellerDb.collection("analyticsDaily").doc(dateKey).collection("visitors").get());
  await assertFails(adminDb.collection("analyticsDaily").doc(dateKey).collection("visitors").get());
  await assertFails(adminDb.collection("analyticsDaily").doc(dateKey).collection("productViews").get());

  // Verified Dev CAN read & sort both subcollections
  const devDb = verifiedDb(DEV_UID, DEV_EMAIL);
  const visitorsSnap = await assertSucceeds(
    devDb.collection("analyticsDaily").doc(dateKey)
      .collection("visitors")
      .orderBy("lastSeenAt", "desc")
      .limit(200)
      .get()
  );
  if (visitorsSnap.size !== 1) throw new Error("Expected 1 visitor doc");
  const viewsSnap = await assertSucceeds(
    devDb.collection("analyticsDaily").doc(dateKey)
      .collection("productViews")
      .orderBy("views", "desc")
      .limit(100)
      .get()
  );
  if (viewsSnap.size !== 1) throw new Error("Expected 1 productView doc");
});

test("Permanent delete removes product without image (seller) and cascades store, products, images, orders, items, and analytics (Dev)", async () => {
  const dateKey1 = "2026-12-24";
  const dateKey2 = "2026-12-25";
  const now = new Date(Date.now() - 1000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("stores").doc(SELLER_UID).set(validStorePayload(SELLER_UID));
    await db.collection("products").doc("seller-no-img").set({
      name: "Produk Tanpa Foto",
      category: "Kopi & Teh",
      description: "Produk milik penjual tanpa gambar.",
      material: "Kemasan 100g",
      price: 15000,
      stock: 5,
      imageUrl: "",
      variants: ["Standar"],
      featured: false,
      active: true,
      storeId: SELLER_UID,
      storeName: "Warung Etam Berkah",
      ownerId: SELLER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("products").doc("store-prod-a").set({
      name: "Produk Toko A",
      category: "Kopi & Teh",
      description: "Produk toko untuk uji hapus permanen.",
      material: "Kemasan 250g",
      price: 25000,
      stock: 10,
      imageUrl: "",
      variants: ["Standar"],
      featured: false,
      active: true,
      storeId: SELLER_UID,
      storeName: "Warung Etam Berkah",
      ownerId: SELLER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("productImages").doc("store-prod-a").set({
      productId: "store-prod-a",
      storeId: SELLER_UID,
      ownerId: SELLER_UID,
      dataUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAg=",
      mimeType: "image/jpeg",
      width: 100,
      height: 100,
      active: true,
      updatedAt: now,
    });
    await db.collection("orders").doc("ord-store-1").set({
      orderNumber: "KRS-DEL001",
      buyerId: BUYER_UID,
      buyerEmail: "buyer@gmail.com",
      storeId: SELLER_UID,
      storeName: "Warung Etam Berkah",
      sellerId: SELLER_UID,
      customerName: "Budi",
      phone: "081234567890",
      address: "Jl. Poros Muara Bengkal RT 01",
      city: "Kutai Timur",
      postalCode: "75656",
      paymentMethod: "COD",
      notes: "",
      subtotal: 25000,
      shippingFee: 10000,
      total: 35000,
      itemCount: 1,
      status: "Menunggu Konfirmasi",
      trackingNumber: "",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("orders").doc("ord-store-1").collection("items").doc("item-1").set({
      orderId: "ord-store-1",
      productId: "store-prod-a",
      productName: "Produk Toko A",
      variant: "Standar",
      unitPrice: 25000,
      quantity: 1,
      lineTotal: 25000,
      createdAt: now,
    });
    await db.collection("analyticsDaily").doc(dateKey1).collection("productViews").doc("store-prod-a").set({
      dateKey: dateKey1,
      productId: "store-prod-a",
      productName: "Produk Toko A",
      storeName: "Warung Etam Berkah",
      category: "Kopi & Teh",
      imageUrl: "",
      views: 4,
      updatedAt: now,
    });
    await db.collection("analyticsDaily").doc(dateKey2).collection("productViews").doc("store-prod-a").set({
      dateKey: dateKey2,
      productId: "store-prod-a",
      productName: "Produk Toko A",
      storeName: "Warung Etam Berkah",
      category: "Kopi & Teh",
      imageUrl: "",
      views: 7,
      updatedAt: now,
    });
  });

  // Seller can delete own product without image doc
  const sellerDb = verifiedDb(SELLER_UID, "seller@gmail.com");
  await assertSucceeds(sellerDb.collection("products").doc("seller-no-img").delete());
  // Non-dev seller CANNOT delete productViews analytics or orders
  await assertFails(sellerDb.collectionGroup("productViews").where("productId", "==", "store-prod-a").get());
  await assertFails(sellerDb.collection("orders").doc("ord-store-1").delete());

  // Verified Dev can query & permanently delete all related store data
  const devDb = verifiedDb(DEV_UID, DEV_EMAIL);
  const viewMatches = await assertSucceeds(
    devDb.collectionGroup("productViews").where("productId", "==", "store-prod-a").get()
  );
  if (viewMatches.size !== 2) throw new Error("Expected 2 historical productView docs");
  for (const d of viewMatches.docs) {
    await assertSucceeds(d.ref.delete());
  }
  await assertSucceeds(devDb.collection("orders").doc("ord-store-1").collection("items").doc("item-1").delete());
  await assertSucceeds(devDb.collection("orders").doc("ord-store-1").delete());
  await assertSucceeds(devDb.collection("productImages").doc("store-prod-a").delete());
  await assertSucceeds(devDb.collection("products").doc("store-prod-a").delete());
  await assertSucceeds(devDb.collection("stores").doc(SELLER_UID).delete());
});




