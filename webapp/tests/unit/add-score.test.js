import { describe, expect, test } from 'vitest';
import { scoreReady } from '../../src/js/views/add-score.js';

describe('score submission readiness', () => {
    test('requires a valid visitor name and whole score', () => {
        expect(scoreReady('', '10', false)).toBe(false);
        expect(scoreReady('Player', 'x', false)).toBe(false);
        expect(scoreReady('Player', '10', false)).toBe(true);
    });

    test('uses the account name for signed-in players', () => {
        expect(scoreReady('', '0', true)).toBe(true);
        expect(scoreReady('', '', true)).toBe(false);
    });
});
