import { describe, expect, it } from 'vitest';
import { matchRoute, parseHash } from '../../src/js/router.js';

describe('parseHash', () => {
    it('splits the path from the query', () => {
        const route = parseHash('#/games/2?token=a%20b&x=1');
        expect(route.path).toBe('/games/2');
        expect(route.query.get('token')).toBe('a b');
        expect(route.query.get('x')).toBe('1');
    });

    it('treats an empty hash as the root', () => {
        expect(parseHash('').path).toBe('/');
        expect(parseHash('#').path).toBe('/');
        expect(parseHash('#/').path).toBe('/');
    });

    it('drops a trailing slash', () => {
        expect(parseHash('#/games/').path).toBe('/games');
    });
});

describe('matchRoute', () => {
    const routes = [
        { pattern: '/', name: 'dashboard' },
        { pattern: '/games/new', name: 'new' },
        { pattern: '/games/{{game-id}}', name: 'leaderboard' },
        { pattern: '/games/{{game-id}}/tokens', name: 'tokens' }
    ];

    it('matches a fixed path', () => {
        expect(matchRoute(routes, '/')).toEqual({ route: routes[0], params: {} });
    });

    it('prefers the first matching pattern', () => {
        expect(matchRoute(routes, '/games/new').route.name).toBe('new');
    });

    it('extracts placeholders', () => {
        expect(matchRoute(routes, '/games/12/tokens')).toEqual({ route: routes[3], params: { 'game-id': '12' } });
    });

    it('decodes placeholder values', () => {
        expect(matchRoute(routes, '/games/a%20b').params).toEqual({ 'game-id': 'a b' });
    });

    it('answers null when nothing matches', () => {
        expect(matchRoute(routes, '/nowhere')).toBeNull();
        expect(matchRoute(routes, '/games/1/2/3')).toBeNull();
    });
});
