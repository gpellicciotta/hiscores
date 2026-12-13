/*
 * The shell around the views: the top bar, the main navigation, and the session-expired banner.
 *
 * The top bar holds the nav toggle, the brand, and its actions: the inbox bell of a signed-in user, the view actions slot
 * (view-actions.js), the close button of a utility view, Sign in for a visitor, and the user menu.
 * Escape also closes a utility view, unless a menu, popover, dialog, or text field takes the key.
 * From 64rem the toggle cycles the side bar through open, an icon rail, and hidden (app-nav.js);
 * the state and the side bar width, set with the separator on its inner edge, stay on the device.
 * The side bar lists the games the user owns under My games. Visitors see Games only, and no bottom bar.
 */

import { attachAccountMenu } from '../vendor/design/js/account-menu.js';
import { attachAppNav } from '../vendor/design/js/app-nav.js';
import { button, h } from '../vendor/design/js/dom-builders.js';
import { createIcon, setSpriteUrl } from '../vendor/design/js/icon.js';
import { attachLabelTooltips } from '../vendor/design/js/tooltip.js';
import { localGlyph } from './view-actions.js';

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
    { label: 'Games', icon: 'lists', href: '#/', matches: path => (path === '/' || path.startsWith('/games')) && !/^\/games\/(?:new|[^/]+\/edit)$/u.test(path) },
    { label: 'My games', icon: 'tasks', href: '#/my-games', matches: path => path === '/my-games' || /^\/games\/(?:new|[^/]+\/edit)$/u.test(path) },
    { label: 'My scores', icon: 'status-completed', href: '#/my-scores', matches: path => path === '/my-scores' }
];

/** Admin Console shows the shield with a check mark that Auth shows for its own Admin Console. */
const ADMIN_CONSOLE = { label: 'Admin Console', icon: 'admin', href: '/admin/' };

/**
 * Entry glyphs that come from the local sprite (view-actions.js) instead of the look.
 * Help takes the circled question mark that Todos uses, which the bright look lacks.
 */
const LOCAL_ICONS = new Set(['admin', 'help']);

/** The navigation and user menu entries of a visitor. */
const GAMES = { label: 'Games', icon: 'lists', href: '#/' };
const VISITOR_MENU = [
    { label: 'Settings', icon: 'settings', href: '#/settings' },
    { label: 'Help', icon: 'help', href: '#/help' }
];

/** Prefix of the stored preferences, which keeps them apart from other apps on the same origin. */
const PREFIX = 'hiscores';
const NAV_STATE_KEY = `${PREFIX}.nav-state`;
const SIDEBAR_WIDTH_KEY = `${PREFIX}.sidebar-width`;

/** The wide side bar states, in the order a toggle press cycles them. */
export const NAV_STATES = Object.freeze(['open', 'rail', 'hidden']);

/** The side bar width limits and default, in rem. */
export const SIDEBAR_WIDTH = Object.freeze({ min: 12, max: 24, fallback: 16 });

/** The main column never shrinks below this width in rem while the side bar widens. */
const MAIN_MIN_REM = 24;

/** The window width in rem from which the side bar is a column, and so can be resized. */
const WIDE_REM = 64;

/** Accessible name of the top bar close button of each utility view; primary views have none. */
const CLOSE_NAMES = Object.freeze({
    '/settings': 'Close Settings',
    '/account': 'Close Settings',
    '/help': 'Close Help',
    '/bin': 'Close the recycle bin',
    '/inbox': 'Close the inbox'
});

/** Paths a close button never returns to. */
const TRANSIENT_PATHS = new Set(['/auth-callback']);

/** The sharing tokens route, which closes to its game's leaderboard. */
const TOKENS_PATH = /^\/games\/([^/]+)\/tokens$/u;

/** Matches a text field, where Escape belongs to the field. */
const TEXT_ENTRY = 'textarea, select, [contenteditable]:not([contenteditable="false"]), input:not([type="checkbox"]):not([type="radio"]):not([type="button"]):not([type="submit"])';

