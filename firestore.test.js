const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_01";
const BOB_UID = "bob_trader_02";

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

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice Trader",
    email: "alice@riskx.app",
    darkTheme: true,
    defaultCurrency: "USD",
    timezoneId: "UTC",
    dailyWarningPercent: 75.0,
    overallWarningPercent: 75.0,
    journalReminderEnabled: false,
    onboardingCompleted: true,
    demoSeeded: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAccountPayload(uid, ts) {
  return {
    userId: uid,
    name: "Main ECN",
    brokerName: "IC Markets",
    accountType: "PERSONAL",
    currency: "USD",
    startingBalance: 25000.0,
    currentBalance: 26500.0,
    currentEquity: 26700.0,
    usedMargin: 800.0,
    openRiskAmount: 250.0,
    leverage: 100,
    defaultRiskPercent: 1.0,
    demoData: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTradePayload(uid, ts) {
  return {
    userId: uid,
    accountId: "acc_01",
    symbol: "XAUUSD",
    direction: "BUY",
    entryPrice: 2640.5,
    stopLoss: 2632.5,
    takeProfit: 2664.5,
    exitPrice: 2660.0,
    lotSize: 0.5,
    riskPercent: 1.0,
    riskAmount: 250.0,
    profitLoss: 975.0,
    rrRatio: 3.9,
    openedAtMillis: 1735000000000,
    closedAtMillis: 1735007200000,
    sessionName: "New York",
    strategy: "Liquidity Sweep",
    notes: "Clean sweep below Asian low",
    demoData: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validChallengePayload(uid, ts) {
  return {
    userId: uid,
    accountId: "acc_01",
    firmName: "FTMO",
    challengeType: "Phase 1",
    startingBalance: 100000.0,
    profitTargetPercent: 10.0,
    dailyLossLimitPercent: 5.0,
    maxOverallLossPercent: 10.0,
    minimumTradingDays: 4,
    resetTimeHourUtc: 0,
    timezoneId: "UTC",
    drawdownMode: "STATIC",
    drawdownBasis: "EQUITY",
    currentBalance: 102000.0,
    currentEquity: 102000.0,
    dayStartBalance: 101500.0,
    highWaterMark: 102500.0,
    tradingDaysCompleted: 2,
    demoData: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("trades").get()
  );
});

test("Owner can create, read, and partially update profile, account, trade, spec, and prop challenge", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts))
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .update({ darkTheme: false, updatedAt: new Date(Date.now() - 1000) })
  );

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("trading_accounts")
      .doc("acc_01")
      .set(validAccountPayload(ALICE_UID, ts))
  );

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("trades")
      .doc("trd_01")
      .set(validTradePayload(ALICE_UID, ts))
  );

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("prop_firm_challenges")
      .doc("prop_01")
      .set(validChallengePayload(ALICE_UID, ts))
  );

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("instrument_specifications")
      .doc("spec_xau")
      .set({
        userId: ALICE_UID,
        brokerName: "IC Markets",
        symbol: "XAUUSD",
        displayName: "Gold Spot",
        assetClass: "GOLD",
        baseCurrency: "XAU",
        quoteCurrency: "USD",
        contractSize: 100.0,
        tickSize: 0.01,
        tickValue: 1.0,
        pipSize: 0.1,
        minLot: 0.01,
        maxLot: 50.0,
        lotStep: 0.01,
        marginMethod: "NOTIONAL_DIV_LEVERAGE",
        fixedMarginPerLot: 0.0,
        marginPercent: 1.0,
        commissionPerLotRoundTurn: 7.0,
        defaultSpreadPips: 2.0,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // List subcollections matches Kotlin snapshots() queries
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("trades").get()
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("trading_accounts").get()
  );
});

test("Cross-user isolation: Bob cannot read or write Alice records", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("trades")
      .doc("trd_alice")
      .set(validTradePayload(ALICE_UID, ts))
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("trades").get()
  );
  await assertFails(
    bob
      .collection("users")
      .doc(ALICE_UID)
      .collection("trades")
      .doc("trd_alice")
      .update({ notes: "Hacked", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Schema hardening: rejects ghost fields, @DocumentId 'id' field, immutable createdAt mutation, and future timestamps", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Reject ghost field
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .set({ ...validProfilePayload(ALICE_UID, ts), isAdmin: true })
  );

  // Reject redundant 'id' field when @DocumentId is used
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("trades")
      .doc("trd_bad_id")
      .set({ ...validTradePayload(ALICE_UID, ts), id: "trd_bad_id" })
  );

  // Reject future timestamp
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Reject immutable createdAt update
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("trading_accounts")
      .doc("acc_immutable")
      .set(validAccountPayload(ALICE_UID, ts))
  );
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("trading_accounts")
      .doc("acc_immutable")
      .update({
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});
