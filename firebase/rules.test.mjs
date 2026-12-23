import { test, before, beforeEach, after } from 'node:test';
import { readFileSync } from 'node:fs';
import assert from 'node:assert/strict';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { 
  doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, 
  collection, query, where, writeBatch, 
  increment, arrayUnion, arrayRemove, 
  serverTimestamp 
} from 'firebase/firestore';

const profile = (name) => ({ name, nickname: '', style: '', racket: '' });
const player = (name, elo = 1500) => ({ ...profile(name), joinedAt: 1, elo, eloSingles: elo, eloDoubles: elo });

let env;

before(async () => {
  env = await initializeTestEnvironment({ projectId: 'demo-devminton', firestore: { host: '127.0.0.1', port: 8080, rules: readFileSync(new URL('./firestore.rules', import.meta.url), 'utf8') } });
});

after(async () => {
  env.cleanup();
});

const clients = new Map();
const db = (uid) => {
  if (!clients.has(uid)) clients.set(uid, env.authenticatedContext(uid).firestore());
  return clients.get(uid);
};

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();

    await db.doc('clubs/c1').set({ name: 'Club', ownerId: 'own', code: 'AB2CD3', createdAt: 1, memberIds: ['own', 'mem'] });
    await db.doc('clubCodes/AB2CD3').set({ clubId: 'c1', name: 'Club' });
    await db.doc('clubs/c1/members/own').set(player('Own'));
    await db.doc('clubs/c1/members/mem').set(player('Mem'));
    await db.doc('clubs/c1/members/legacy').set(player('Legacy', 1700));
    await db.doc('users/own').set(profile('Own'));
    await db.doc('clubs/c1/matches/m0').set({ recordedBy: 'own' });
    await db.doc('clubs/c1/shuttles/2026-12-23').set({ count: 3 });
    await db.doc('clubs/c1/requests/req').set({ ...profile('Req'), createdAt: 1 });
  });
});

test('user reads and writes own users doc (uid mem, setDoc users/mem) succeeds', async () => {
  const memDb = db('mem');
  await assertSucceeds(setDoc(doc(memDb, 'users', 'mem'), profile('Mem')));
  await assertSucceeds(getDoc(doc(memDb, 'users', 'mem')));
});

test("user cannot read or write another user's doc (mem on users/own) fails", async () => {
  const memDb = db('mem');
  await assertFails(setDoc(doc(memDb, 'users', 'own'), profile('Own')));
  await assertFails(getDoc(doc(memDb, 'users', 'own')));
});

test('signed-in outsider \'out\' can get clubCodes/AB2CD3', async () => {
  const outDb = db('out');
  await assertSucceeds(getDoc(doc(outDb, 'clubCodes', 'AB2CD3')));
});

test('outsider cannot list the clubCodes collection', async () => {
  const outDb = db('out');
  await assertFails(getDocs(query(collection(outDb, 'clubCodes'))));
});

test('nobody overwrites an existing code: own setDoc clubCodes/AB2CD3 fails, out updateDoc fails', async () => {
  const ownDb = db('own');
  await assertFails(setDoc(doc(ownDb, 'clubCodes', 'AB2CD3'), { clubId: 'c1', name: 'Club Updated' }));

  const outDb = db('out');
  await assertFails(updateDoc(doc(outDb, 'clubCodes', 'AB2CD3'), { name: 'Club Updated' }));
});

test('outsider cannot read clubs/c1, clubs/c1/members/own, clubs/c1/matches/m0, clubs/c1/shuttles/2026-12-23 (four assertFails)', async () => {
  const outDb = db('out');

  await assertFails(getDoc(doc(outDb, 'clubs/c1')));
  await assertFails(getDoc(doc(outDb, 'clubs/c1/members/own')));
  await assertFails(getDoc(doc(outDb, 'clubs/c1/matches/m0')));
  await assertFails(getDoc(doc(outDb, 'clubs/c1/shuttles/2026-12-23')));
});

test('member mem can read those same four docs and list the members and matches collections', async () => {
  const memDb = db('mem');

  await assertSucceeds(getDoc(doc(memDb, 'clubs/c1')));
  await assertSucceeds(getDoc(doc(memDb, 'clubs/c1/members/own')));
  await assertSucceeds(getDoc(doc(memDb, 'clubs/c1/matches/m0')));
  await assertSucceeds(getDoc(doc(memDb, 'clubs/c1/shuttles/2026-12-23')));

  await assertSucceeds(getDocs(query(collection(memDb, 'clubs/c1/members'))));
  await assertSucceeds(getDocs(query(collection(memDb, 'clubs/c1/matches'))));
});