/** Matches an open layer that Escape closes first. */
const OPEN_LAYER = 'dialog[open], [popover]:popover-open';

/**
 * Run a storage call, treating missing or blocked storage as empty.
 * @template T
 * @param {() => T} call the call
 * @param {T} fallback the result when storage fails
 * @returns {T} the result
 */
function guarded(call, fallback) {
    try {
        return call();
    }
    catch {
        return fallback;
    }
}

/**
 * Read the remembered wide side bar state.
 * @param {Storage | null | undefined} storage the device storage
 * @returns {'open' | 'rail' | 'hidden'} the stored state, or `open`
 */
export function readNavState(storage) {
    const value = guarded(() => storage?.getItem(NAV_STATE_KEY), null);
    return NAV_STATES.includes(value) ? value : 'open';
}

/**
 * Remember the wide side bar state; unknown states and blocked storage change nothing.
 * @param {Storage | null | undefined} storage the device storage
 * @param {string} state the state
 */
export function writeNavState(storage, state) {
    if (NAV_STATES.includes(state)) {
        guarded(() => storage?.setItem(NAV_STATE_KEY, state), undefined);
    }
}

/**
 * Clamp a side bar width to its limits, leaving room for the main column.
 * @param {number} rem the wanted width in rem
 * @param {number} viewportRem the window width in rem
 * @returns {number} the width in rem
 */
export function clampSidebarWidth(rem, viewportRem) {
    const { min, max } = SIDEBAR_WIDTH;
    const room = Math.max(min, Math.min(max, viewportRem - MAIN_MIN_REM));
    return Math.min(room, Math.max(min, rem));
}

/**
 * Read the remembered side bar width.
 * @param {Storage | null | undefined} storage the device storage
 * @returns {number} the width in rem within the limits, or the default
 */
export function readSidebarWidth(storage) {
    const raw = guarded(() => storage?.getItem(SIDEBAR_WIDTH_KEY), null);
    const value = raw === null || raw === undefined || raw === '' ? Number.NaN : Number(raw);
    if (!Number.isFinite(value)) {
        return SIDEBAR_WIDTH.fallback;
    }
    return Math.min(SIDEBAR_WIDTH.max, Math.max(SIDEBAR_WIDTH.min, value));
}

/**
 * Remember the side bar width; blocked storage changes nothing.
 * @param {Storage | null | undefined} storage the device storage
 * @param {number} rem the width in rem
 */
export function writeSidebarWidth(storage, rem) {
    guarded(() => storage?.setItem(SIDEBAR_WIDTH_KEY, String(rem)), undefined);
}

/** Splits text into user-perceived characters, so a monogram keeps an accent or a whole emoji. */
const GRAPHEMES = typeof Intl.Segmenter === 'function' ? new Intl.Segmenter(undefined, { granularity: 'grapheme' }) : null;

/**
 * Take the monogram of a game name for the rail: its first character, in upper case.
 * @param {string} name the name
 * @returns {string} the monogram, empty for a blank name
 */
function monogramOf(name) {
    const text = name.trim();
    const first = GRAPHEMES ? (GRAPHEMES.segment(text)[Symbol.iterator]().next().value?.segment ?? '') : [...text][0] ?? '';
    return first.toLocaleUpperCase();
}

/**
 * Build the side bar entries of the games a user owns, listed under My games in server order.
 * @param {Array<{id: number | string, name: string}> | null | undefined} games the owned games
 * @returns {Array<{id: number | string, label: string, href: string, mark: string}>} the entries
 */
export function ownedGameEntries(games) {
    return (games ?? []).map(game => ({
        id: game.id,
        label: game.name.trim(),
        href: `#/games/${encodeURIComponent(game.id)}`,
        mark: monogramOf(game.name)
    }));
}

