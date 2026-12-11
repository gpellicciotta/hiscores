import { describe, expect, it } from 'vitest';
import { addReason, keyAction, matchesGame } from '../../src/js/views/add-bar.js';

describe('game search and add', () => {
    it('filters names without regard to case or surrounding spaces', () => {
        expect(matchesGame({ name: 'Snake' }, ' nak ')).toBe(true);
        expect(matchesGame({ name: 'Snake' }, 'pong')).toBe(false);
    });

    it('explains blank and duplicate names', () => {
        expect(addReason(' ', false)).toBe('Enter a game name.');
        expect(addReason(' Snake ', true)).toBe('A game with this name already exists.');
        expect(addReason('snake', false)).toBe('');
    });

    it('uses Enter to add or search and Escape to clear', () => {
        expect(keyAction('Enter', false, false)).toBe('add');
        expect(keyAction('Enter', true, false)).toBe('search');
        expect(keyAction('Escape', false, false)).toBe('clear');
        expect(keyAction('Enter', false, true)).toBe('');
    });
});