test('member can query collection clubs where(memberIds,array-contains,mem)', async () => {
  const memDb = db('mem');
  await assertSucceeds(getDocs(query(collection(memDb, 'clubs'), where('memberIds', 'array-contains', 'mem'))));
});

test('outsider cannot query collection clubs where(memberIds,array-contains,mem)', async () => {
  const outDb = db('out');
  await assertFails(getDocs(query(collection(outDb, 'clubs'), where('memberIds', 'array-contains', 'mem'))));
});

test('unauthenticated context (env.unauthenticatedContext().firestore()) cannot read clubs/c1 or clubCodes/AB2CD3', async () => {
  const unauthDb = env.unauthenticatedContext().firestore();

  await assertFails(getDoc(doc(unauthDb, 'clubs/c1')));
  await assertFails(getDoc(doc(unauthDb, 'clubCodes/AB2CD3')));
});

function createClub(uid, over = {}) {
  const batch = writeBatch(db(uid));

  batch.set(doc(db(uid), 'clubs/n1'), {
    name: 'New',
    ownerId: uid,
    code: 'ZZ9ZZ9',
    createdAt: serverTimestamp(),
    memberIds: [uid],
    ...over.club,
  });

  if (over.member !== null) {
    batch.set(doc(db(uid), 'clubs/n1/members/' + uid), {
      ...player('New'),
      ...over.member,
    });
  }

  if (over.code !== null) {
    batch.set(doc(db(uid), 'clubCodes/ZZ9ZZ9'), {
      clubId: 'n1',
      name: 'New',
      ...over.code,
    });
  }

  return batch.commit();
}

test("'out' creates a club with member and code together: succeeds", async () => {
  await assertSucceeds(createClub('out', {
    club: { name: 'New' },
    member: player('New'),
    code: { clubId: 'n1', name: 'New' },
  }));
});

test("creating without the member doc (member: null) fails", async () => {
  await assertFails(createClub('out', { member: null }));
});

test("creating without the code doc (code: null) fails", async () => {
  await assertFails(createClub('out', { code: null }));
});

test("creating with club.ownerId 'own' as user 'out' fails", async () => {
  await assertFails(createClub('out', { club: { ownerId: 'own' } }));
});

test("creating with member.elo 1600 fails", async () => {
  await assertFails(createClub('out', { member: { elo: 1600 } }));
});

test("creating with club.memberIds ['out', 'mem'] fails", async () => {
  await assertFails(createClub('out', { club: { memberIds: ['out', 'mem'] } }));
});

test("creating with club.name '' fails, and with a name of 61 characters fails", async () => {
  await assertFails(createClub('out', { club: { name: '' }, code: { name: '' } }));
  await assertFails(createClub('out', { club: { name: 'a'.repeat(61) }, code: { name: 'a'.repeat(61) } }));
});

test("'out' creates own request, then reads it, then deletes it: all succeed", async () => {
  const outDb = db('out');
  const reqRef = doc(outDb, 'clubs/c1/requests/out');
  await assertSucceeds(setDoc(reqRef, { ...profile('Out'), createdAt: serverTimestamp() }));
  await assertSucceeds(getDoc(reqRef));
  await assertSucceeds(deleteDoc(reqRef));
});

test("'out' reads own request that does not exist: succeeds", async () => {
  const outDb = db('out');
  await assertSucceeds(getDoc(doc(outDb, 'clubs/c1/requests/out')));
});

test("'out' creating a request with id 'other' fails", async () => {
  const outDb = db('out');
  await assertFails(setDoc(doc(outDb, 'clubs/c1/requests/other'), { ...profile('Out'), createdAt: serverTimestamp() }));
});

test("existing member 'mem' creating own request fails", async () => {
  const memDb = db('mem');
  await assertFails(setDoc(doc(memDb, 'clubs/c1/requests/mem'), { ...profile('Mem'), createdAt: serverTimestamp() }));
});

test("'out' reading clubs/c1/requests/req fails; owner 'own' listing collection clubs/c1/requests succeeds", async () => {
  const outDb = db('out');
  await assertFails(getDoc(doc(outDb, 'clubs/c1/requests/req')));

  const memDb = db('mem');
  await assertFails(getDoc(doc(memDb, 'clubs/c1/requests/req')));

  const ownDb = db('own');
  await assertSucceeds(getDocs(query(collection(ownDb, 'clubs/c1/requests'))));
});

