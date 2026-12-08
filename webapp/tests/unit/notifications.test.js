import { describe, expect, it, vi } from 'vitest';
import { actionHash, clearedText, countUnread, fetchUnreadCount, formatFullTime, formatRelativeTime } from '../../src/js/notifications.js';

const NOW = Date.parse('2026-11-24T10:30:00Z');
const ago = seconds => new Date(NOW - seconds * 1000).toISOString();
const note = (id, readTime = null) => ({ id, title: `Note ${id}`, 'read-time': readTime, read: readTime !== null });

describe('countUnread', () => {
    it('counts the notifications without a read time', () => {
        expect(countUnread([note(1), note(2, '2026-11-24T10:00:00Z'), note(3)])).toBe(2);
    });

    it('returns zero for an empty list and for a value that is no list', () => {
        expect(countUnread([])).toBe(0);
        expect(countUnread(null)).toBe(0);
        expect(countUnread(undefined)).toBe(0);
    });
});

describe('fetchUnreadCount', () => {
    it('lists the notifications and counts the unread ones', async () => {
        const api = { listNotifications: vi.fn().mockResolvedValue([note(1), note(2, '2026-11-24T10:00:00Z'), note(3)]) };
        await expect(fetchUnreadCount(api)).resolves.toBe(2);
        expect(api.listNotifications).toHaveBeenCalledTimes(1);
    });

    it('lets a failure of the request through', async () => {
        const failure = { status: 0 };
        await expect(fetchUnreadCount({ listNotifications: () => Promise.reject(failure) })).rejects.toBe(failure);
    });
});

describe('formatRelativeTime', () => {
    it.each([
        [0, 'just now'],
        [30, 'just now'],
        [60, '1 minute ago'],
        [600, '10 minutes ago'],
        [3600, '1 hour ago'],
        [5400, '1 hour ago'],
        [7200, '2 hours ago'],
        [86_400, 'yesterday'],
        [3 * 86_400, '3 days ago'],
        [7 * 86_400, 'last week'],
        [21 * 86_400, '3 weeks ago'],
        [45 * 86_400, 'last month'],
        [400 * 86_400, 'last year']
    ])('words %i seconds ago as %s', (seconds, text) => {
        expect(formatRelativeTime(ago(seconds), NOW)).toBe(text);
    });

    it('treats a time in the future, from a clock that runs ahead, as just now', () => {
        expect(formatRelativeTime(new Date(NOW + 3_600_000).toISOString(), NOW)).toBe('just now');
    });

    it('returns an empty text for a missing or malformed time', () => {
        expect(formatRelativeTime(null, NOW)).toBe('');
        expect(formatRelativeTime('soon', NOW)).toBe('');
    });
});

describe('formatFullTime', () => {
    it('shows the day and the time in the given time zone', () => {
        expect(formatFullTime('2026-11-24T10:15:01Z', 'UTC')).toBe('Nov 24, 2026, 10:15 AM');
        expect(formatFullTime('2026-11-24T10:15:01Z', 'Pacific/Kiritimati')).toBe('Nov 25, 2026, 12:15 AM');
    });

    it('returns an empty text for a missing or malformed time', () => {
        expect(formatFullTime(null)).toBe('');
        expect(formatFullTime('soon')).toBe('');
    });
});

describe('actionHash', () => {
    it('turns an app path into the hash of its route', () => {
        expect(actionHash('/#/games/2')).toBe('#/games/2');
        expect(actionHash('/#/account')).toBe('#/account');
        expect(actionHash('#/bin')).toBe('#/bin');
    });

    it('returns null without a target and for a target outside the app', () => {
        expect(actionHash(null)).toBeNull();
        expect(actionHash('')).toBeNull();
        expect(actionHash('/games/2')).toBeNull();
        expect(actionHash('https://example.com/#/games/2')).toBeNull();
        expect(actionHash('//example.com/#/x')).toBeNull();
    });
});

describe('clearedText', () => {
    it('counts the discarded notifications', () => {
        expect(clearedText(1)).toBe('1 notification discarded.');
        expect(clearedText(4)).toBe('4 notifications discarded.');
    });
});
