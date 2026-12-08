/* The shell around the views: the top bar actions (Sign in, or the inbox bell and user menu), main navigation, and session-expired banner. */

import { attachAccountMenu } from '../vendor/design/js/account-menu.js';
import { button, h } from '../vendor/design/js/dom-builders.js';
import { createIcon, setSpriteUrl } from '../vendor/design/js/icon.js';

setSpriteUrl('vendor/design/looks/bright/icons.svg');

/** The name to show for a user: the name, or the email when the name is blank. */
export function displayName(user) {
    return user?.name?.trim() || user?.email || '';
}

/**
 * Tell whether a user holds the administrator role.
 * @param {object | null | undefined} user the user
 * @returns {boolean} true when `realms` contains `admin`
 */
export function isAdmin(user) {
    return Boolean(user?.realms?.includes('admin'));
}

/** The main navigation of a signed-in user: label, glyph, route, and path matcher. */
const NAV = [
    { label: 'Games', icon: 'lists', href: '#/', matches: path => path === '/' || path.startsWith('/games') },
    { label: 'My games', icon: 'tasks', href: '#/my-games', matches: path => path === '/my-games' },
    { label: 'My scores', icon: 'status-completed', href: '#/my-scores', matches: path => path === '/my-scores' }
];

const ADMIN_CONSOLE = { label: 'Admin Console', icon: 'settings', href: '/admin/' };

/**
 * Build the entries of the user menu for a visitor, plain user, or administrator.
 * @param {object | null | undefined} user the signed-in user, or null
 * @returns {Array<{label: string, icon: string, href: string}>} menu entries in display order, Help last
 */
export function menuEntries(user) {
    if (!user) {
        return [];
    }
    return [
        { label: 'Account', icon: 'user', href: '#/account' },
        { label: 'Recycle bin', icon: 'bin', href: '#/bin' },
        ...(isAdmin(user) ? [ADMIN_CONSOLE] : []),
        { label: 'Help', icon: 'help', href: '#/help' }
    ];
}

/**
 * Build the sidebar navigation entries for a visitor, plain user, or administrator.
 * @param {object | null | undefined} user the signed-in user, or null
 * @returns {{main: Array<{label: string, icon: string, href: string}>, end: Array<{label: string, icon: string, href: string}>}} main and end lists
 */
export function sidebarEntries(user) {
    if (!user) {
        return { main: [], end: [] };
    }
    return {
        main: NAV.map(({ label, icon, href }) => ({ label, icon, href })),
        end: isAdmin(user) ? [ADMIN_CONSOLE] : []
    };
}

/**
 * Normalize an unread notification count to a non-negative integer.
 * @param {unknown} unread the raw count
 * @returns {number} the integer count, zero or greater
 */
function normalizeCount(unread) {
    const value = Number(unread);
    return Number.isFinite(value) && value > 0 ? Math.floor(value) : 0;
}

/**
 * Build the accessible name of the notification bell.
 * @param {unknown} unread the number of unread notifications
 * @returns {string} `Inbox` or `Inbox, N unread`
 */
export function bellLabel(unread) {
    const count = normalizeCount(unread);
    return count > 0 ? `Inbox, ${count} unread` : 'Inbox';
}

/**
 * Create the shell controller.
 * @param {Document} doc the page
 * @param {object} handlers the actions the shell triggers
 * @param {() => void} handlers.onSignIn the Sign in button
 * @returns {{render: (state: {user: object | null, expired: boolean}) => void, setCurrent: (path: string) => void, setUnreadCount: (count: number) => void}} the controller
 */
