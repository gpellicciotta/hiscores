import { describe, expect, it } from 'vitest';
import {
    bellLabel, clampSidebarWidth, closeTarget, displayName, isAdmin, menuEntries, NAV_STATES, ownedGameEntries, readNavState,
    readSidebarWidth, SIDEBAR_WIDTH, sidebarEntries, writeNavState, writeSidebarWidth
} from '../../src/js/shell.js';

const USER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const ADMIN = { id: 1, name: 'Alex North', email: 'alex@example.com', realms: ['owner', 'admin'] };

describe('displayName', () => {
    it('prefers the trimmed name and falls back to the email', () => {
        expect(displayName(USER)).toBe('Hilde Jansen');
        expect(displayName({ name: '   ', email: 'hilde@example.com' })).toBe('hilde@example.com');
        expect(displayName({ email: 'hilde@example.com' })).toBe('hilde@example.com');
        expect(displayName(null)).toBe('');
    });
});

describe('isAdmin', () => {
    it('is true only when the user realms include admin', () => {
        expect(isAdmin(ADMIN)).toBe(true);
        expect(isAdmin(USER)).toBe(false);
        expect(isAdmin({ id: 5, name: 'No Realms' })).toBe(false);
        expect(isAdmin(null)).toBe(false);
        expect(isAdmin(undefined)).toBe(false);
    });
});

describe('menuEntries', () => {
    it('gives a signed-out visitor Settings and Help', () => {
        const visitor = [
            { label: 'Settings', icon: 'settings', href: '#/settings' },
            { label: 'Help', icon: 'help', href: '#/help' }
        ];
        expect(menuEntries(null)).toEqual(visitor);
        expect(menuEntries(undefined)).toEqual(visitor);
    });

    it('builds Account, Recycle bin, and Help last for a plain user without Admin Console or Sign out', () => {
        expect(menuEntries(USER)).toEqual([
            { label: 'Settings', icon: 'settings', href: '#/settings' },
            { label: 'Recycle bin', icon: 'bin', href: '#/bin' },
            { label: 'Help', icon: 'help', href: '#/help' }
        ]);
    });

    it('includes Admin Console with the Auth shield before Help for an admin', () => {
        expect(menuEntries(ADMIN)).toEqual([
            { label: 'Settings', icon: 'settings', href: '#/settings' },
            { label: 'Recycle bin', icon: 'bin', href: '#/bin' },
            { label: 'Admin Console', icon: 'admin', href: '/admin/' },
            { label: 'Help', icon: 'help', href: '#/help' }
        ]);
    });
});

describe('sidebarEntries', () => {
    it('gives a signed-out visitor Games only', () => {
        const visitor = { main: [{ label: 'Games', icon: 'lists', href: '#/' }], end: [] };
        expect(sidebarEntries(null)).toEqual(visitor);
        expect(sidebarEntries(undefined)).toEqual(visitor);
    });

    it('builds the three main links and no end links for a plain user', () => {
        expect(sidebarEntries(USER)).toEqual({
            main: [
                { label: 'Games', icon: 'lists', href: '#/' },
                { label: 'My games', icon: 'tasks', href: '#/my-games' },
                { label: 'My scores', icon: 'status-completed', href: '#/my-scores' }
            ],
            end: []
        });
    });

    it('adds Admin Console with the Auth shield in the end list for an admin', () => {
        expect(sidebarEntries(ADMIN)).toEqual({
            main: [
                { label: 'Games', icon: 'lists', href: '#/' },
                { label: 'My games', icon: 'tasks', href: '#/my-games' },
                { label: 'My scores', icon: 'status-completed', href: '#/my-scores' }
            ],
            end: [
                { label: 'Admin Console', icon: 'admin', href: '/admin/' }
            ]
        });
    });
});

describe('bellLabel', () => {
    it('names the inbox without a count when none are unread', () => {
        expect(bellLabel(0)).toBe('Inbox');
        expect(bellLabel(-2)).toBe('Inbox');
        expect(bellLabel(null)).toBe('Inbox');
        expect(bellLabel(undefined)).toBe('Inbox');
    });

    it('includes the unread count when positive', () => {
        expect(bellLabel(1)).toBe('Inbox, 1 unread');
        expect(bellLabel(3)).toBe('Inbox, 3 unread');
    });
});

/**
 * Create an in-memory Storage, optionally one that throws like blocked storage.
 * @param {{blocked?: boolean}} [options] whether every call throws
 * @returns {Storage} the storage
 */
function memoryStorage({ blocked = false } = {}) {
    const items = new Map();
    const guard = () => {
        if (blocked) {
            throw new Error('SecurityError');
        }
    };
    return {
        getItem: key => {
            guard();
            return items.has(key) ? items.get(key) : null;
        },
        setItem: (key, value) => {
            guard();
            items.set(key, String(value));
        },
        removeItem: key => {
            guard();
            items.delete(key);
        }
    };
}

