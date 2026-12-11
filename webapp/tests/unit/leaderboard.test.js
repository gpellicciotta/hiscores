import { describe, expect, it } from 'vitest';
import { canDeleteScore, leaderboardActions } from '../../src/js/views/leaderboard.js';

describe('leaderboard permissions', () => {
    const game = { id: 2, 'owner-id': 3, 'score-count': 25 };
    const score = { 'player-id': 4 };
    it('offers deletion only to administrators and the submitting player', () => {
        expect(canDeleteScore(null, score)).toBe(false);
        expect(canDeleteScore({ id: 3 }, score)).toBe(false);
        expect(canDeleteScore({ id: 4 }, score)).toBe(true);
        expect(canDeleteScore({ id: 5, realms: ['admin'] }, score)).toBe(true);
    });
    it('offers management actions only to managers and sizes to everyone', () => {
        expect(leaderboardActions(null, game).map(item => item.label)).toEqual(['Show top 10', 'Show top 25']);
        expect(leaderboardActions({ id: 3 }, game).map(item => item.label)).toEqual(['Edit game', 'Sharing tokens', 'Add score', 'Show top 10', 'Show top 25']);
        expect(leaderboardActions({ id: 5, realms: ['admin'] }, game)).toHaveLength(5);
    });
});
