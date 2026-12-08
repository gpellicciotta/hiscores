import { describe, expect, it } from 'vitest';
import { bellLabel, displayName, isAdmin, menuEntries, sidebarEntries } from '../../src/js/shell.js';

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
    it('returns no menu entries for a signed-out visitor', () => {
        expect(menuEntries(null)).toEqual([]);
        expect(menuEntries(undefined)).toEqual([]);
    });

    it('builds Account, Recycle bin, and Help last for a plain user without Admin Console or Sign out', () => {
        expect(menuEntries(USER)).toEqual([
            { label: 'Account', icon: 'user', href: '#/account' },
            { label: 'Recycle bin', icon: 'bin', href: '#/bin' },
            { label: 'Help', icon: 'help', href: '#/help' }
        ]);
    });

    it('includes Admin Console before Help for an admin', () => {
        expect(menuEntries(ADMIN)).toEqual([
            { label: 'Account', icon: 'user', href: '#/account' },
            { label: 'Recycle bin', icon: 'bin', href: '#/bin' },
            { label: 'Admin Console', icon: 'settings', href: '/admin/' },
            { label: 'Help', icon: 'help', href: '#/help' }
        ]);
    });
});

describe('sidebarEntries', () => {
    it('returns empty lists for a signed-out visitor', () => {
        expect(sidebarEntries(null)).toEqual({ main: [], end: [] });
        expect(sidebarEntries(undefined)).toEqual({ main: [], end: [] });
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

    it('adds Admin Console in the end list for an admin', () => {
        expect(sidebarEntries(ADMIN)).toEqual({
            main: [
                { label: 'Games', icon: 'lists', href: '#/' },
                { label: 'My games', icon: 'tasks', href: '#/my-games' },
                { label: 'My scores', icon: 'status-completed', href: '#/my-scores' }
            ],
            end: [
                { label: 'Admin Console', icon: 'settings', href: '/admin/' }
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
