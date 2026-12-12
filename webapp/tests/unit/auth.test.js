import { describe, expect, it, vi } from 'vitest';
import {
    AUTH_URL, AuthError, APP_NAME, createPendingSignIn, createSessionStore, readReturn, randomState, REVIEW_START_KEY, reviewSignIn,
    signIn, signInUrl
} from '../../src/js/auth.js';

/**
 * Create an in-memory Web Storage.
 * @returns {{getItem: Function, setItem: Function, removeItem: Function, data: Map<string, string>}} the storage
 */
function memoryStorage() {
    const data = new Map();
    return {
        data,
        getItem: key => data.get(key) ?? null,
        setItem: (key, value) => data.set(key, String(value)),
        removeItem: key => data.delete(key)
    };
}

describe('signInUrl', () => {
    it('points to Auth with the app name, the return URL, and the state', () => {
        const url = new URL(signInUrl('https://hiscores.test/#/auth-callback', { state: 's1' }));
        expect(`${url.origin}${url.pathname}`).toBe(`${AUTH_URL}/sign-in`);
        expect(Object.fromEntries(url.searchParams)).toEqual({
            'app-name': APP_NAME,
            'app-redirect-url': 'https://hiscores.test/#/auth-callback',
            'app-state': 's1'
        });
    });

    it('omits the state when none is given', () => {
        expect(new URL(signInUrl('https://hiscores.test/')).searchParams.has('app-state')).toBe(false);
    });
});

describe('randomState', () => {
    it('gives 22 URL-safe characters that differ per call', () => {
        const [first, second] = [randomState(), randomState()];
        expect(first).toMatch(/^[A-Za-z0-9_-]{22}$/u);
        expect(first).not.toBe(second);
    });
});

describe('readReturn', () => {
    it('reads the code and the state that Auth appended', () => {
        expect(readReturn('#/auth-callback?authorization-code=abc&state=s1')).toEqual({ code: 'abc', state: 's1' });
    });

    it('reads an error return', () => {
        expect(readReturn('#/auth-callback?error=access_denied&state=s1')).toEqual({ error: 'access_denied', state: 's1' });
    });

    it('treats a return without a code as an error', () => {
        expect(readReturn('#/auth-callback?state=s1')).toEqual({ error: 'missing-code', state: 's1' });
    });

    it('answers null for a hash that is no return', () => {
        expect(readReturn('#/games/1')).toBeNull();
        expect(readReturn('')).toBeNull();
    });
});

describe('createPendingSignIn', () => {
    it('keeps the state and the route to return to, and consumes them once', () => {
        const pending = createPendingSignIn(memoryStorage());
        pending.save({ state: 's1', returnTo: '#/games/2' });
        expect(pending.take()).toEqual({ state: 's1', returnTo: '#/games/2' });
        expect(pending.take()).toBeNull();
    });

    it('answers null for damaged data', () => {
        const storage = memoryStorage();
        storage.setItem('hiscores.sign-in', '{oops');
        expect(createPendingSignIn(storage).take()).toBeNull();
    });
});

describe('createSessionStore', () => {
    const session = { token: 't', expiry: '2099-01-01T00:00:00Z', user: { id: 3, name: 'Hilde', email: 'h@x.test', realms: ['owner'] } };

    it('saves and loads a session', () => {
        const store = createSessionStore(memoryStorage());
        store.save(session);
        expect(store.load()).toEqual(session);
        expect(store.token()).toBe('t');
    });

    it('drops an expired session', () => {
        const storage = memoryStorage();
        const store = createSessionStore(storage, () => Date.parse('2100-01-01T00:00:00Z'));
        store.save(session);
        expect(store.load()).toBeNull();
        expect(storage.data.size).toBe(0);
    });

    it('answers null without a session or with damaged data', () => {
        const storage = memoryStorage();
        const store = createSessionStore(storage);
        expect(store.load()).toBeNull();
        storage.setItem('hiscores.session', 'nope');
        expect(store.load()).toBeNull();
        expect(store.token()).toBeNull();
    });

    it('clears the session', () => {
        const store = createSessionStore(memoryStorage());
        store.save(session);
        store.clear();
        expect(store.load()).toBeNull();
    });

    it('tells admins from other users', () => {
        const store = createSessionStore(memoryStorage());
        store.save(session);
        expect(store.isAdmin()).toBe(false);
        store.save({ ...session, user: { ...session.user, realms: ['owner', 'admin'] } });
        expect(store.isAdmin()).toBe(true);
    });
});