test("'out' creating a request with a 61 character name fails", async () => {
  const outDb = db('out');
  await assertFails(setDoc(doc(outDb, 'clubs/c1/requests/out'), {
    ...profile('Out'),
    name: 'a'.repeat(61),
    createdAt: serverTimestamp(),
  }));
});

test("'out' creating a request with createdAt: 5 fails", async () => {
  const outDb = db('out');
  await assertFails(setDoc(doc(outDb, 'clubs/c1/requests/out'), {
    ...profile('Out'),
    createdAt: 5,
  }));
});

function approve(actor, uid, parts = {}) {
  const batch = writeBatch(db(actor));

  if (parts.member !== false) {
    batch.set(doc(db(actor), `clubs/c1/members/${uid}`), { ...player('Req'), ...parts.memberData });
  }

  if (parts.club !== false) {
    batch.update(doc(db(actor), 'clubs/c1'), { memberIds: arrayUnion(uid) });
  }

  if (parts.request !== false) {
    batch.delete(doc(db(actor), `clubs/c1/requests/${uid}`));
  }

  return batch.commit();
}

function leave(actor, uid, parts = {}) {
  const batch = writeBatch(db(actor));

  if (parts.member !== false) {
    batch.delete(doc(db(actor), `clubs/c1/members/${uid}`));
  }

  if (parts.club !== false) {
    batch.update(doc(db(actor), 'clubs/c1'), { memberIds: arrayRemove(uid) });
  }

  return batch.commit();
}

test('owner approves req', async () => {
  await assertSucceeds(approve('own','req'));
});

test("'req' cannot approve themselves", async () => {
  await assertFails(approve('req','req'));
});

test("'mem' cannot approve 'req'", async () => {
  await assertFails(approve('mem','req'));
});

test("owner cannot approve ghost who has no request", async () => {
  await assertFails(approve('own','ghost'));
});

test("owner approving with parts.club false fails", async () => {
  await assertFails(approve('own','req', { club: false }));
});

test("owner approving with parts.member false fails", async () => {
  await assertFails(approve('own','req', { member: false }));
});

test("owner approving with parts.request false fails", async () => {
  await assertFails(approve('own','req', { request: false }));
});

test("owner approving with memberData { elo: 1600 } fails", async () => {
  await assertFails(approve('own','req', { memberData: { elo: 1600 } }));
});

test("'own' can delete their own request", async () => {
  await assertSucceeds(deleteDoc(doc(db('own'), 'clubs/c1/requests/req')));
});

test("'mem' cannot delete the request", async () => {
  await assertFails(deleteDoc(doc(db('mem'), 'clubs/c1/requests/req')));
});

test("'mem' leaves", async () => {
  await assertSucceeds(leave('mem','mem'));
});

test("'mem' leaving with parts.member false fails", async () => {
  await assertFails(leave('mem','mem', { member: false }));
});

test("'mem' leaving with parts.club false fails", async () => {
  await assertFails(leave('mem','mem', { club: false }));
});

test("owner removes 'mem'", async () => {
  await assertSucceeds(leave('own','mem'));
});

test("'mem' cannot remove 'own'", async () => {
  await assertFails(leave('mem','own'));
});

test("owner cannot leave", async () => {
  await assertFails(leave('own','own'));
});

test("owner deletes clubs/c1/members/legacy", async () => {
  await assertSucceeds(deleteDoc(doc(db('own'), 'clubs/c1/members/legacy')));
});

test("'mem' deleting legacy fails", async () => {
  await assertFails(deleteDoc(doc(db('mem'), 'clubs/c1/members/legacy')));
});

test("nobody changes ownerId for 'own'", async () => {
  await assertFails(updateDoc(doc(db('own'), 'clubs/c1'), { ownerId: 'mem' }));
});

test("nobody changes ownerId for 'mem'", async () => {
  await assertFails(updateDoc(doc(db('mem'), 'clubs/c1'), { ownerId: 'mem' }));
});

test("deleteDoc clubs/c1 as 'own' fails", async () => {
  await assertFails(deleteDoc(doc(db('own'), 'clubs/c1')));
});

test('mem updateDoc clubs/c1/members/mem with profile(New name) succeeds', async () => {
  const memDb = db('mem');
  await assertSucceeds(updateDoc(doc(memDb, 'clubs/c1/members/mem'), profile('New name')));
});

