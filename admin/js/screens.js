/* The screens of the Admin Console: their routes, titles, and what each will show. */

/**
 * The sidebar order. `planned` says what the screen will show once it is built; every screen below is a placeholder until then.
 * The `users` screen also answers `#/users/{{user-id}}`.
 */
export const SCREENS = [
    { name: 'overview', title: 'Overview', icon: 'overview', planned: 'Server status, uptime, version, environment, database, and active sessions.' },
    { name: 'users', title: 'Users', icon: 'people', planned: 'Every account with its roles, last activity, and state, and a panel to edit, mark for deletion, or delete one.' },
    { name: 'games', title: 'Games', icon: 'lists', planned: 'The games of all owners with their score counts and add-score tokens.' },
    { name: 'tokens', title: 'Tokens', icon: 'sessions', planned: 'Active and expired session and add-score tokens, with revocation.' },
    { name: 'logs', title: 'Logs', icon: 'logs', planned: 'Recent server log entries, filtered by level and text.' },
    { name: 'changelog', title: 'Changelog', icon: 'note', planned: 'The releases of CHANGELOG.md, newest first.' }
];

/**
 * Build the screen registry of the admin console frame, each screen showing a placeholder for what it will hold.
 * @returns {Array<{name: string, title: string, icon: string, mount: Function}>} the screens
 */
export function createScreens() {
    return SCREENS.map(({ name, title, icon, planned }) => ({
        name,
        title,
        icon,
        mount: (view, ctx, route) => {
            const selected = route.id ? ` Selected user: ${route.id}.` : '';
            ctx.dom.setChildren(view, ctx.dom.emptyState(`This screen will show: ${planned}${selected}`, null, {
                icon,
                title: 'Not built yet',
                'data-admin-placeholder': name
            }));
            return null;
        }
    }));
}
