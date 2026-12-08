import { describe, expect, it } from 'vitest';
import { ApiError } from '../../src/js/api.js';
import {
    canManageGame, describeSubmitError, describeSubmitResult, formatDate, formatScore, groupByGame, localTimeToIso, parseScore, validatePlayerName
} from '../../src/js/format.js';

describe('formatScore', () => {
    it('groups thousands', () => {
        expect(formatScore(4310)).toBe('4,310');
        expect(formatScore(-1200)).toBe('-1,200');
        expect(formatScore(0)).toBe('0');
    });
});

describe('formatDate', () => {
    it('shows the day of a UTC timestamp', () => {
        expect(formatDate('2026-11-24T10:15:00.000Z', 'UTC')).toBe('Nov 24, 2026');
    });

    it('returns an empty text without a time', () => {
        expect(formatDate(null)).toBe('');
        expect(formatDate('not a date')).toBe('');
    });
});

describe('parseScore', () => {
    it('accepts whole numbers within the safe range', () => {
        expect(parseScore(' 3650 ')).toEqual({ value: 3650 });
        expect(parseScore('-5')).toEqual({ value: -5 });
        expect(parseScore('9007199254740991')).toEqual({ value: 9007199254740991 });
    });

    it('rejects blanks, decimals, text, and numbers beyond the safe range', () => {
        expect(parseScore('')).toEqual({ error: 'Enter the score.' });
        expect(parseScore('12.5')).toEqual({ error: 'Enter a whole number.' });
        expect(parseScore('abc')).toEqual({ error: 'Enter a whole number.' });
        expect(parseScore('9007199254740992')).toEqual({ error: 'Enter a whole number between -9,007,199,254,740,991 and 9,007,199,254,740,991.' });
    });
});

describe('validatePlayerName', () => {
    it('requires a name when asked to', () => {
        expect(validatePlayerName('  ', true)).toBe('Enter your player name.');
        expect(validatePlayerName('Hilde', true)).toBe('');
    });

    it('allows a blank name when not required', () => {
        expect(validatePlayerName('', false)).toBe('');
    });

    it('limits the name to 250 characters', () => {
        expect(validatePlayerName('x'.repeat(250), true)).toBe('');
        expect(validatePlayerName('x'.repeat(251), true)).toBe('Use at most 250 characters.');
    });
});

describe('localTimeToIso', () => {
    it('turns a datetime-local value into a UTC timestamp', () => {
        const expected = new Date(2026, 10, 24, 10, 15).toISOString();
        expect(localTimeToIso('2026-11-24T10:15')).toBe(expected);
    });

    it('returns null for a blank or malformed value', () => {
        expect(localTimeToIso('')).toBeNull();
        expect(localTimeToIso('tomorrow')).toBeNull();
    });
});

describe('describeSubmitResult', () => {
    it('reports a kept score with its rank', () => {
        expect(describeSubmitResult({ id: 12, score: 3650, rank: 3, 'game-name': 'Snake' }))
            .toEqual({ kept: true, text: 'Your score of 3,650 placed #3 on the Snake leaderboard.' });
    });

    it('reports a score that did not place', () => {
        expect(describeSubmitResult({ status: 'ignored', rank: 31, 'score-count': 25 }, 1200))
            .toEqual({ kept: false, text: 'Not placed. 25 scores rank above 1,200, so it was not saved.' });
    });
});

describe('describeSubmitError', () => {
    it('blocks a sharing link the server refuses', () => {
        expect(describeSubmitError(new ApiError(401, 'unauthorized', 'x'), { viaToken: true }))
            .toEqual({ blocked: true, message: 'This sharing link is not valid any more. Ask the game owner for a new one.' });
        expect(describeSubmitError(new ApiError(403, 'forbidden', 'x'), { viaToken: true }).blocked).toBe(true);
    });

    it('tells a signed-in user without the right to submit', () => {
        expect(describeSubmitError(new ApiError(403, 'forbidden', 'x'), { viaToken: false }))
            .toEqual({ blocked: true, message: 'Only the owner of this game and administrators can add scores here. Open a sharing link to submit one.' });
    });

    it('explains an unknown game and a lost connection', () => {
        expect(describeSubmitError(new ApiError(404, 'unknown-game', 'x'), { viaToken: true }))
            .toEqual({ blocked: true, message: 'This game does not exist. It may have been moved to the recycle bin by its owner.' });
        expect(describeSubmitError(new ApiError(0, 'network', 'x'), { viaToken: true }))
            .toEqual({ blocked: false, message: 'The server cannot be reached. Check your connection and try again.' });
    });

    it('keeps the form open for other failures', () => {
        expect(describeSubmitError(new ApiError(400, 'invalid-body', 'x'), { viaToken: true }))
            .toEqual({ blocked: false, message: 'The score could not be submitted. Check the fields and try again.' });
    });
});

describe('canManageGame', () => {
    const game = { id: 2, 'owner-id': 3 };

    it('allows the owner and administrators', () => {
        expect(canManageGame({ id: 3, realms: ['owner'] }, game)).toBe(true);
        expect(canManageGame({ id: 9, realms: ['owner', 'admin'] }, game)).toBe(true);
    });

    it('refuses other users and visitors', () => {
        expect(canManageGame({ id: 9, realms: ['owner'] }, game)).toBe(false);
        expect(canManageGame(null, game)).toBe(false);
    });
});

describe('groupByGame', () => {
    it('keeps the order of the server and starts a group when the game changes', () => {
        const scores = [
            { id: 1, 'game-id': 5, 'game-name': 'Pong', rank: 2 },
            { id: 2, 'game-id': 2, 'game-name': 'Snake', rank: 1 },
            { id: 3, 'game-id': 2, 'game-name': 'Snake', rank: 7 }
        ];
        expect(groupByGame(scores)).toEqual([
            { gameId: 5, gameName: 'Pong', scores: [scores[0]] },
            { gameId: 2, gameName: 'Snake', scores: [scores[1], scores[2]] }
        ]);
    });

    it('returns no groups without scores', () => {
        expect(groupByGame([])).toEqual([]);
    });
});
