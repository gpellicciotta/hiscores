/**
 * Sign-in with Auth: the redirect, the return, and the session kept in the browser.
 *
 * Flow (docs/specs/rest-api-spec.md, Authentication and Sessions):
 * 1. `signInUrl` sends the browser to Auth with a random `app-state`; `createPendingSignIn` remembers it and the route to come back to.
 * 2. Auth returns the browser to `#/auth-callback?authorization-code=...&state=...`; `readReturn` reads that.
 * 3. `signIn` rejects a `state` that differs from the one sent (login CSRF), trades the code for a one-time passcode and
 *    the passcode for a Bearer session token, and fetches the signed-in user.
 * 4. `createSessionStore` keeps the session in `localStorage` until it expires or the user signs out.
 */

export const AUTH_URL = 'https://auth.pellicciotta.com';
/** The relying-party registration name of Hiscores on Auth. */
export const APP_NAME = 'hiscores';
/** The route Auth returns the browser to. */
export const CALLBACK_ROUTE = '#/auth-callback';

const SESSION_KEY = 'hiscores.session';
const PENDING_KEY = 'hiscores.sign-in';

/** A sign-in that did not finish, with its reason: `rejected`, `network`, `not-started`, or `state-mismatch`. */
export class AuthError extends Error {
    /**
     * Create the error.
     * @param {string} reason the reason
     * @param {string} [message] the details, for the console
     */
    constructor(reason, message = reason) {
        super(message);
        this.name = 'AuthError';
        this.reason = reason;
    }
}

/**
 * Build the Auth sign-in URL.
 * @param {string} returnUrl where Auth sends the browser back to
 * @param {{authUrl?: string, state?: string}} [options] the Auth origin and the state Auth returns
 * @returns {string} the URL
 */
export function signInUrl(returnUrl, { authUrl = AUTH_URL, state } = {}) {
    const params = new URLSearchParams({ 'app-name': APP_NAME, 'app-redirect-url': returnUrl });
    if (state) {
        params.set('app-state', state);
    }
    return `${authUrl}/sign-in?${params}`;
}

/**
 * Create a random state: 16 random bytes as 22 base64url characters.
 * @returns {string} the state
 */
export function randomState() {
    const bytes = globalThis.crypto.getRandomValues(new Uint8Array(16));
    return btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
}

/**
 * Read what Auth appended to the callback route.
 * @param {string} hash the location hash
 * @returns {{code: string, state: string | null} | {error: string, state: string | null} | null} the code or the error with the returned state, or null when the hash is no return
 */
export function readReturn(hash) {
    if (!hash.startsWith(`${CALLBACK_ROUTE}?`)) {
        return null;
    }
    const params = new URLSearchParams(hash.slice(hash.indexOf('?') + 1));
    const state = params.get('state');
    const code = params.get('authorization-code');
    if (code) {
        return { code, state };
    }
    return { error: params.get('error') ?? 'missing-code', state };
}

/**
 * Parse JSON from storage, tolerating missing or damaged data.
 * @param {Storage} storage the storage
 * @param {string} key the key
 * @returns {any} the value, or null
 */
function readJson(storage, key) {
    try {
        return JSON.parse(storage.getItem(key));
    }
    catch {
        return null;
    }
}

/**
 * Keep the state and the route of a sign-in under way, across the trip to Auth.
 * @param {Storage} storage the storage, `sessionStorage` in the page, so each tab has its own
 * @returns {{save: (pending: {state: string, returnTo: string}) => void, take: () => {state: string, returnTo: string} | null}} the store
 */
export function createPendingSignIn(storage) {
    return {
        save: pending => storage.setItem(PENDING_KEY, JSON.stringify(pending)),
        take: () => {
            const pending = readJson(storage, PENDING_KEY);
            storage.removeItem(PENDING_KEY);
            return typeof pending?.state === 'string' ? pending : null;
        }
    };
}

/**
 * Keep the session in a storage.
 * @param {Storage} storage the storage, `localStorage` in the page
 * @param {() => number} [now] the clock in milliseconds, replaceable in tests
 * @returns {{load: () => object | null, save: (session: object) => void, clear: () => void, token: () => string | null, isAdmin: () => boolean}} the store
 */
export function createSessionStore(storage, now = () => Date.now()) {
    const load = () => {
        const session = readJson(storage, SESSION_KEY);
        if (typeof session?.token !== 'string' || !session.user) {
            return null;
        }
        if (session.expiry && Date.parse(session.expiry) <= now()) {
            storage.removeItem(SESSION_KEY);
            return null;
        }
        return session;
    };
    return {
        load,
        save: session => storage.setItem(SESSION_KEY, JSON.stringify(session)),
        clear: () => storage.removeItem(SESSION_KEY),
        token: () => load()?.token ?? null,
        isAdmin: () => load()?.user.realms?.includes('admin') ?? false
    };
}

/**
 * Finish a sign-in: check the state, trade the code for a session, and fetch the user.
 * @param {Record<string, Function>} api the API client
 * @param {{code: string, state: string | null} | {error: string, state: string | null}} returned what `readReturn` found
 * @param {{state: string, returnTo: string} | null} pending what the sign-in remembered, or null when none was started in this tab
 * @param {(token: string) => void} useToken receives the new session token before the user is fetched, so the client can send it
 * @returns {Promise<{session: {token: string, expiry: string | null, user: object}, returnTo: string}>} the session and the route to show next
 * @throws {AuthError} when the sign-in cannot finish
 */
export async function signIn(api, returned, pending, useToken) {
    if (!pending) {
        throw new AuthError('not-started');
    }
    if (returned.state !== pending.state) {
        throw new AuthError('state-mismatch');
    }
    if ('error' in returned) {
        throw new AuthError('rejected', returned.error);
    }
    try {
        const { email, 'one-time-passcode': passcode } = await api.completeSignIn(returned.code);
        const opened = await api.openSession(email, passcode);
        const token = opened['bearer-token'];
        useToken(token);
        const user = await api.getUser('me');
        return { session: { token, expiry: opened['expiration-time'] ?? null, user }, returnTo: pending.returnTo };
    }
    catch (error) {
        throw new AuthError(error?.code === 'network' ? 'network' : 'rejected', error?.message);
    }
}
