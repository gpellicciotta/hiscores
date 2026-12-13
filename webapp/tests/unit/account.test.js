import { describe, expect, it } from 'vitest';
import { isMarkedForDeletion, isValidTimeZone, removalDate, timeZoneChoices, canSaveProfile, settingsCardNames } from '../../src/js/views/account.js';

it('enables saving only for a changed zone on an active account', () => {
    expect(canSaveProfile('UTC', 'UTC', false)).toBe(false);
    expect(canSaveProfile('UTC', 'Europe/Brussels', false)).toBe(true);
    expect(canSaveProfile('UTC', 'Europe/Brussels', true)).toBe(false);
});

describe('settingsCardNames', () => {
    it('offers visitors the account card before appearance', () => {
        expect(settingsCardNames(null)).toEqual(['Account', 'Appearance']);
        expect(settingsCardNames()).toEqual(['Account', 'Appearance']);
    });

    it('puts the account card first and the danger zone last for a signed-in user', () => {
        expect(settingsCardNames({ id: 3, 'deletion-time': null })).toEqual(['Account', 'Appearance', 'Danger zone']);
    });

    it('leaves the danger zone out for an account marked for deletion', () => {
        expect(settingsCardNames({ id: 3, 'deletion-time': '2026-11-24T10:15:00Z' })).toEqual(['Account', 'Appearance']);
    });
});

describe('isValidTimeZone', () => {
    it('accepts IANA zones', () => {
        expect(isValidTimeZone('UTC')).toBe(true);
        expect(isValidTimeZone('Europe/Amsterdam')).toBe(true);
    });

    it('rejects blank, unknown, and non-text values', () => {
        expect(isValidTimeZone('')).toBe(false);
        expect(isValidTimeZone('Mars/Olympus')).toBe(false);
        expect(isValidTimeZone(null)).toBe(false);
        expect(isValidTimeZone(undefined)).toBe(false);
    });
});

describe('timeZoneChoices', () => {
    it('lists UTC first and the zones sorted without duplicates', () => {
        const choices = timeZoneChoices('UTC');
        expect(choices[0]).toBe('UTC');
        expect(choices).toContain('Europe/Amsterdam');
        expect(new Set(choices).size).toBe(choices.length);
    });

    it('includes the current zone even when the runtime does not list it', () => {
        expect(timeZoneChoices('Europe/Brussels')).toContain('Europe/Brussels');
    });
});

describe('isMarkedForDeletion', () => {
    it('is true only with a deletion time', () => {
        expect(isMarkedForDeletion({ 'deletion-time': '2026-11-24T10:15:00Z' })).toBe(true);
        expect(isMarkedForDeletion({ 'deletion-time': null })).toBe(false);
        expect(isMarkedForDeletion({})).toBe(false);
        expect(isMarkedForDeletion(null)).toBe(false);
    });
});

describe('removalDate', () => {
    it('adds the 30-day recovery period to the deletion time', () => {
        expect(removalDate('2026-11-24T10:15:00Z')).toBe('2026-12-24');
    });

    it('returns an empty text for a missing or malformed time', () => {
        expect(removalDate(null)).toBe('');
        expect(removalDate('nope')).toBe('');
    });
});