test('mem updateDoc clubs/c1/members/own { name: X } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/members/own'), { name: 'X' }));
});

test('own updateDoc clubs/c1/members/mem { name: X } fails', async () => {
  const ownDb = db('own');
  await assertFails(updateDoc(doc(ownDb, 'clubs/c1/members/mem'), { name: 'X' }));
});

test('mem updateDoc clubs/c1/members/mem { name: } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/members/mem'), { name: '' }));
});

test('mem updateDoc clubs/c1/members/mem { joinedAt: 2 } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/members/mem'), { joinedAt: 2 }));
});

test('mem updateDoc clubs/c1/members/own { elo: increment(37), eloSingles: increment(-37) } succeeds', async () => {
  const memDb = db('mem');
  await assertSucceeds(updateDoc(doc(memDb, 'clubs/c1/members/own'), { elo: increment(37), eloSingles: increment(-37) }));
});

test('mem updateDoc clubs/c1/members/own { elo: increment(38) } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/members/own'), { elo: increment(38) }));
});

test('mem updateDoc clubs/c1/members/own { eloDoubles: increment(-38) } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/members/own'), { eloDoubles: increment(-38) }));
});

test('out updateDoc clubs/c1/members/own { elo: increment(1) } fails', async () => {
  const outDb = db('out');
  await assertFails(updateDoc(doc(outDb, 'clubs/c1/members/own'), { elo: increment(1) }));
});

test('mem updateDoc clubs/c1/members/own { elo: x } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/members/own'), { elo: 'x' }));
});

test('mem updateDoc clubs/c1/shuttles/2026-12-23 { count: increment(2) } succeeds', async () => {
  const memDb = db('mem');
  await assertSucceeds(updateDoc(doc(memDb, 'clubs/c1/shuttles/2026-12-23'), { count: increment(2) }));
});

test('mem setDoc clubs/c1/shuttles/2026-12-24 { count: 0 } succeeds', async () => {
  const memDb = db('mem');
  await assertSucceeds(setDoc(doc(memDb, 'clubs/c1/shuttles/2026-12-24'), { count: 0 }));
});

test('mem updateDoc clubs/c1/shuttles/2026-12-23 { count: increment(-4) } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/shuttles/2026-12-23'), { count: increment(-4) }));
});

test('mem updateDoc clubs/c1/shuttles/2026-12-23 { note: x } fails', async () => {
  const memDb = db('mem');
  await assertFails(updateDoc(doc(memDb, 'clubs/c1/shuttles/2026-12-23'), { note: 'x' }));
});

test('out updateDoc clubs/c1/shuttles/2026-12-23 { count: increment(1) } fails', async () => {
  const outDb = db('out');
  await assertFails(updateDoc(doc(outDb, 'clubs/c1/shuttles/2026-12-23'), { count: increment(1) }));
});

function saveMatch(actor, id, over = {}) {
  const batch = writeBatch(db(actor));
  const now = Date.now();
  batch.set(doc(db(actor), 'clubs/c1/matches/' + id), {
    mode: 'SINGLES', kind: 'RANKED', court: 1, teamA: ['own'], teamB: ['mem'],
    games: [{ a: 21, b: 10 }], startedAt: now - 600000, endedAt: now,
    eloDelta: { own: 18, mem: -18 }, eloAfter: { own: 1518, mem: 1482 },
    recordedBy: actor, savedAt: serverTimestamp(), ...over,
  });
  batch.update(doc(db(actor), 'clubs/c1/members/own'), { elo: increment(18), eloSingles: increment(18) });
  batch.update(doc(db(actor), 'clubs/c1/members/mem'), { elo: increment(-18), eloSingles: increment(-18) });
  return batch.commit();
}

test('member saves a match with Elo changes', async () => {
  await assertSucceeds(saveMatch('mem','m1'));
});

test('outsider cannot save a match', async () => {
  await assertFails(saveMatch('out','m1'));
});

test('recordedBy must be the writer', async () => {
  await assertFails(saveMatch('mem','m1',{ recordedBy: 'own' }));
});

test('savedAt must be server time', async () => {
  await assertFails(saveMatch('mem','m1',{ savedAt: 5 }));
});