describe('signIn', () => {
    const user = { id: 3, name: 'Hilde', email: 'h@x.test', realms: ['owner'] };
    const api = {
        completeSignIn: async () => ({ email: 'h@x.test', 'one-time-passcode': 'k7' }),
        openSession: async () => ({ 'bearer-token': 'tok', 'expiration-time': '2099-01-01T00:00:00Z' }),
        getUser: async () => user
    };

    it('trades the code for a session and fetches the user with the new token', async () => {
        const calls = [];
        const tokens = [];
        const client = {
            ...api,
            completeSignIn: async code => {
                calls.push(code);
                return api.completeSignIn();
            }
        };
        const result = await signIn(client, { code: 'abc', state: 's1' }, { state: 's1', returnTo: '#/games/2' }, token => tokens.push(token));
        expect(calls).toEqual(['abc']);
        expect(tokens).toEqual(['tok']);
        expect(result).toEqual({ session: { token: 'tok', expiry: '2099-01-01T00:00:00Z', user }, returnTo: '#/games/2' });
    });

    it('rejects a return whose state differs from the one sent', async () => {
        await expect(signIn(api, { code: 'abc', state: 'other' }, { state: 's1', returnTo: '#/' }, () => {}))
            .rejects.toMatchObject({ name: 'AuthError', reason: 'state-mismatch' });
    });

    it('rejects a return when no sign-in was started', async () => {
        await expect(signIn(api, { code: 'abc', state: 's1' }, null, () => {}))
            .rejects.toMatchObject({ reason: 'not-started' });
    });

    it('rejects an error return from Auth', async () => {
        await expect(signIn(api, { error: 'access_denied', state: 's1' }, { state: 's1', returnTo: '#/' }, () => {}))
            .rejects.toMatchObject({ reason: 'rejected', message: 'access_denied' });
    });

    it('maps a failing callback or session route to a rejected sign-in', async () => {
        const failing = { ...api, openSession: async () => {
            throw Object.assign(new Error('Invalid'), { status: 401, code: 'invalid-passcode' });
        } };
        const error = await signIn(failing, { code: 'abc', state: 's1' }, { state: 's1', returnTo: '#/' }, () => {}).catch(caught => caught);
        expect(error).toBeInstanceOf(AuthError);
        expect(error.reason).toBe('rejected');
    });

    it('maps a lost connection to a network sign-in failure', async () => {
        const failing = { ...api, completeSignIn: async () => {
            throw Object.assign(new Error('offline'), { status: 0, code: 'network' });
        } };
        await expect(signIn(failing, { code: 'abc', state: 's1' }, { state: 's1', returnTo: '#/' }, () => {}))
            .rejects.toMatchObject({ reason: 'network' });
    });
});

describe('reviewSignIn', () => {
    const USER = { id: 1, name: 'Review User', realms: ['owner', 'admin'] };

    /**
     * Build the page, the fetch, the storage, and the API of a review boot.
     * @param {{meta?: boolean, answer?: Response | Error, user?: object | Error, stored?: object, startId?: string}} [options] the setup
     * @returns {object} the options of reviewSignIn with the stubs to inspect
     */
    function setup({ meta = true, answer, user = USER, stored, startId } = {}) {
        const storage = memoryStorage();
        const session = createSessionStore(storage);
        if (stored) {
            session.save(stored);
        }
        if (startId) {
            storage.setItem(REVIEW_START_KEY, startId);
        }
        const doc = { querySelector: selector => (meta && selector === 'meta[name="hiscores-review"][content="on"]' ? {} : null) };
        const fetchImpl = vi.fn(async (_url, options) => {
            if (answer instanceof Error) {
                throw answer;
            }
            return answer ?? new Response(JSON.stringify(options?.method === 'POST'
                ? { token: 'review-token', 'start-id': 'start-1' } : { 'start-id': 'start-1' }), { status: 200 });
        });
        const api = { getUser: vi.fn(async () => {
            if (user instanceof Error) {
                throw user;
            }
            return user;
        }) };
        const tokens = [];
        return { document: doc, fetch: fetchImpl, storage, session, api, useToken: value => tokens.push(value), tokens };
    }

    it('does nothing without the review meta tag', async () => {
        const options = setup({ meta: false });

        await expect(reviewSignIn(options)).resolves.toBeNull();

        expect(options.fetch).not.toHaveBeenCalled();
    });

    it('signs the reviewer in with the review token and remembers the start', async () => {
        const options = setup();

        const signedIn = await reviewSignIn(options);

        expect(options.fetch).toHaveBeenCalledWith('/__review/session', { cache: 'no-store' });
        expect(options.fetch).toHaveBeenCalledWith('/__review/session', { method: 'POST', cache: 'no-store' });
        expect(options.tokens).toEqual(['review-token']);
        expect(options.api.getUser).toHaveBeenCalledWith('me');
        expect(signedIn).toEqual({ token: 'review-token', expiry: null, user: USER });
        expect(options.storage.getItem(REVIEW_START_KEY)).toBe('start-1');
    });

    it('replaces a stored session that has another token', async () => {
        const options = setup({ stored: { token: 'old-token', expiry: null, user: { id: 9 } } });

        const signedIn = await reviewSignIn(options);

        expect(signedIn?.token).toBe('review-token');
    });

    it('signs in only once per start, so a Sign out stays signed out', async () => {
        const options = setup({ startId: 'start-1' });

        await expect(reviewSignIn(options)).resolves.toBeNull();

        expect(options.api.getUser).not.toHaveBeenCalled();
        expect(options.fetch).toHaveBeenCalledTimes(1);
        expect(options.tokens).toEqual([]);
    });

    it('signs in again once the start changes', async () => {
        const options = setup({ startId: 'start-0' });

        await expect(reviewSignIn(options)).resolves.not.toBeNull();

        expect(options.storage.getItem(REVIEW_START_KEY)).toBe('start-1');
    });

    it('does nothing when the review path answers 404', async () => {
        const options = setup({ answer: new Response('Not found', { status: 404 }) });

        await expect(reviewSignIn(options)).resolves.toBeNull();

        expect(options.api.getUser).not.toHaveBeenCalled();
        expect(options.storage.getItem(REVIEW_START_KEY)).toBeNull();
    });

    it('does nothing when the review path fails or answers no token', async () => {
        for (const answer of [new TypeError('offline'), new Response('{}', { status: 200 }), new Response('<html>', { status: 200 })]) {
            const options = setup({ answer });

            await expect(reviewSignIn(options)).resolves.toBeNull();

            expect(options.tokens).toEqual([]);
        }
    });

    it('restores the previous token and forgets the start when the user cannot be loaded', async () => {
        const options = setup({ stored: { token: 'old-token', expiry: null, user: { id: 9 } }, user: new Error('401') });

        await expect(reviewSignIn(options)).resolves.toBeNull();

        expect(options.tokens).toEqual(['review-token', 'old-token']);
        expect(options.storage.getItem(REVIEW_START_KEY)).toBeNull();
    });
});