describe('side bar state', () => {
    it('cycles open, rail, and hidden in that order', () => {
        expect(NAV_STATES).toEqual(['open', 'rail', 'hidden']);
    });

    it('starts open when nothing is stored, the stored value is unknown, or storage is blocked', () => {
        expect(readNavState(memoryStorage())).toBe('open');
        const storage = memoryStorage();
        storage.setItem('hiscores.nav-state', 'sideways');
        expect(readNavState(storage)).toBe('open');
        expect(readNavState(memoryStorage({ blocked: true }))).toBe('open');
        expect(readNavState(null)).toBe('open');
    });

    it('remembers every state of the cycle under the app prefix', () => {
        const storage = memoryStorage();
        for (const state of NAV_STATES) {
            writeNavState(storage, state);
            expect(storage.getItem('hiscores.nav-state')).toBe(state);
            expect(readNavState(storage)).toBe(state);
        }
    });

    it('ignores unknown states and blocked storage when writing', () => {
        const storage = memoryStorage();
        writeNavState(storage, 'rail');
        writeNavState(storage, 'sideways');
        expect(readNavState(storage)).toBe('rail');
        expect(() => writeNavState(memoryStorage({ blocked: true }), 'hidden')).not.toThrow();
    });
});

describe('side bar width', () => {
    it('limits the width to 12 to 24 rem with a 16 rem default', () => {
        expect(SIDEBAR_WIDTH).toEqual({ min: 12, max: 24, fallback: 16 });
    });

    it('clamps to the limits and leaves 24 rem for the main column', () => {
        expect(clampSidebarWidth(30, 120)).toBe(24);
        expect(clampSidebarWidth(4, 120)).toBe(12);
        expect(clampSidebarWidth(18.5, 120)).toBe(18.5);
        expect(clampSidebarWidth(24, 64)).toBe(24);
        expect(clampSidebarWidth(24, 44)).toBe(20);
        expect(clampSidebarWidth(24, 30)).toBe(12);
    });

    it('reads the stored width, falling back to the default for missing, invalid, or blocked storage', () => {
        const storage = memoryStorage();
        expect(readSidebarWidth(storage)).toBe(16);
        writeSidebarWidth(storage, 20);
        expect(storage.getItem('hiscores.sidebar-width')).toBe('20');
        expect(readSidebarWidth(storage)).toBe(20);
        storage.setItem('hiscores.sidebar-width', 'wide');
        expect(readSidebarWidth(storage)).toBe(16);
        storage.setItem('hiscores.sidebar-width', '99');
        expect(readSidebarWidth(storage)).toBe(24);
        expect(readSidebarWidth(memoryStorage({ blocked: true }))).toBe(16);
        expect(() => writeSidebarWidth(memoryStorage({ blocked: true }), 18)).not.toThrow();
    });
});

describe('ownedGameEntries', () => {
    it('lists the owned games in server order with a leaderboard link and an upper-case monogram', () => {
        expect(ownedGameEntries([
            { id: 9, name: 'élan' },
            { id: 2, name: '  Snake' },
            { id: 5, name: 'tetris Clone' }
        ])).toEqual([
            { id: 9, label: 'élan', href: '#/games/9', mark: 'É' },
            { id: 2, label: 'Snake', href: '#/games/2', mark: 'S' },
            { id: 5, label: 'tetris Clone', href: '#/games/5', mark: 'T' }
        ]);
    });

    it('returns nothing for a missing or empty list', () => {
        expect(ownedGameEntries([])).toEqual([]);
        expect(ownedGameEntries(null)).toEqual([]);
        expect(ownedGameEntries(undefined)).toEqual([]);
    });
});

describe('closeTarget', () => {
    it('gives utility views a named close button back to the last primary route', () => {
        expect(closeTarget('/help', '/my-games')).toEqual({ label: 'Close Help', href: '#/my-games' });
        expect(closeTarget('/settings', '/')).toEqual({ label: 'Close Settings', href: '#/' });
        expect(closeTarget('/account', '/games/2')).toEqual({ label: 'Close Settings', href: '#/games/2' });
        expect(closeTarget('/bin', '/my-scores')).toEqual({ label: 'Close the recycle bin', href: '#/my-scores' });
        expect(closeTarget('/inbox', '/')).toEqual({ label: 'Close the inbox', href: '#/' });
    });

    it('closes the sharing tokens of a game to its leaderboard', () => {
        expect(closeTarget('/games/2/tokens', '/my-games')).toEqual({ label: 'Close sharing tokens', href: '#/games/2' });
        expect(closeTarget('/games/a%2Fb/tokens', '/')).toEqual({ label: 'Close sharing tokens', href: '#/games/a%2Fb' });
    });

    it('falls back to the dashboard without a primary route', () => {
        expect(closeTarget('/help', null)).toEqual({ label: 'Close Help', href: '#/' });
        expect(closeTarget('/help', undefined)).toEqual({ label: 'Close Help', href: '#/' });
    });

    it('gives primary views no close button', () => {
        for (const path of ['/', '/my-games', '/my-scores', '/games/2', '/games/2/edit', '/games/new', '/games/2/add-score', '/nowhere']) {
            expect(closeTarget(path, '/')).toBeNull();
        }
    });
});