export function createShell(doc, { onSignIn }) {
    const actions = doc.querySelector('[data-top-actions]');
    const banners = doc.querySelector('[data-banners]');
    let menu = null;
    let bell = null;
    let expiredBanner = null;
    let navs = [];
    let currentPath = '/';
    let unreadCount = 0;

    /**
     * Build one main navigation: the sidebar of wide screens or the bottom bar of narrow ones.
     * @param {'app__sidebar' | 'app__bottom-nav'} className the class of the navigation
     * @param {{main: Array<{label: string, icon: string, href: string}>, end: Array<{label: string, icon: string, href: string}>}} entries the entries
     * @returns {HTMLElement} the navigation
     */
    function mainNav(className, entries) {
        const list = (items, extraClass = '') => h('ul', { class: `app__nav-list${extraClass ? ` ${extraClass}` : ''}` },
            items.map(item => h('li', {}, h('a', { class: 'app__nav-item', href: item.href, 'data-nav': item.label }, createIcon(doc, item.icon), item.label))));
        return h('nav', { class: className, 'aria-label': 'Main' },
            list(entries.main),
            className === 'app__sidebar' && entries.end.length > 0 ? list(entries.end, 'app__nav-list--end') : null);
    }

    /** Show the main navigation for a signed-in user and remove it otherwise. */
    function renderNav(user) {
        for (const nav of navs) {
            nav.remove();
        }
        navs = [];
        const entries = sidebarEntries(user);
        if (entries.main.length > 0) {
            navs = [mainNav('app__sidebar', entries), mainNav('app__bottom-nav', entries)];
            doc.querySelector('.app__top-bar').after(navs[0]);
            doc.querySelector('#main').after(navs[1]);
            setCurrent(currentPath);
        }
    }

    /**
     * Mark the navigation entry, bell, or menu item of the shown route as current.
     * @param {string} path the path of the route
     */
    function setCurrent(path) {
        currentPath = path;
        for (const link of navs.flatMap(nav => [...nav.querySelectorAll('[data-nav]')])) {
            const item = NAV.find(entry => entry.label === link.dataset.nav);
            if (item?.matches(path)) {
                link.setAttribute('aria-current', 'page');
            }
            else {
                link.removeAttribute('aria-current');
            }
        }
        if (bell) {
            if (path === '/inbox') {
                bell.setAttribute('aria-current', 'page');
            }
            else {
                bell.removeAttribute('aria-current');
            }
        }
        menu?.setRoute(`#${path}`);
    }

    /**
     * Update the unread count shown on the inbox bell without rebuilding the top bar.
     * @param {number} count the unread count
     */
    function setUnreadCount(count) {
        unreadCount = normalizeCount(count);
        if (!bell) {
            return;
        }
        bell.setAttribute('aria-label', bellLabel(unreadCount));
        const badge = bell.querySelector('[data-notifications-count]');
        if (unreadCount > 0) {
            if (badge) {
                badge.textContent = String(unreadCount);
            }
            else {
                bell.append(h('span', { class: 'badge badge--count app__notifications-count', 'aria-hidden': 'true', 'data-notifications-count': '' }, String(unreadCount)));
            }
        }
        else {
            badge?.remove();
        }
    }

    /**
     * Build the inbox bell link for a signed-in user.
     * @returns {HTMLElement} the bell link
     */
    function notificationsBell() {
        const link = h('a', {
            class: 'icon-button app__notifications-button',
            href: '#/inbox',
            'aria-label': bellLabel(unreadCount),
            'data-notifications-button': ''
        }, createIcon(doc, 'bell'));
        if (unreadCount > 0) {
            link.append(h('span', { class: 'badge badge--count app__notifications-count', 'aria-hidden': 'true', 'data-notifications-count': '' }, String(unreadCount)));
        }
        if (currentPath === '/inbox') {
            link.setAttribute('aria-current', 'page');
        }
        return link;
    }

    /**
     * Build the account menu of a signed-in user.
     * @param {object} user the user
     * @returns {HTMLElement} the menu root
     */
    function accountMenu(user) {
        const panel = h('div', { class: 'menu account-menu__panel', id: 'account-menu', popover: 'auto' },
            h('p', { class: 'account-menu__name', id: 'account-menu-name', 'data-account-menu-name': '' }),
            menuEntries(user).map(entry => h('a', { class: 'menu__item', role: 'menuitem', href: entry.href }, createIcon(doc, entry.icon), entry.label)));
        const root = h('div', { class: 'account-menu' },
            h('button', { class: 'account-menu__button', type: 'button', 'aria-haspopup': 'menu', 'aria-expanded': 'false', 'aria-controls': 'account-menu' }),
            panel);
        menu = attachAccountMenu(root, {
            account: { name: displayName(user) },
            route: `#${currentPath}`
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
        bell = null;
        if (!user) {
            unreadCount = 0;
        }
        renderNav(user);
        if (user) {
            bell = notificationsBell();
            actions.replaceChildren(bell, accountMenu(user));
        }
        else {
            actions.replaceChildren(button('Sign in', onSignIn, { kind: 'primary', 'data-action': 'sign-in' }));
        }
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

    return { render, setCurrent, setUnreadCount };
}
