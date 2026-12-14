import { setTimeout as sleep } from 'node:timers/promises';

const databaseHost = process.env.FIREBASE_DATABASE_EMULATOR_HOST ?? '127.0.0.1:9000';
if (!/^(?:127\.0\.0\.1|localhost|\[::1\]):\d{1,5}$/.test(databaseHost)) {
    throw new Error('The Campus Taxi dispatcher requires a local Firebase database emulator.');
}
const database = 'http://' + databaseHost;
const namespace = 'demo-campustaxi-default-rtdb';
const pollInterval = 400;
const dispatchDelay = 1700;
const approachDurationSeconds = 15;
const boardingDelayMs = 3000;
const journeyDurationSeconds = 20;
const fares = { standard: 5400, large: 7400 };
const searchingNote = '배차 가능한 데모 차량을 찾고 있습니다.';
const assignedNote = '데모 차량이 출발했습니다.';
const arrivedNote = '데모 차량이 출발지에 도착했습니다.';
const drivingNote = '데모 차량이 목적지로 이동 중입니다.';
const completedNote = '데모 차량이 목적지에 도착했습니다.';

function finishesAt(timing) {
    return timing.startedAtMs + timing.durationSeconds * 1000;
}

async function request(path, options = {}) {
    const response = await fetch(database + path + '.json?ns=' + namespace, {
        ...options,
        headers: { Authorization: 'Bearer owner', ...options.headers },
        redirect: 'error',
        signal: AbortSignal.timeout(3000),
    });
    if (!response.ok && response.status !== 412) {
        throw new Error('Realtime Database emulator returned HTTP ' + response.status);
    }
    return response;
}

function isSearching(trip) {
    return trip?.status === 'SEARCHING' && trip.note === searchingNote;
}

function nextTrip(current, rideId, cancelled, now, ready) {
    const assigned = current?.status === 'ASSIGNED' && current.note === assignedNote;
    const arrived = current?.status === 'ARRIVING' && current.note === arrivedNote;
    if (cancelled && (!current || isSearching(current) || assigned || arrived)) {
        return {
            status: 'CANCELLED',
            fareWon: 0,
            driver: '',
            updatedAt: (current?.updatedAt ?? 0) + 1,
            note: '데모 예약이 취소되었습니다.',
        };
    }
    if (!current) {
        return {
            status: 'SEARCHING',
            fareWon: fares[rideId],
            driver: '',
            updatedAt: 1,
            note: searchingNote,
        };
    }
    const updatedAt = current.updatedAt + 1;
    if (isSearching(current) && ready) {
        return {
            ...current,
            status: 'ASSIGNED',
            driver: '데모 기사',
            updatedAt,
            note: assignedNote,
            approach: { startedAtMs: now, durationSeconds: approachDurationSeconds },
        };
    }
    if (assigned) {
        const timing = current.approach;
        if (!timing) {
            return { ...current, updatedAt, approach: { startedAtMs: now, durationSeconds: approachDurationSeconds } };
        }
        if (now >= finishesAt(timing)) {
            return { ...current, updatedAt, status: 'ARRIVING', note: arrivedNote };
        }
    }
    if (arrived && current.approach && now >= finishesAt(current.approach) + boardingDelayMs) {
        return {
            ...current,
            updatedAt,
            status: 'IN_PROGRESS',
            note: drivingNote,
            journey: { startedAtMs: now, durationSeconds: journeyDurationSeconds },
        };
    }
    if (current.status === 'IN_PROGRESS' && current.note === drivingNote &&
        current.journey && now >= finishesAt(current.journey)) {
        return { ...current, updatedAt, status: 'COMPLETED', note: completedNote };
    }
    return null;
}

async function updateTrip(uid, id, rideId, cancelled, now, ready) {
    const path = '/trips/' + encodeURIComponent(uid) + '/' + encodeURIComponent(id);
    const response = await request(path, { headers: { 'X-Firebase-ETag': 'true' } });
    const current = await response.json();
    const trip = nextTrip(current, rideId, cancelled, now, ready);
    if (!trip) return;

    const etag = response.headers.get('etag');
    if (!etag) throw new Error('Realtime Database emulator did not return an ETag.');
    await request(path, {
        method: 'PUT',
        headers: { 'If-Match': etag, 'Content-Type': 'application/json' },
        body: JSON.stringify(trip),
    });
}

async function run() {
    let waiting = new Map();
    let lastError = '';
    console.log('Campus Taxi local dispatch is ready.');
    while (true) {
        try {
            const snapshot = await (await request('/')).json() ?? {};
            const next = new Map();
            const now = Date.now();
            for (const [uid, bookings] of Object.entries(snapshot.bookingRequests ?? {})) {
                for (const [id, booking] of Object.entries(bookings)) {
                    if (!Object.hasOwn(fares, booking.rideId)) continue;
                    const trip = snapshot.trips?.[uid]?.[id];
                    const cancelled = Boolean(snapshot.cancellationRequests?.[uid]?.[id]);
                    const key = JSON.stringify([uid, id]);
                    const waitingSince = waiting.get(key) ?? now;
                    // Keep the delay in the worker. The database revision is a counter, not a timestamp.
                    if (!trip || isSearching(trip)) next.set(key, waitingSince);
                    const ready = now - waitingSince >= dispatchDelay;
                    if (nextTrip(trip, booking.rideId, cancelled, now, ready)) {
                        await updateTrip(uid, id, booking.rideId, cancelled, now, ready);
                    }
                }
            }
            waiting = next;
            lastError = '';
        } catch (error) {
            if (error.message !== lastError) console.error('Local dispatch: ' + error.message);
            lastError = error.message;
        }
        await sleep(pollInterval);
    }
}

await run();
