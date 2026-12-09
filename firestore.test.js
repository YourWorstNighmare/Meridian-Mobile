const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
const {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  orderBy,
  serverTimestamp,
  Timestamp,
} = require('firebase/firestore');

const PROJECT_ID = 'demo-no-project';

let testEnv;

function getDb(uid = null) {
  const context = uid ? testEnv.authenticatedContext(uid) : testEnv.unauthenticatedContext();
  return context.firestore();
}

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

test.after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('unauthenticated users cannot read or write user accounts, passwords, or sync data', async () => {
  const anonDb = getDb(null);
  await assertFails(getDoc(doc(anonDb, 'users/alice_123')));
  await assertFails(getDocs(collection(anonDb, 'users/alice_123/passwords')));
  await assertFails(getDocs(collection(anonDb, 'users/alice_123/bookmarks')));
  await assertFails(getDoc(doc(anonDb, 'users/alice_123/sync/preferences')));
  await assertFails(
    setDoc(doc(anonDb, 'users/alice_123/bookmarks/bm_1'), {
      userId: 'alice_123',
      title: 'Mozilla',
      url: 'https://mozilla.org/',
      pinned: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test('owner can create, read, and update their user account while preserving createdAt', async () => {
  const aliceDb = getDb('alice_123');
  const bobDb = getDb('bob_456');
  const userRef = doc(aliceDb, 'users/alice_123');

  await assertSucceeds(
    setDoc(userRef, {
      displayName: 'Alice',
      email: 'alice@example.com',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const snap = await assertSucceeds(getDoc(userRef));
  assert.equal(snap.exists(), true);

  await assertSucceeds(
    updateDoc(userRef, {
      displayName: 'Alice M.',
      email: 'alice@example.com',
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    updateDoc(userRef, {
      createdAt: Timestamp.fromMillis(Date.now() - 10000),
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(getDoc(doc(bobDb, 'users/alice_123')));
  await assertFails(getDocs(collection(aliceDb, 'users')));
});

test('owner can manage passwords while cross-user and invalid writes fail', async () => {
  const aliceDb = getDb('alice_123');
  const bobDb = getDb('bob_456');
  const credRef = doc(aliceDb, 'users/alice_123/passwords/entry_github');

  await assertSucceeds(
    setDoc(credRef, {
      userId: 'alice_123',
      siteHost: 'github.com',
      siteTitle: 'GitHub',
      username: 'alice@example.com',
      passwordValue: 'v@ult-secret-99',
      notes: 'Work repos',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const q = query(collection(aliceDb, 'users/alice_123/passwords'), orderBy('updatedAt', 'desc'));
  const listSnap = await assertSucceeds(getDocs(q));
  assert.equal(listSnap.size, 1);

  await assertSucceeds(
    updateDoc(credRef, {
      siteHost: 'github.com',
      siteTitle: 'GitHub Enterprise',
      username: 'alice.work@example.com',
      passwordValue: 'r0tated-secret!',
      notes: 'Updated',
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    setDoc(doc(aliceDb, 'users/alice_123/passwords/entry_ghost'), {
      userId: 'alice_123',
      siteHost: 'example.com',
      siteTitle: 'Example',
      username: 'alice',
      passwordValue: 'pass123',
      notes: '',
      extraAdminFlag: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    setDoc(doc(aliceDb, 'users/alice_123/passwords/entry_future'), {
      userId: 'alice_123',
      siteHost: 'example.com',
      siteTitle: 'Example',
      username: 'alice',
      passwordValue: 'pass123',
      notes: '',
      createdAt: Timestamp.fromMillis(Date.now() + 600000),
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(getDoc(doc(bobDb, 'users/alice_123/passwords/entry_github')));
  await assertFails(deleteDoc(doc(bobDb, 'users/alice_123/passwords/entry_github')));
  await assertSucceeds(deleteDoc(credRef));
});

test('owner can sync preferences, bookmarks, custom rules, history, and device tabs with validation', async () => {
  const aliceDb = getDb('alice_123');
  const bobDb = getDb('bob_456');

  // Synced preferences
  const prefsRef = doc(aliceDb, 'users/alice_123/sync/preferences');
  await assertSucceeds(
    setDoc(prefsRef, {
      userId: 'alice_123',
      themeMode: 'VOID',
      toolbarPosition: 'BOTTOM',
      compactToolbar: false,
      searchEngine: 'DUCKDUCKGO',
      trackerBlockingEnabled: true,
      httpsFirstEnabled: true,
      blockThirdPartyCookies: true,
      javaScriptEnabled: true,
      stripTrackingParams: true,
      sendGpcAndDnt: true,
      saveHistory: true,
      textZoom: 110,
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid docId under /sync/
  await assertFails(
    setDoc(doc(aliceDb, 'users/alice_123/sync/arbitrary_doc'), {
      userId: 'alice_123',
      themeMode: 'VOID',
      toolbarPosition: 'BOTTOM',
      compactToolbar: false,
      searchEngine: 'DUCKDUCKGO',
      trackerBlockingEnabled: true,
      httpsFirstEnabled: true,
      blockThirdPartyCookies: true,
      javaScriptEnabled: true,
      stripTrackingParams: true,
      sendGpcAndDnt: true,
      saveHistory: true,
      textZoom: 110,
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid textZoom out of range
  await assertFails(
    updateDoc(prefsRef, {
      textZoom: 500,
      updatedAt: serverTimestamp(),
    })
  );

  // Bookmarks
  const bmRef = doc(aliceDb, 'users/alice_123/bookmarks/bm_mozilla');
  await assertSucceeds(
    setDoc(bmRef, {
      userId: 'alice_123',
      title: 'Mozilla',
      url: 'https://www.mozilla.org/',
      pinned: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(bmRef, {
      pinned: false,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDocs(collection(bobDb, 'users/alice_123/bookmarks')));

  // Custom rules
  const ruleRef = doc(aliceDb, 'users/alice_123/customRules/rule_ads');
  await assertSucceeds(
    setDoc(ruleRef, {
      userId: 'alice_123',
      domain: 'tracker.example.com',
      action: 'BLOCK',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(aliceDb, 'users/alice_123/customRules/rule_bad'), {
      userId: 'alice_123',
      domain: 'tracker.example.com',
      action: 'UNKNOWN_ACTION',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // History
  const histRef = doc(aliceDb, 'users/alice_123/history/hist_1');
  await assertSucceeds(
    setDoc(histRef, {
      userId: 'alice_123',
      title: 'DuckDuckGo',
      url: 'https://duckduckgo.com/',
      visitedAtMillis: Date.now(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Device session tabs
  const devRef = doc(aliceDb, 'users/alice_123/devices/desktop_win_1');
  await assertSucceeds(
    setDoc(devRef, {
      userId: 'alice_123',
      deviceName: 'Windows Workstation',
      platform: 'Windows Gecko',
      tabs: [
        { title: 'Mozilla', url: 'https://www.mozilla.org/' },
        { title: 'EFF', url: 'https://www.eff.org/' },
      ],
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(bobDb, 'users/alice_123/devices/desktop_win_1')));
});
