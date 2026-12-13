import { setTimeout as sleep } from 'node:timers/promises';

const database = 'http://127.0.0.1:9000';
const namespace = 'demo-campustaxi-default-rtdb';
const pollInterval = 400;
const dispatchDelay = 1700;
const fares = { standard: 5400, large: 7400 };
const assignedNote = '데모 차량이 출발했습니다.';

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

async function updateTrip(uid, id, rideId, cancelled) {
    const path = '/trips/' + encodeURIComponent(uid) + '/' + encodeURIComponent(id);
    const response = await request(path, { headers: { 'X-Firebase-ETag': 'true' } });
    const current = await response.json();
    const canCancelAssigned = current?.status === 'ASSIGNED' && current.note === assignedNote;
    if (current && !(cancelled && canCancelAssigned)) return;

    const etag = response.headers.get('etag');
    if (!etag) throw new Error('Realtime Database emulator did not return an ETag.');
    const trip = {
        status: cancelled ? 'CANCELLED' : 'ASSIGNED',
        fareWon: cancelled ? 0 : fares[rideId],
        driver: cancelled ? '' : '데모 기사',
        updatedAt: (current?.updatedAt ?? 0) + 1,
        note: cancelled ? '데모 예약이 취소되었습니다.' : assignedNote,
    };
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
                    if (trip) {
                        if (cancelled && trip.status === 'ASSIGNED' && trip.note === assignedNote) {
                            await updateTrip(uid, id, booking.rideId, true);
                        }
                    } else if (cancelled || now - (waiting.get(key) ?? now) >= dispatchDelay) {
                        await updateTrip(uid, id, booking.rideId, cancelled);
                    } else {
                        next.set(key, waiting.get(key) ?? now);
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
