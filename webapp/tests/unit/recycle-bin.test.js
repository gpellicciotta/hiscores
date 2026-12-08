import { describe, expect, it } from 'vitest';
import { describeEntry, emptyBefore, filterEntries, purgedText, restoreFailure, summarize, tally } from '../../src/js/views/recycle-bin.js';

const GAME = { type: 'game', id: 5, 'game-id': 5, description: 'Tetris', 'deletion-time': '2026-11-20T08:00:00Z', 'purge-time': '2026-12-20T08:00:00Z' };
const SCORE = { type: 'score', id: 12, 'game-id': 2, description: 'Hilde · 4,200 in Snake', 'deletion-time': '2026-11-24T10:20:00Z', 'purge-time': '2026-12-24T10:20:00Z' };

describe('describeEntry', () => {
    it('shows the deletion day and the purge day', () => {
        expect(describeEntry(GAME, 'UTC')).toBe('Deleted Nov 20 · Purged on Dec 20');
        expect(describeEntry(SCORE, 'UTC')).toBe('Deleted Nov 24 · Purged on Dec 24');
    });

    it('shows the days in the given time zone', () => {
        expect(describeEntry(SCORE, 'Pacific/Kiritimati')).toBe('Deleted Nov 25 · Purged on Dec 25');
    });
});

describe('summarize', () => {
    it('counts the entries and names the retention', () => {
        expect(summarize([GAME, SCORE])).toBe('2 entries · deleted games and scores stay here for 30 days');
    });

    it('uses the singular for one entry', () => {
        expect(summarize([GAME])).toBe('1 entry · deleted games and scores stay here for 30 days');
    });
});

describe('tally', () => {
    it('counts games and scores apart', () => {
        expect(tally([GAME, SCORE, { ...SCORE, id: 13 }])).toEqual({ games: 1, scores: 2 });
        expect(tally([])).toEqual({ games: 0, scores: 0 });
    });
});

describe('purgedText', () => {
    it('words the counts of a purge with singular and plural nouns', () => {
        expect(purgedText({ games: 1, scores: 2 })).toBe('1 game and 2 scores');
        expect(purgedText({ games: 0, scores: 1 })).toBe('1 score');
        expect(purgedText({ games: 3, scores: 0 })).toBe('3 games');
        expect(purgedText({ games: 0, scores: 0 })).toBe('nothing');
    });
});

describe('filterEntries', () => {
    it('keeps all entries, only games, or only scores', () => {
        expect(filterEntries([GAME, SCORE], 'all')).toEqual([GAME, SCORE]);
        expect(filterEntries([GAME, SCORE], 'game')).toEqual([GAME]);
        expect(filterEntries([GAME, SCORE], 'score')).toEqual([SCORE]);
    });
});

describe('restoreFailure', () => {
    it('explains a score that no longer places', () => {
        const error = { status: 409, code: 'does-not-place' };
        expect(restoreFailure(SCORE, error)).toBe('Hilde · 4,200 in Snake could not be restored: it no longer places on the leaderboard of its game.');
    });

    it('asks to restore the game first when the game is deleted', () => {
        expect(restoreFailure(SCORE, { status: 409, code: 'game-deleted' })).toBe('Hilde · 4,200 in Snake could not be restored: its game is in the recycle bin. Restore the game first.');
    });

    it('reports an unreachable server', () => {
        expect(restoreFailure(GAME, { status: 0, code: 'network' })).toBe('The server cannot be reached. Check your connection and try again.');
    });

    it('asks to rename the other game when a game name is taken', () => {
        expect(restoreFailure(GAME, { status: 409, code: 'duplicate-game-name' })).toBe('Tetris could not be restored: another game has its name now. Rename that game first.');
    });

    it('falls back to a retry hint', () => {
        expect(restoreFailure(GAME, { status: 500, code: 'http-error' })).toBe('Tetris could not be restored. Try again.');
    });
});

describe('emptyBefore', () => {
    it('is one second after the latest deletion, so later deletions survive', () => {
        expect(emptyBefore([GAME, SCORE])).toBe('2026-11-24T10:20:01Z');
    });
});
