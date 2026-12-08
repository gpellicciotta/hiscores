import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';
import { parseRoute } from '../../vendor/design/js/admin-console.js';
import { SCREENS, createScreens } from '../../js/screens.js';

/**
 * Create a stand-in for the API client that no screen calls while it is only being built.
 * @returns {Record<string, Function>} the client
 */
const fakeApi = () => new Proxy({}, { get: () => () => Promise.resolve(null) });

describe('SCREENS', () => {
    it('lists the routes of the admin specification in sidebar order', () => {
        expect(SCREENS.map(screen => screen.name)).toEqual(['overview', 'users', 'games', 'tokens', 'logs', 'changelog']);
        const spec = readFileSync('../docs/specs/admin-spec.md', 'utf8');
        for (const { name } of SCREENS) {
            expect(spec).toContain(`#/${name}`);
        }
    });
});

describe('createScreens', () => {
    it('builds one screen per route, in sidebar order, each with the title and icon of its entry', () => {
        const screens = createScreens({ api: fakeApi() });
        expect(screens.map(({ name, title, icon }) => ({ name, title, icon }))).toEqual(SCREENS.map(({ name, title, icon }) => ({ name, title, icon })));
        for (const screen of screens) {
            expect(screen.mount).toBeTypeOf('function');
        }
    });

    it('routes a user id to the users screen and an unknown or empty route to the overview', () => {
        const screens = createScreens({ api: fakeApi() });
        expect(parseRoute('#/users/42', screens, 'overview')).toEqual({ name: 'users', id: '42' });
        expect(parseRoute('#/nowhere', screens, 'overview').name).toBe('overview');
        expect(parseRoute('', screens, 'overview').name).toBe('overview');
    });

    it('needs an API client', () => {
        expect(() => createScreens()).toThrow(TypeError);
    });
});
