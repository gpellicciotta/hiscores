import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';
import { parseRoute } from '../../vendor/design/js/admin-console.js';
import { SCREENS, createScreens } from '../../js/screens.js';

describe('SCREENS', () => {
    it('lists the routes of the admin specification in sidebar order', () => {
        expect(SCREENS.map(screen => screen.name)).toEqual(['overview', 'users', 'games', 'tokens', 'logs', 'changelog']);
        const spec = readFileSync('../docs/specs/admin-spec.md', 'utf8');
        for (const { name } of SCREENS) {
            expect(spec).toContain(`#/${name}`);
        }
    });

    it('routes a user id to the users screen and an unknown or empty route to the overview', () => {
        const screens = createScreens();
        expect(parseRoute('#/users/42', screens, 'overview')).toEqual({ name: 'users', id: '42' });
        expect(parseRoute('#/nowhere', screens, 'overview').name).toBe('overview');
        expect(parseRoute('', screens, 'overview').name).toBe('overview');
    });
});

describe('createScreens', () => {
    /**
     * Mount a screen against a recording stand-in for the console's DOM builders.
     * @param {string} name the screen name
     * @param {{id: string | null}} route the route
     * @returns {{text: string, options: object, view: object}} what the screen asked the builders to show
     */
    function mount(name, route) {
        const shown = {};
        const view = {};
        const dom = {
            setChildren: (target, child) => {
                shown.view = target;
                shown.child = child;
            },
            emptyState: (text, action, options) => ({ text, action, options })
        };
        const result = createScreens().find(screen => screen.name === name).mount(view, { dom }, route);
        return { text: shown.child.text, options: shown.child.options, view: shown.view, view_: view, result };
    }

    it('shows an honest placeholder that names what the screen will hold', () => {
        const { text, options, view, view_: expected } = mount('logs', { name: 'logs', id: null });
        expect(view).toBe(expected);
        expect(text).toContain('Recent server log entries');
        expect(options).toMatchObject({ title: 'Not built yet', icon: 'logs', 'data-admin-placeholder': 'logs' });
    });

    it('names the selected user on the users screen', () => {
        expect(mount('users', { name: 'users', id: '42' }).text).toContain('Selected user: 42.');
        expect(mount('users', { name: 'users', id: null }).text).not.toContain('Selected user');
    });
});
