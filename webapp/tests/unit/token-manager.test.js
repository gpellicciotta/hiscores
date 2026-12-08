import { describe, expect, it } from 'vitest';
import { describeToken, expiryRequest, sharingLink } from '../../src/js/views/token-manager.js';

describe('sharingLink', () => {
    it('joins the page address, the game, and the token', () => {
        expect(sharingLink('https://hiscores.example/', 2, '7f3a9c1e5b24d8a0')).toBe('https://hiscores.example/#/games/2?token=7f3a9c1e5b24d8a0');
    });

    it('keeps the path of the page and encodes the token', () => {
        expect(sharingLink('http://localhost:8080/app/', 12, 'a-b_c+d/e=')).toBe('http://localhost:8080/app/#/games/12?token=a-b_c%2Bd%2Fe%3D');
    });
});

describe('expiryRequest', () => {
    // The field value is in the machine's time zone, so `now` is too; a UTC constant would flip the past-time test west of UTC.
    const now = new Date('2026-12-08T12:00').getTime();

    it('sends an empty body for a blank expiry', () => {
        expect(expiryRequest('', now)).toEqual({ body: {} });
        expect(expiryRequest('   ', now)).toEqual({ body: {} });
    });

    it('sends the expiry as a UTC timestamp', () => {
        const value = '2027-01-01T00:00';
        expect(expiryRequest(value, now)).toEqual({ body: { 'expiry-time': new Date(value).toISOString() } });
    });

    it('rejects a time that has passed', () => {
        expect(expiryRequest('2026-12-08T11:59', now)).toEqual({ error: 'Choose a time in the future, or leave it empty for a token that never expires.' });
    });

    it('rejects a malformed time', () => {
        expect(expiryRequest('tomorrow', now).error).toBe('Enter a valid date and time, or leave it empty.');
    });
});

describe('describeToken', () => {
    const token = { id: 245, 'creation-time': '2026-11-24T10:00:00Z', 'last-activity-time': '2026-11-30T08:02:00Z', 'expiry-time': null };

    it('shows the creation, last activity, and expiry', () => {
        expect(describeToken(token, 'UTC')).toBe('Created Nov 24, 2026, 10:00 AM · Last activity Nov 30, 2026, 8:02 AM · Expires Never');
    });

    it('shows the expiry time when set', () => {
        expect(describeToken({ ...token, 'expiry-time': '2026-12-31T23:59:00Z' }, 'UTC')).toContain('Expires Dec 31, 2026, 11:59 PM');
    });
});
