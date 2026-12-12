/* App entry point: wires the shell, the router, the API client, and the sign-in flow. */

import { attachAutoRefresh } from '../vendor/design/js/auto-refresh.js';
import { createLiveRegion } from '../vendor/design/js/live-region.js';
import { watchWorkerUpdates } from '../vendor/design/js/sw-update.js';
import { createToast } from '../vendor/design/js/toast.js';
import { createApiClient } from './api.js';
import { CALLBACK_ROUTE, createPendingSignIn, createSessionStore, randomState, reviewSignIn, signIn, signInUrl } from './auth.js';
import { fetchUnreadCount } from './notifications.js';
import { matchRoute, parseHash } from './router.js';
import { createShell } from './shell.js';
import { createViewMenu } from './view-actions.js';
import { showAccount } from './views/account.js';
import { showAuthCallback } from './views/auth-callback.js';
import { showSignedInScore, showTokenScore } from './views/add-score.js';
import { showEditGame, showNewGame } from './views/game-editor.js';
import { showHelp } from './views/help.js';
import { showDashboard } from './views/dashboard.js';
import { showInbox } from './views/inbox.js';
import { showLeaderboard } from './views/leaderboard.js';
import { showMyGames } from './views/my-games.js';
import { showMyScores } from './views/my-scores.js';
import { showNotFound } from './views/not-found.js';
import { showRecycleBin } from './views/recycle-bin.js';
import { showTokenManager } from './views/token-manager.js';

/** Prefix of the app's stored preferences, which keeps them apart from other apps on the same origin. */
export const APP_NAME = 'hiscores';

/** How often the inbox bell checks for unread notifications while the page is visible. */
const NOTIFICATION_POLL_MS = 60_000;

/** The screens, in matching order. */
const ROUTES = [
    { pattern: '/', show: showDashboard },
    // `new` is listed before the `{{game-id}}` routes, which would match it.
    { pattern: '/games/new', show: showNewGame },
    { pattern: '/games/{{game-id}}/edit', show: showEditGame },
    { pattern: '/games/{{game-id}}/add-score', show: showSignedInScore },
    { pattern: '/games/{{game-id}}/tokens', show: showTokenManager },
    // A sharing link opens the score form; without a token the same address shows the leaderboard.
    { pattern: '/games/{{game-id}}', show: context => (context.query.get('token') ? showTokenScore(context) : showLeaderboard(context)) },
    { pattern: '/my-games', show: showMyGames },
    { pattern: '/my-scores', show: showMyScores },
    { pattern: '/account', show: showAccount },
    // Visitors reach Settings from their menu; it shows the Account view until that view becomes Settings.
    { pattern: '/settings', show: showAccount },
    { pattern: '/bin', show: showRecycleBin },
    { pattern: '/inbox', show: showInbox },
    { pattern: '/help', show: showHelp },
    { pattern: '/auth-callback', show: showAuthCallback }
];

/**
 * Wire the toasts, shell, router, and sign-in flow of the page.
 * @param {Document} doc the page
 * @param {{fetch?: typeof fetch}} [options] the fetch function, replaceable in tests
 * @returns {{toaster: {show: Function}, app: object}} the shared toaster and the app services
 */
