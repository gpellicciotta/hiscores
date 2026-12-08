import { describe, expect, it } from 'vitest';
import { duplicateNameMessage, gameBody, isShrinking, pruneWarning, validateGame } from '../../src/js/views/game-editor.js';

const VALID = { name: 'Snake', description: '', 'score-count': '25' };

describe('validateGame', () => {
    it('accepts a valid game', () => {
        expect(validateGame(VALID)).toEqual({});
        expect(validateGame({ name: 'x'.repeat(100), description: 'y'.repeat(1000), 'score-count': '3' })).toEqual({});
        expect(validateGame({ ...VALID, 'score-count': '1000' })).toEqual({});
    });

    it('requires a name of 1 to 100 characters', () => {
        expect(validateGame({ ...VALID, name: '   ' }).name).toBe('Enter a name.');
        expect(validateGame({ ...VALID, name: 'x'.repeat(101) }).name).toBe('The name has at most 100 characters.');
    });

    it('limits the description to 1000 characters', () => {
        expect(validateGame({ ...VALID, description: 'y'.repeat(1001) }).description).toBe('The description has at most 1000 characters.');
    });

    it('requires a score count that is a whole number from 3 to 1000', () => {
        for (const bad of ['', '2', '1001', '2000', '12.5', 'abc', '1e2']) {
            expect(validateGame({ ...VALID, 'score-count': bad })['score-count']).toBe('Score count must be a whole number from 3 to 1000.');
        }
    });
});

describe('isShrinking', () => {
    it('is true only when the entered count is below the saved one', () => {
        expect(isShrinking(25, '10')).toBe(true);
        expect(isShrinking(25, '25')).toBe(false);
        expect(isShrinking(25, '100')).toBe(false);
    });

    it('is false for a missing saved count and for an entry that is not a number', () => {
        expect(isShrinking(null, '10')).toBe(false);
        expect(isShrinking(25, '')).toBe(false);
        expect(isShrinking(25, 'abc')).toBe(false);
    });

    it('is false for an entry below the lowest score count, which cannot be saved', () => {
        expect(isShrinking(25, '1')).toBe(false);
        expect(isShrinking(25, '2')).toBe(false);
        expect(isShrinking(25, '3')).toBe(true);
    });
});

describe('pruneWarning', () => {
    it('says that the lowest scores beyond the new top are removed for good', () => {
        expect(pruneWarning(10)).toBe('Saving keeps only the top 10 scores and removes the lowest ones. This cannot be undone.');
    });
});

describe('gameBody', () => {
    it('sends all given fields for a new game and leaves out an empty description', () => {
        expect(gameBody({ name: ' Snake ', description: ' ', 'score-count': '25' })).toEqual({ name: 'Snake', 'score-count': 25 });
        expect(gameBody({ name: 'Snake', description: 'Classic', 'score-count': '10' })).toEqual({ name: 'Snake', description: 'Classic', 'score-count': 10 });
    });

    it('sends only the changed fields of an edited game', () => {
        const saved = { name: 'Snake', description: 'Classic', 'score-count': 25 };
        expect(gameBody({ name: 'Snake', description: 'Classic', 'score-count': '10' }, saved)).toEqual({ 'score-count': 10 });
        expect(gameBody({ name: 'Snake 2', description: 'Classic', 'score-count': '25' }, saved)).toEqual({ name: 'Snake 2' });
        expect(gameBody({ name: 'Snake', description: 'Classic', 'score-count': '25' }, saved)).toEqual({});
    });

    it('clears the description with null', () => {
        const saved = { name: 'Snake', description: 'Classic', 'score-count': 25 };
        expect(gameBody({ name: 'Snake', description: '', 'score-count': '25' }, saved)).toEqual({ description: null });
        expect(gameBody({ name: 'Snake', description: '', 'score-count': '25' }, { ...saved, description: null })).toEqual({});
    });
});

describe('duplicateNameMessage', () => {
    it('names the taken game', () => {
        expect(duplicateNameMessage(' Pong ')).toBe('A game named Pong already exists.');
    });
});
