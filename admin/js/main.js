/* Admin Console entry point: wires the console frame, the API client, and the Auth sign-in flow shared with the web app. */

import { createAdminConsole } from '../vendor/design/js/admin-console.js';
import { setSpriteUrl } from '../vendor/design/js/icon.js';
// The web app is served at the site root, so its sign-in and API modules are shared instead of copied.
import { createApiClient } from '/js/api.js';
import { CALLBACK_ROUTE, createPendingSignIn, createSessionStore, randomState, readReturn, signIn, signInUrl } from '/js/auth.js';
import { createScreens } from './screens.js';

/** Name and version this console reports in `Client-Version`; keep the version equal to the one in package.json. */
export const CLIENT_NAME = 'hiscores.admin';
export const CLIENT_VERSION = '0.1.2';
export const TITLE = 'Hiscores Admin';
export const SPRITE = '/admin/vendor/design/looks/neutral/icons.svg';

const SIGN_IN_FAILURES = {
    'state-mismatch': 'The sign-in did not start in this browser tab. Sign in again to get a new one.',
    'not-started': 'No sign-in is under way in this browser tab. Sign in again to get a new one.',
    network: 'The server cannot be reached. Check your connection and sign in again.',
    rejected: 'The sign-in code expired or was already used. Sign in again to get a new one.'
};

/**
 * Build the console in a page: the frame with its checks, the session, and the sign-in and sign-out actions.
 * @param {Document} doc the page
 * @param {{fetch?: typeof fetch, root?: HTMLElement}} [options] the fetch function, replaceable in tests, and the host of the console
 * @returns {{frame: object, api: Record<string, Function>, started: Promise<boolean>}} the frame, the API client, and the result of its start
 */
export function initAdmin(doc, { fetch: fetchImpl, root = doc.getElementById('admin-root') } = {}) {
    const win = doc.defaultView;
    setSpriteUrl(SPRITE);
    const session = createSessionStore(win.localStorage);
    const pending = createPendingSignIn(win.sessionStorage);
    let token = session.token();
    let frame = null;
    const api = createApiClient({
        fetch: fetchImpl ?? win.fetch.bind(win),
        clientName: CLIENT_NAME,
        clientVersion: CLIENT_VERSION,
        getToken: () => token,
        onUnauthorized: () => {
            token = null;
            session.clear();
            frame.showSignedOut('Your session ended. Sign in again.');
        }
    });

    /**
     * Send the browser to Auth; it returns to this page's callback route, which resumes at `returnTo`.
     * @param {string} returnTo the route to show after the sign-in
     */
    function startSignIn(returnTo) {
        const state = randomState();
        pending.save({ state, returnTo });
        win.location.assign(signInUrl(`${win.location.origin}${win.location.pathname}${CALLBACK_ROUTE}`, { state }));
    }

    /**
     * Finish a sign-in that Auth returned, before the console checks the session.
     * @returns {Promise<boolean>} false when the sign-in failed and the console shows why
     */
    async function finishSignIn() {
        const returned = readReturn(win.location.hash);
        if (!returned) {
            return true;
        }
        // The code works once: take it out of the address and the history so a reload or a bookmark cannot replay it.
        win.history.replaceState(null, '', `${win.location.pathname}${win.location.search}#/`);
        try {
            const result = await signIn(api, returned, pending.take(), value => {
                token = value;
            });
            session.save(result.session);
            const next = result.returnTo.startsWith('#/') && !result.returnTo.startsWith(CALLBACK_ROUTE) ? result.returnTo : '#/';
            win.history.replaceState(null, '', `${win.location.pathname}${win.location.search}${next}`);
            return true;
        }
        catch (error) {
            token = session.token();
            frame.showSignedOut(SIGN_IN_FAILURES[error.reason] ?? SIGN_IN_FAILURES.rejected, { failure: true });
            return false;
        }
    }

    frame = createAdminConsole(root, {
        document: doc,
        window: win,
        title: TITLE,
        defaultScreen: 'overview',
        screens: createScreens({ api }),
        backLink: { href: '/', label: 'Back to Hiscores' },
        accountMenu: { manageHref: '/', manageLabel: 'Hiscores', manageIcon: 'back' },
        requiredRealm: 'admin',
        labels: {
            signIn: 'Sign in',
            signOut: 'Sign out',
            signedOutPrompt: () => 'Sign in with an administrator account to use the Admin Console.',
            forbiddenMessage: (appTitle, account) => `${account?.name ?? 'This account'} does not have the admin role, so the Admin Console is not available.`
        },
        beforeStart: finishSignIn,
        checkSession: async () => session.load(),
        checkAccount: async current => current.user,
        onSignIn: () => startSignIn(win.location.hash.startsWith(CALLBACK_ROUTE) ? '#/' : win.location.hash || '#/'),
        onSignOut: async () => {
            const revoke = api.signOut().catch(() => {});
            token = null;
            session.clear();
            await revoke;
        }
    });
    return { frame, api, started: frame.start() };
}

if (typeof document !== 'undefined') {
    initAdmin(document);
}
