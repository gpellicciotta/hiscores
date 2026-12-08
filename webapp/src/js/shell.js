/* The shell around the views: the top bar actions (Sign in or the account menu) and the session-expired banner. */

import { attachAccountMenu } from '../vendor/design/js/account-menu.js';
import { button, h } from '../vendor/design/js/dom-builders.js';
import { createIcon, setSpriteUrl } from '../vendor/design/js/icon.js';

setSpriteUrl('vendor/design/looks/bright/icons.svg');

/** The name to show for a user: the name, or the email when the name is blank. */
export function displayName(user) {
    return user?.name?.trim() || user?.email || '';
}

/**
 * Create the shell controller.
 * @param {Document} doc the page
 * @param {object} handlers the actions the shell triggers
 * @param {() => void} handlers.onSignIn the Sign in button
 * @param {() => void} handlers.onSignOut the Sign out menu item
 * @returns {{render: (state: {user: object | null, expired: boolean}) => void}} the controller
 */
export function createShell(doc, { onSignIn, onSignOut }) {
    const actions = doc.querySelector('[data-top-actions]');
    const banners = doc.querySelector('[data-banners]');
    let menu = null;
    let expiredBanner = null;

    /**
     * Build the account menu of a signed-in user.
     * @param {object} user the user
     * @returns {HTMLElement} the menu root
     */
    function accountMenu(user) {
        const panel = h('div', { class: 'menu account-menu__panel', id: 'account-menu', popover: 'auto' },
            h('p', { class: 'account-menu__name', id: 'account-menu-name', 'data-account-menu-name': '' }),
            h('a', { class: 'menu__item', role: 'menuitem', href: '#/settings' }, createIcon(doc, 'settings'), 'Settings'),
            h('button', { class: 'menu__item', role: 'menuitem', type: 'button', 'data-action': 'sign-out' }, createIcon(doc, 'back'), 'Sign out'));
        const root = h('div', { class: 'account-menu' },
            h('button', { class: 'account-menu__button', type: 'button', 'aria-haspopup': 'menu', 'aria-expanded': 'false', 'aria-controls': 'account-menu' }),
            panel);
        menu = attachAccountMenu(root, {
            account: { name: displayName(user) },
            onSelect: item => {
                if (item.dataset.action === 'sign-out') {
                    onSignOut();
                }
            }
        });
        return root;
    }

    /**
     * Show the shell for a state.
     * @param {{user: object | null, expired: boolean}} state who is signed in, and whether a session just expired
     */
    function render({ user, expired }) {
        menu?.destroy();
        menu = null;
        actions.replaceChildren(user ? accountMenu(user) : button('Sign in', onSignIn, { kind: 'primary', 'data-action': 'sign-in' }));
        expiredBanner?.remove();
        expiredBanner = null;
        if (expired && !user) {
            expiredBanner = h('div', { class: 'banner banner--danger', role: 'alert', 'data-session-expired': '' },
                createIcon(doc, 'alert'),
                h('p', { class: 'banner__text' }, 'Your session has expired. Sign in again to continue.'),
                button('Sign in', onSignIn, { kind: 'quiet' }));
            banners.prepend(expiredBanner);
        }
    }

    return { render };
}