export function initApp(doc, { fetch: fetchImpl } = {}) {
    const win = doc.defaultView;
    const toaster = createToast({
        document: doc,
        region: doc.querySelector('.app__overlays > .toast-region'),
        liveRegion: createLiveRegion({ document: doc })
    });
    const session = createSessionStore(win.localStorage);
    const pending = createPendingSignIn(win.sessionStorage);
    let token = session.token();
    let expired = false;
    const api = createApiClient({
        fetch: fetchImpl ? fetchImpl : win.fetch.bind(win),
        getToken: () => token,
        onUnauthorized: () => {
            expireSession();
        }
    });
    const root = doc.querySelector('[data-view]');
    const shell = createShell(doc, {
        onSignIn: () => app.startSignIn(win.location.hash || '#/')
    });
    let leave = null;
    let viewMenus = [];
    let notificationPoller = null;
    let notificationSequence = 0;
    let gamesSequence = 0;

    /** Ask the server for the games the user owns and list them in the side bar; a failure keeps the last list. */
    async function refreshOwnedGames() {
        const mine = ++gamesSequence;
        if (!token) {
            shell.setOwnedGames([]);
            return;
        }
        try {
            const games = await api.listGames({ 'owner-id': 'me' });
            if (mine === gamesSequence && token) {
                shell.setOwnedGames(games);
            }
        }
        catch {
            // Keep the last known games until the next route change.
        }
    }

    /** Ask the server for the unread notification count and update the bell badge. */
    async function refreshUnreadCount() {
        if (!token) {
            return;
        }
        const mine = ++notificationSequence;
        try {
            const unread = await fetchUnreadCount(api);
            if (mine === notificationSequence && token) {
                shell.setUnreadCount(unread);
            }
        }
        catch {
            // Keep the last known unread count until the next poll or visit.
        }
    }

    /** Poll the unread count every minute while signed in and visible; stop when signed out. */
    function syncNotificationPolling() {
        if (token) {
            if (!notificationPoller) {
                notificationPoller = attachAutoRefresh({
                    document: doc,
                    interval: NOTIFICATION_POLL_MS,
                    longAbsence: NOTIFICATION_POLL_MS,
                    onPoll: refreshUnreadCount,
                    onReturn: ({ long }) => {
                        if (long) {
                            refreshUnreadCount();
                        }
                    }
                });
            }
        }
        else {
            notificationSequence += 1;
            notificationPoller?.destroy();
            notificationPoller = null;
            shell.setUnreadCount(0);
        }
    }

    const app = {
        api,
        isSignedIn: () => token !== null,
        /** @returns {object | null} the signed-in user, or null */
        user: () => (token ? session.load()?.user ?? null : null),
        /**
         * Send the browser to Auth; it returns to the callback route, which resumes at `returnTo`.
         * @param {string} returnTo the route to show after the sign-in
         */
        startSignIn(returnTo) {
            const state = randomState();
            pending.save({ state, returnTo: returnTo.startsWith(CALLBACK_ROUTE) ? '#/' : returnTo });
            win.location.assign(signInUrl(`${win.location.origin}${win.location.pathname}${CALLBACK_ROUTE}`, { state }));
        },
        /**
         * Finish a sign-in that Auth returned, keep the session, and move to the route the user came from.
         * @param {{code: string, state: string | null} | {error: string, state: string | null}} returned what Auth sent back
         * @returns {Promise<void>} resolves once the user is signed in
         * @throws {import('./auth.js').AuthError} when the sign-in fails
         */
        async finishSignIn(returned) {
            const result = await signIn(api, returned, pending.take(), value => {
                token = value;
            }).catch(error => {
                token = session.token();
                throw error;
            });
            session.save(result.session);
            expired = false;
            renderShell();
            syncNotificationPolling();
            refreshUnreadCount();
            refreshOwnedGames();
            win.location.replace(result.returnTo.startsWith('#/') ? result.returnTo : '#/');
        },
        /**
         * Keep the account the server returned in the session and refresh the account menu.
         * @param {object} user the account
         */
        updateUser(user) {
            const saved = session.load();
            if (saved && token) {
                session.save({ ...saved, user: { ...saved.user, ...user } });
                renderShell();
            }
        },
        /**
         * Update the unread badge on the bell directly, such as after reading or discarding in the inbox.
         * @param {number} count the unread count
         */
        setUnreadCount(count) {
            notificationSequence += 1;
            shell.setUnreadCount(count);
        },
        /** Refresh the unread badge from the server. */
        refreshUnreadCount,
        /** End the session on the server, forget it here, and show the dashboard. */
        async signOut() {
            const revoke = api.signOut().catch(() => {});
            token = null;
            session.clear();
            expired = false;
            syncNotificationPolling();
            renderShell();
            refreshOwnedGames();
            win.location.hash = '#/';
            await revoke;
            toaster.show('You are signed out.');
        }
    };

    /** Forget a session the server no longer accepts and tell the user. */
    function expireSession() {
        token = null;
        session.clear();
        expired = true;
        syncNotificationPolling();
        renderShell();
        refreshOwnedGames();
        if (parseHash(win.location.hash).path !== '/auth-callback') {
            route();
        }
    }

    /** In a local review instance, sign the reviewer in and show the current route signed in. */
    async function signInReviewer() {
        const reviewed = await reviewSignIn({
            document: doc,
            fetch: fetchImpl ? fetchImpl : win.fetch.bind(win),
            storage: win.localStorage,
            session,
            api,
            useToken: value => {
                token = value;
            }
        });
        if (reviewed) {
            session.save(reviewed);
            expired = false;
            renderShell();
            syncNotificationPolling();
            refreshUnreadCount();
            route();
        }
    }

    /** Show the shell for the current session. */
    function renderShell() {
        shell.render({ user: app.user(), expired });
    }

    /** Show the screen of the current route. */
    function route() {
        leave?.();
        leave = null;
        for (const menu of viewMenus) {
            menu.destroy();
        }
        viewMenus = [];
        const { path, query } = parseHash(win.location.hash);
        const match = matchRoute(ROUTES, path);
        const show = match?.route.show ?? showNotFound;
        shell.setCurrent(path);
        // A route change follows creating, renaming, or deleting a game, so the side bar refreshes the owned games.
        if (token && path !== '/auth-callback') {
            refreshOwnedGames();
        }
        /**
         * Put a three-dot menu for the shown view in the top bar; it leaves with the view.
         * @param {{label: string, items: Array<object>}} options the menu, as for createViewMenu
         * @returns {{setLabel: (label: string) => void, destroy: () => void}} the menu controller
         */
        const viewActions = options => {
            const menu = createViewMenu(doc, shell.viewActionsSlot, options);
            viewMenus.push(menu);
            return menu;
        };
        const result = show({ root, params: match?.params ?? {}, query, api, app, win, toaster, appName: APP_NAME, viewActions });
        leave = typeof result === 'function' ? result : null;
    }

    const offline = doc.querySelector('[data-offline-banner]');
    if (offline) {
        const update = () => {
            offline.hidden = win.navigator.onLine;
        };
        win.addEventListener('online', update);
        win.addEventListener('offline', update);
        update();
    }
    win.addEventListener('hashchange', route);
    renderShell();
    syncNotificationPolling();
    refreshUnreadCount();
    route();
    signInReviewer();
    return { toaster, app };
}

if (typeof document !== 'undefined') {
    const { toaster } = initApp(document);
    watchWorkerUpdates({ script: 'service-worker.js', toaster }).catch(error => {
        toaster.show(`Offline use is unavailable: ${error.message}`);
    });
}
