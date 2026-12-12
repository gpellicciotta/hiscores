import { describe, expect, it } from 'vitest';
import {
    countText, deleteQuestion, describeDeletion, emptyBefore, matchEntries, purgeText, purgedText, restoreFailure, restoreText, select, tally
} from '../../src/js/views/recycle-bin.js';

const GAME = { type: 'game', id: 5, 'game-id': 5, description: 'Tetris', 'deletion-time': '2026-11-20T08:00:00Z', 'purge-time': '2026-12-20T08:00:00Z' };
const SCORE = { type: 'score', id: 12, 'game-id': 2, description: 'Hilde · 4,200 in Snake', 'deletion-time': '2026-11-24T10:20:00Z', 'purge-time': '2026-12-24T10:20:00Z' };
const ANTON = { type: 'score', id: 14, 'game-id': 2, description: 'Anton · 3,650 in Snake', 'deletion-time': '2026-11-23T09:00:00Z', 'purge-time': '2026-12-23T09:00:00Z' };
const CAFE = { type: 'game', id: 7, 'game-id': 7, description: 'Café Racer', 'deletion-time': '2026-11-21T08:00:00Z', 'purge-time': '2026-12-21T08:00:00Z' };

/**
 * Build an entry deleted at a local time, purged 30 days later.
 * @param {Date} deleted the local deletion time
 * @param {Date} [purged] the local purge time, 30 days later by default
 * @returns {object} the entry
 */
function deletedAt(deleted, purged = new Date(deleted.getFullYear(), deleted.getMonth(), deleted.getDate() + 30, deleted.getHours())) {
    return { ...SCORE, 'deletion-time': deleted.toISOString(), 'purge-time': purged.toISOString() };
}

describe('describeDeletion', () => {
    const now = new Date(2026, 11, 10, 12, 0);

    it('counts the calendar days since the deletion and the days left', () => {
        expect(describeDeletion(deletedAt(new Date(2026, 11, 6, 9, 0)), now)).toBe('Deleted 4 days ago · 26 days left');
    });

    it('says today and yesterday for recent deletions', () => {
        expect(describeDeletion(deletedAt(new Date(2026, 11, 10, 8, 0)), now)).toBe('Deleted today · 30 days left');
        expect(describeDeletion(deletedAt(new Date(2026, 11, 9, 23, 30)), now)).toBe('Deleted yesterday · 29 days left');
    });

    it('uses the singular for one day left, and says last day on the purge day', () => {
        const old = new Date(2026, 10, 11, 9, 0);
        expect(describeDeletion(deletedAt(old, new Date(2026, 11, 11, 9, 0)), now)).toBe('Deleted 29 days ago · 1 day left');
        expect(describeDeletion(deletedAt(old, new Date(2026, 11, 10, 20, 0)), now)).toBe('Deleted 29 days ago · last day');
    });
});

describe('matchEntries', () => {
    const entries = [SCORE, ANTON, GAME, CAFE];

    it('keeps every entry without text or type', () => {
        expect(matchEntries(entries, { text: '', type: 'all' })).toEqual(entries);
    });

    it('finds text in the description, ignoring case, accents, and surrounding spaces', () => {
        expect(matchEntries(entries, { text: '  SNAKE ', type: 'all' })).toEqual([SCORE, ANTON]);
        expect(matchEntries(entries, { text: 'cafe', type: 'all' })).toEqual([CAFE]);
    });

    it('keeps only games or only scores, combined with the text', () => {
        expect(matchEntries(entries, { text: '', type: 'game' })).toEqual([GAME, CAFE]);
        expect(matchEntries(entries, { text: 'hilde', type: 'score' })).toEqual([SCORE]);
        expect(matchEntries(entries, { text: 'hilde', type: 'game' })).toEqual([]);
    });
});

describe('select', () => {
    const shown = ['score-12', 'score-14', 'game-5', 'game-7'];

    it('checks and unchecks one row', () => {
        expect([...select(new Set(), shown, { key: 'game-5', on: true })]).toEqual(['game-5']);
        expect([...select(new Set(['game-5', 'score-12']), shown, { key: 'game-5', on: false })]).toEqual(['score-12']);
    });

    it('extends a ranged click from the anchor to the row, in either direction', () => {
        expect([...select(new Set(['score-14']), shown, { key: 'game-7', on: true, anchor: 'score-14', ranged: true })].sort())
            .toEqual(['game-5', 'game-7', 'score-14']);
        expect([...select(new Set(shown), shown, { key: 'score-12', on: false, anchor: 'game-5', ranged: true })]).toEqual(['game-7']);
    });

    it('acts on the row alone when the anchor is not shown', () => {
        expect([...select(new Set(), shown, { key: 'game-5', on: true, anchor: 'game-9', ranged: true })]).toEqual(['game-5']);
    });
});

describe('countText', () => {
    it('counts all entries, or the matches of all entries', () => {
        expect(countText(3, 3)).toBe('3 entries');
        expect(countText(1, 1)).toBe('1 entry');
        expect(countText(2, 3)).toBe('2 of 3 entries');
        expect(countText(0, 1)).toBe('0 of 1 entries');
    });
});

describe('deleteQuestion', () => {
    it('asks about the whole bin or the selection with the counts', () => {
        expect(deleteQuestion([GAME, SCORE, ANTON], 'all')).toBe('Permanently delete 1 game and 2 scores? This cannot be undone.');
        expect(deleteQuestion([SCORE], 'selected')).toBe('Permanently delete 1 score? This cannot be undone.');
    });

    it('asks about the matches of the filter', () => {
        expect(deleteQuestion([SCORE, ANTON], 'matches')).toBe('Permanently delete 2 scores that match? This cannot be undone.');
    });
});

describe('restoreText', () => {
    const targets = [GAME, SCORE, ANTON];

    it('counts what was restored', () => {
        expect(restoreText({ games: 1, scores: 2, restored: [], failed: [] }, targets)).toBe('Restored 1 game and 2 scores.');
    });

    it('explains one entry that could not be restored', () => {
        const result = { games: 1, scores: 1, failed: [{ type: 'score', id: 14, code: 'does-not-place' }] };
        expect(restoreText(result, targets))
            .toBe('Restored 1 game and 1 score. Anton · 3,650 in Snake could not be restored: it no longer places on the leaderboard of its game.');
    });

    it('counts several entries that could not be restored', () => {
        const result = { games: 0, scores: 1, failed: [{ type: 'score', id: 14, code: 'does-not-place' }, { type: 'game', id: 5, code: 'duplicate-game-name' }] };
        expect(restoreText(result, targets)).toBe('Restored 1 score. 2 entries could not be restored.');
    });
});

describe('purgeText', () => {
    it('counts what was deleted, with the scores of deleted games', () => {
        expect(purgeText({ games: 1, scores: 6, failed: [] })).toBe('Deleted 1 game and 6 scores permanently.');
    });

    it('adds the entries that could not be deleted', () => {
        expect(purgeText({ games: 0, scores: 1, failed: [{ type: 'score', id: 14, code: 'forbidden' }] })).toBe('Deleted 1 score permanently. 1 entry could not be deleted.');
    });
});

describe('tally', () => {
    it('counts games and scores apart', () => {
        expect(tally([GAME, SCORE, ANTON])).toEqual({ games: 1, scores: 2 });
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