test('resending a saved match is refused and does not count Elo twice', async () => {
  await assertSucceeds(saveMatch('mem','m1'));
  await assertFails(saveMatch('mem','m1'));
  const memDb = db('mem');
  const snap = await getDoc(doc(memDb, 'clubs/c1/members/own'));
  assert.equal(snap.data().elo, 1518);
});

test('owner cannot update match m0', async () => {
  await assertFails(updateDoc(doc(db('own'), 'clubs/c1/matches/m0'), { court: 2 }));
});

test('owner cannot delete match m0', async () => {
  await assertFails(deleteDoc(doc(db('own'), 'clubs/c1/matches/m0')));
});
const game = { a: 21, b: 10 };
const doubles = { mode: 'DOUBLES', teamA: ['own', 'legacy'], teamB: ['mem', 'fourth'] };

for (const [label, over] of [
  ['empty teams', { teamA: [], teamB: [], eloDelta: {}, eloAfter: {} }],
  ['3 players', { teamA: ['own', 'legacy'] }],
  ['a player id with a slash', { teamA: ['a/b'], eloDelta: {}, eloAfter: {} }],
  ['DOUBLES with 1 player a side', { mode: 'DOUBLES' }],
  ['an unknown kind', { kind: 'OTHER' }],
  ['6 games', { games: Array(6).fill(game) }],
  ['a game with an extra key', { games: [{ ...game, c: 1 }] }],
  ['a junk extra field', { junk: 1 }],
  ['endedAt in the year 2100', { endedAt: Date.UTC(2100, 0, 1) }],
  ['an eloDelta of 38', { eloDelta: { own: 38, mem: -18 } }],
  ['an eloDelta for a stranger', { eloDelta: { stranger: 1 } }],
]) {
  test('a match with ' + label + ' is refused', async () => {
    await assertFails(saveMatch('mem', 'm1', over));
  });
}

test('a complete DOUBLES match of 3 games is accepted', async () => {
  await assertSucceeds(saveMatch('mem', 'm1', {
    ...doubles,
    games: [game, { a: 18, b: 21 }, game],
    eloDelta: { own: 18, legacy: 18, mem: -18, fourth: -18 },
    eloAfter: { own: 1518, legacy: 1718, mem: 1482, fourth: 1482 },
  }));
});

test('a FRIENDLY match with no Elo is accepted', async () => {
  await assertSucceeds(saveMatch('mem', 'm1', { kind: 'FRIENDLY', eloDelta: {}, eloAfter: {} }));
});

test('a shuttle count of 1001 is refused', async () => {
  await assertFails(setDoc(doc(db('mem'), 'clubs/c1/shuttles/2026-12-23'), { count: 1001 }));
});

test('a request with an extra field is refused', async () => {
  await assertFails(setDoc(doc(db('out'), 'clubs/c1/requests/out'), { ...profile('Out'), createdAt: serverTimestamp(), junk: 1 }));
});

test('a member with an extra field is refused', async () => {
  await assertFails(approve('own', 'req', { memberData: { junk: 1 } }));
});

test('a club or a club code with an extra field is refused', async () => {
  await assertFails(createClub('out', { club: { junk: 1 } }));
  await assertFails(createClub('out', { code: { junk: 1 } }));
});

test("owner removing 'mem' only from memberIds is refused", async () => {
  await assertFails(leave('own', 'mem', { member: false }));
});

test('the largest real save (5 games, four Elo updates) stays under the rules expression limit', async () => {
  await env.withSecurityRulesDisabled((ctx) => ctx.firestore().doc('clubs/c1/members/fourth').set(player('Fourth')));
  const batch = writeBatch(db('mem'));
  const now = Date.now();
  batch.set(doc(db('mem'), 'clubs/c1/matches/m9'), {
    mode: 'DOUBLES', kind: 'FRIENDLY', court: 1, teamA: ['own','legacy'], teamB: ['mem','fourth'],
    games: Array(5).fill({ a: 21, b: 10 }), startedAt: now - 1, endedAt: now,
    eloDelta: { own: 18, legacy: 18, mem: -18, fourth: -18 }, eloAfter: { own: 1518, legacy: 1718, mem: 1482, fourth: 1482 },
    recordedBy: 'mem', savedAt: serverTimestamp(),
  });
  for (const [id, d] of [['own',18],['legacy',18],['mem',-18],['fourth',-18]])
    batch.update(doc(db('mem'), 'clubs/c1/members/' + id), { elo: increment(d), eloSingles: increment(0), eloDoubles: increment(d) });
  await assertSucceeds(batch.commit());
});