/**
 * Find the close button of a route: utility views close to the last primary route, sharing tokens to their leaderboard.
 * @param {string} path the path of the shown route
 * @param {string | null | undefined} lastPrimary the path of the last route without a close button
 * @returns {{label: string, href: string} | null} the button's name and target, or null for a primary view
 */
export function closeTarget(path, lastPrimary) {
    const tokens = TOKENS_PATH.exec(path);
    if (tokens) {
        return { label: 'Close sharing tokens', href: `#/games/${tokens[1]}` };
    }
    const label = CLOSE_NAMES[path];
    return label ? { label, href: `#${lastPrimary || '/'}` } : null;
}

/**
 * Build the entries of the user menu for a visitor, plain user, or administrator.
 * @param {object | null | undefined} user the signed-in user, or null for a visitor, who gets Settings and Help
 * @returns {Array<{label: string, icon: string, href: string}>} menu entries in display order, Help last
 */
export function menuEntries(user) {
    if (!user) {
        return VISITOR_MENU.map(entry => ({ ...entry }));
    }
    return [
        { label: 'Settings', icon: 'settings', href: '#/settings' },
        { label: 'Recycle bin', icon: 'bin', href: '#/bin' },
        ...(isAdmin(user) ? [ADMIN_CONSOLE] : []),
        { label: 'Help', icon: 'help', href: '#/help' }
    ];
}

/**
 * Build the sidebar navigation entries for a visitor, plain user, or administrator.
 * @param {object | null | undefined} user the signed-in user, or null for a visitor, who gets Games
 * @returns {{main: Array<{label: string, icon: string, href: string}>, end: Array<{label: string, icon: string, href: string}>}} main and end lists
 */
