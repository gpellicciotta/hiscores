import { describe, expect, it } from 'vitest';
import { filterGames, tokenUse } from '../../js/games.js';

const GAMES = [
    { id: 1, name: 'Pong', 'owner-name': 'Nora Vance', 'score-count': 3 },
    { id: 2, name: 'Snake', 'owner-name': 'Hilde Jansen', 'score-count': 25 },
    { id: 12, name: 'Tetris', 'owner-name': 'Hilde Jansen', 'score-count': 0 },
    { id: 13, name: 'Ünal Quest', 'owner-name': null, 'score-count': 1 }
];

describe('filterGames', () => {
    it('keeps every game for an empty filter', () => {
        expect(filterGames(GAMES, '')).toEqual(GAMES);
        expect(filterGames(GAMES, '   ')).toEqual(GAMES);
    });

    it('matches the game name, ignoring case', () => {
        expect(filterGames(GAMES, 'SNA').map(game => game.id)).toEqual([2]);
    });

    it('matches the owner name', () => {
        expect(filterGames(GAMES, 'hilde').map(game => game.id)).toEqual([2, 12]);
    });

    it('matches an exact id and not a prefix of one', () => {
        expect(filterGames(GAMES, '1').map(game => game.id)).toEqual([1]);
        expect(filterGames(GAMES, '12').map(game => game.id)).toEqual([12]);
    });

    it('copes with a missing owner and non-ASCII names', () => {
        expect(filterGames(GAMES, 'ünal').map(game => game.id)).toEqual([13]);
        expect(filterGames(GAMES, 'nobody')).toEqual([]);
    });
});

describe('tokenUse', () => {
    it('says Never used for a token without activity', () => {
        expect(tokenUse({ 'last-activity-time': null })).toBe('Never used');
        expect(tokenUse({})).toBe('Never used');
    });

    it('says when a token was last used', () => {
        expect(tokenUse({ 'last-activity-time': '2026-11-24T10:15:01Z' })).toMatch(/^Last used 2026-11-2[345] \d\d:\d\d:\d\d$/u);
    });
});
