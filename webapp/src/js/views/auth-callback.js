/* Sign-in callback (`#/auth-callback`): trades the code Auth returned for a session. */

import { button, h } from '../../vendor/design/js/dom-builders.js';
import { createIcon } from '../../vendor/design/js/icon.js';
import { readReturn } from '../auth.js';

const MESSAGES = {
    'state-mismatch': 'The sign-in did not start in this browser tab. Start again to get a new one.',
    'not-started': 'No sign-in is under way in this browser tab. Start again to get a new one.',
    network: 'The server cannot be reached. Check your connection and try again.',
    rejected: 'The sign-in code expired or was already used. Start again to get a new one.'
};

/**
 * Show the callback: a progress notice while the sign-in finishes, then the next route or the failure.
 * @param {{root: HTMLElement, win: Window, app: object}} context the view context
 * @returns {Promise<void>} resolves when the sign-in has finished or failed
 */
export async function showAuthCallback({ root, win, app }) {
    root.replaceChildren(h('div', { class: 'empty-state' },
        h('span', { class: 'spinner', 'aria-hidden': 'true' }),
        h('h1', { class: 'empty-state__title' }, 'Signing you in'),
        h('p', { class: 'empty-state__text', role: 'status' }, 'Checking your sign-in with Auth…')));
    const returned = readReturn(win.location.hash);
    // The code works once: take it out of the address and the history so a reload or a bookmark cannot replay it.
    win.history.replaceState(null, '', `${win.location.pathname}${win.location.search}#/auth-callback`);
    try {
        await app.finishSignIn(returned ?? { error: 'missing-code', state: null });
    }
    catch (error) {
        root.replaceChildren(h('div', { class: 'empty-state' },
            createIcon(root.ownerDocument, 'alert', { size: 'lg' }),
            h('h1', { class: 'empty-state__title' }, 'Sign-in failed'),
            h('p', { class: 'empty-state__text' }, MESSAGES[error.reason] ?? MESSAGES.rejected),
            h('div', { class: 'empty-state__actions' },
                button('Try again', () => app.startSignIn('#/'), { kind: 'primary' }),
                h('a', { class: 'button button--secondary', href: '#/' }, 'Back to games'))));
    }
}