export function sidebarEntries(user) {
    if (!user) {
        return { main: [{ ...GAMES }], end: [] };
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
 * Attach the separator on the inner edge of the side bar, which resizes it from 64rem.
 * Pointer drag, arrow keys (1rem steps), Home, and End resize; double-click or Enter restores the default.
 * The width applies as `--width-sidebar` on the app root, so the vendored shell.css stays unchanged.
 * @param {Document} doc the page
 * @param {HTMLElement} sidebar the side bar
 * @param {Storage | null} storage the device storage that keeps the width
 * @returns {HTMLElement} the separator
 */
function attachSidebarResize(doc, sidebar, storage) {
    const win = doc.defaultView;
    const app = sidebar.parentElement;
    const separator = h('div', {
        class: 'panel-resize panel-resize--sidebar',
        role: 'separator',
        'aria-orientation': 'vertical',
        'aria-label': 'Resize navigation sidebar',
        tabindex: '0'
    });
    sidebar.after(separator);
    let desired = readSidebarWidth(storage);
    let drag = null;
    let frame = 0;
    let latest = 0;

    /** @returns {number} the pixel size of 1rem */
    const remPx = () => Number.parseFloat(win.getComputedStyle(doc.documentElement).fontSize) || 16;
    /** @returns {number} the window width in rem */
    const viewportRem = () => win.innerWidth / remPx();

    /** Show the chosen width, clamped to what fits now; below 64rem the shell keeps its default. */
    function apply() {
        const width = clampSidebarWidth(desired, viewportRem());
        if (viewportRem() >= WIDE_REM) {
            app.style.setProperty('--width-sidebar', `${width}rem`);
        }
        else {
            app.style.removeProperty('--width-sidebar');
        }
        const px = remPx();
        separator.setAttribute('aria-valuenow', String(Math.round(width * px)));
        separator.setAttribute('aria-valuemin', String(Math.round(SIDEBAR_WIDTH.min * px)));
        separator.setAttribute('aria-valuemax', String(Math.round(clampSidebarWidth(SIDEBAR_WIDTH.max, viewportRem()) * px)));
    }

    /**
     * Choose a width within the limits that fit now, and optionally keep it on the device.
     * @param {number} rem the wanted width in rem
     * @param {boolean} save whether to store the width
     */
    function setWidth(rem, save) {
        desired = clampSidebarWidth(rem, viewportRem());
        apply();
        if (save) {
            writeSidebarWidth(storage, desired);
        }
    }

    /** Apply the latest pointer position of a drag. */
    function flush() {
        if (frame) {
            win.cancelAnimationFrame(frame);
            frame = 0;
        }
        if (drag) {
            setWidth(drag.start + (latest - drag.x) / remPx(), false);
        }
    }

    /** End a drag and keep its width. */
    function endDrag() {
        if (!drag) {
            return;
        }
        flush();
        drag = null;
        delete separator.dataset.dragging;
        writeSidebarWidth(storage, desired);
    }

    separator.addEventListener('pointerdown', event => {
        if (event.button !== 0 && event.pointerType === 'mouse') {
            return;
        }
        event.preventDefault();
        drag = { x: event.clientX, start: clampSidebarWidth(desired, viewportRem()) };
        latest = event.clientX;
        separator.setPointerCapture?.(event.pointerId);
        separator.dataset.dragging = '';
    });
    separator.addEventListener('pointermove', event => {
        if (!drag) {
            return;
        }
        latest = event.clientX;
        frame ||= win.requestAnimationFrame(() => {
            frame = 0;
            flush();
        });
    });
    separator.addEventListener('pointerup', endDrag);
    separator.addEventListener('pointercancel', endDrag);
    separator.addEventListener('dblclick', () => setWidth(SIDEBAR_WIDTH.fallback, true));
    separator.addEventListener('keydown', event => {
        const width = clampSidebarWidth(desired, viewportRem());
        const targets = {
            ArrowLeft: width - 1,
            ArrowRight: width + 1,
            Home: SIDEBAR_WIDTH.min,
            End: SIDEBAR_WIDTH.max,
            Enter: SIDEBAR_WIDTH.fallback
        };
        if (!(event.key in targets) || event.altKey || event.ctrlKey || event.metaKey) {
            return;
        }
        event.preventDefault();
        setWidth(targets[event.key], true);
    });
    win.addEventListener('resize', apply);
    apply();
    return separator;
}

/**
 * Tell whether Escape belongs to something other than the view: a text field, or an open menu, popover, or dialog.
 * @param {KeyboardEvent} event the keydown event
 * @param {Document} doc the page
 * @returns {boolean} true when the view must not close
 */
function escapeTaken(event, doc) {
    return event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey
        || Boolean(event.target?.closest?.(TEXT_ENTRY))
        || doc.querySelector(OPEN_LAYER) !== null;
}

/**
 * Mark a navigation entry as the current page, or clear the mark.
 * @param {Element} link the entry
 * @param {boolean} current whether the entry is current
 */
function markCurrent(link, current) {
    if (current) {
        link.setAttribute('aria-current', 'page');
    }
    else {
        link.removeAttribute('aria-current');
    }
}

/**
 * Create the shell controller.
 * @param {Document} doc the page
 * @param {object} handlers the actions the shell triggers
 * @param {() => void} handlers.onSignIn the Sign in button
 * @param {(href: string) => void} [handlers.navigate] follows the close button, setting the location hash by default
 * @param {{matches: boolean, addEventListener: Function, removeEventListener: Function}} [handlers.navMedia]
 *   the wide layout query of the nav toggle, `matchMedia('(width >= 64rem)')` by default
 * @returns {{render: (state: {user: object | null, expired: boolean}) => void, setCurrent: (path: string) => void,
 *   setUnreadCount: (count: number) => void, setOwnedGames: (games: Array<{id: number, name: string}>) => void,
 *   viewActionsSlot: HTMLElement}} the controller
 */
export function createShell(doc, { onSignIn, navigate, navMedia }) {
    const win = doc.defaultView;
    const storage = guarded(() => win.localStorage, null);
    const actions = doc.querySelector('[data-top-actions]');
    const banners = doc.querySelector('[data-banners]');
    const sidebar = doc.querySelector('.app__sidebar');
    const follow = navigate ?? (href => {
        win.location.hash = href;
    });
    let menu = null;
    let bell = null;
    let expiredBanner = null;
    let bottomNav = null;
    let currentUser = null;
    let ownedGames = [];
    let currentPath = '/';
    let lastPrimary = '/';
    let unreadCount = 0;

    // The view actions slot and the close button stay across renders, so a shown view keeps its menu.
    const slot = h('div', { class: 'app__view-actions', 'data-view-actions': '' });
    slot.hidden = true;
    const closeButton = h('button', { class: 'icon-button app__view-close', type: 'button', 'data-view-close': '' }, createIcon(doc, 'close'));
    closeButton.hidden = true;
    closeButton.addEventListener('click', closeView);

    attachAppNav(doc.querySelector('[data-app-nav-toggle]'), sidebar, {
        media: navMedia,
        state: readNavState(storage),
        onChange: state => writeNavState(storage, state)
    });
    attachSidebarResize(doc, sidebar, storage);
    // Icon-only top bar controls, such as the bell, the three-dot button, and the close button, show their accessible name.
    const labelTooltips = attachLabelTooltips(doc.querySelector('.app__top-bar'), { when: control => !control.hasAttribute('title') });
    doc.addEventListener('keydown', event => {
        if (event.key === 'Escape' && !closeButton.hidden && !escapeTaken(event, doc)) {
            event.preventDefault();
            closeView();
        }
    });

    /** Follow the close button of the shown utility view. */
    function closeView() {
        const target = closeTarget(currentPath, lastPrimary);
        if (target) {
            follow(target.href);
        }
    }

    /**
     * Build the glyph of a menu or navigation entry, from the local sprite when the look lacks it.
     * @param {string} name the glyph name, such as `settings` or `admin`
     * @returns {SVGSVGElement} the glyph
     */
    function entryIcon(name) {
        return LOCAL_ICONS.has(name) ? localGlyph(doc, name) : createIcon(doc, name);
    }

    /**
     * Build a navigation entry with its glyph and label; the title names it in the rail tooltip.
     * @param {{label: string, icon: string, href: string}} entry the entry
     * @returns {HTMLElement} the list item
     */
    function navItem(entry) {
        return h('li', {}, h('a', { class: 'app__nav-item', href: entry.href, title: entry.label, 'data-nav': entry.label },
            entryIcon(entry.icon), h('span', { class: 'nav-item__label' }, entry.label)));
    }

    /**
     * Build the side bar entry of an owned game, whose monogram shows in the rail.
     * The title keeps the monogram out of the rail tooltip, which otherwise reads every text node.
     * @param {{id: number | string, label: string, href: string, mark: string}} game the entry
     * @returns {HTMLElement} the list item
     */
    function gameItem(game) {
        return h('li', {}, h('a', { class: 'app__nav-item nav-item--sub', href: game.href, title: game.label, 'data-nav-game': String(game.id) },
            h('span', { class: 'nav-item__mark', 'aria-hidden': 'true' }, game.mark),
            h('span', { class: 'nav-item__label' }, game.label)));
    }

    /** Fill the side bar for the current user and the games they own. */
    function renderSidebar() {
        const entries = sidebarEntries(currentUser);
        const games = currentUser ? ownedGameEntries(ownedGames) : [];
        const items = entries.main.flatMap(entry => [navItem(entry), ...(entry.label === 'My games' ? games.map(gameItem) : [])]);
        // replaceChildren turns null into a "null" text node, so the end list joins only when it has entries.
        sidebar.replaceChildren(
            h('ul', { class: 'app__nav-list' }, items),
            ...(entries.end.length > 0 ? [h('ul', { class: 'app__nav-list app__nav-list--end' }, entries.end.map(navItem))] : []));
    }

    /** Show the bottom bar for a signed-in user and remove it for a visitor. */
    function renderBottomNav() {
        bottomNav?.remove();
        bottomNav = null;
        if (currentUser) {
            bottomNav = h('nav', { class: 'app__bottom-nav', 'aria-label': 'Main' },
                h('ul', { class: 'app__nav-list' }, sidebarEntries(currentUser).main.map(item => h('li', {},
                    h('a', { class: 'app__nav-item', href: item.href, 'data-nav': item.label }, entryIcon(item.icon), item.label)))));
            doc.querySelector('#main').after(bottomNav);
        }
    }

    /** Show or hide the close button for the shown route. */
    function renderClose() {
        const target = closeTarget(currentPath, lastPrimary);
        closeButton.hidden = !target;
        if (target) {
            closeButton.setAttribute('aria-label', target.label);
        }
        else {
            closeButton.removeAttribute('aria-label');
        }
    }

    /**
     * Mark the navigation entry, bell, or menu item of the shown route as current, and show its close button.
     * In the side bar, an owned game's leaderboard marks the game instead of Games.
     * @param {string} path the path of the route
     */
    function setCurrent(path) {
        currentPath = path;
        if (!closeTarget(path, lastPrimary) && !TRANSIENT_PATHS.has(path)) {
            lastPrimary = path;
        }
        let gameCurrent = false;
        for (const link of sidebar.querySelectorAll('[data-nav-game]')) {
            const current = link.getAttribute('href') === `#${path}`;
            markCurrent(link, current);
            gameCurrent ||= current;
        }
        for (const link of [...sidebar.querySelectorAll('[data-nav]'), ...(bottomNav?.querySelectorAll('[data-nav]') ?? [])]) {
            const item = NAV.find(entry => entry.label === link.dataset.nav);
            markCurrent(link, Boolean(item?.matches(path)) && !(gameCurrent && sidebar.contains(link)));
        }
        if (bell) {
            markCurrent(bell, path === '/inbox');
        }
        menu?.setRoute(`#${path}`);
        labelTooltips.close();
        renderClose();
    }

    /**
     * Show the games the signed-in user owns under My games.
     * @param {Array<{id: number | string, name: string}>} games the owned games, in server order
     */
    function setOwnedGames(games) {
        ownedGames = Array.isArray(games) ? games : [];
        renderSidebar();
        setCurrent(currentPath);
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
        markCurrent(link, currentPath === '/inbox');
        return link;
    }

    /**
     * Build the user menu: the account menu of a signed-in user, or the visitor menu.
     * @param {object | null} user the user, or null for a visitor
     * @returns {HTMLElement} the menu root
     */
    function accountMenu(user) {
        const panel = h('div', { class: 'menu account-menu__panel', id: 'account-menu', popover: 'auto' },
            h('p', { class: 'account-menu__name', id: 'account-menu-name', 'data-account-menu-name': '' }),
            menuEntries(user).map(entry => h('a', { class: 'menu__item', role: 'menuitem', href: entry.href }, entryIcon(entry.icon), entry.label)));
        const root = h('div', { class: 'account-menu' },
            h('button', { class: 'account-menu__button', type: 'button', 'aria-haspopup': 'menu', 'aria-expanded': 'false', 'aria-controls': 'account-menu' }),
            panel);
        menu = attachAccountMenu(root, {
            account: user ? { name: displayName(user) } : null,
            signedOutLabel: 'Visitor',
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
        currentUser = user ?? null;
        if (!user) {
            unreadCount = 0;
            ownedGames = [];
        }
        renderSidebar();
        renderBottomNav();
        if (user) {
            bell = notificationsBell();
            actions.replaceChildren(bell, slot, closeButton, accountMenu(user));
        }
        else {
            // The close button sits right before the user menu, as for a signed-in user.
            actions.replaceChildren(slot, button('Sign in', onSignIn, { kind: 'primary', 'data-action': 'sign-in' }), closeButton, accountMenu(null));
        }
        setCurrent(currentPath);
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

    return { render, setCurrent, setUnreadCount, setOwnedGames, viewActionsSlot: slot };
}
