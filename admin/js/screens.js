/* The screens of the Admin Console: their routes, titles, and the design-system screens and adapters behind them. */

import { createAdminChangelogScreen } from '../vendor/design/js/admin-changelog.js';
import { createAdminLogsScreen } from '../vendor/design/js/admin-logs.js';
import { createAdminOverviewScreen } from '../vendor/design/js/admin-overview.js';
import { createAdminSessionsScreen } from '../vendor/design/js/admin-sessions.js';
import { createAdminUsersScreen } from '../vendor/design/js/admin-users.js';
import { createAdapters } from './adapters.js';
import { createGamesScreen } from './games.js';

/** The sidebar order; the `users` screen also answers `#/users/{{user-id}}`. */
export const SCREENS = [
    { name: 'overview', title: 'Overview', icon: 'overview' },
    { name: 'users', title: 'Users', icon: 'people' },
    { name: 'games', title: 'Games', icon: 'lists' },
    { name: 'tokens', title: 'Tokens', icon: 'sessions' },
    { name: 'logs', title: 'Logs', icon: 'logs' },
    { name: 'changelog', title: 'Changelog', icon: 'note' }
];

const LOG_LEVELS = [['', 'All levels'], ['error', 'Error'], ['warning', 'Warning'], ['info', 'Info'], ['debug', 'Debug']];

/**
 * Build the screen registry of the admin console frame.
 * @param {object} options the options
 * @param {Record<string, Function>} options.api the API client, signed in through the console's own token
 * @returns {Array<{name: string, title: string, icon: string, mount: Function}>} the screens, in sidebar order
 */
export function createScreens({ api } = {}) {
    if (!api) {
        throw new TypeError('The screens need an API client.');
    }
    const adapters = createAdapters(api);
    const built = {
        overview: createAdminOverviewScreen({
            adapter: adapters.status,
            labels: {
                repository: 'Database',
                connected: 'Connected',
                loggedInSessions: 'Active sessions',
                repositoryDisconnected: 'The database is not connected. Users, games, scores, and tokens cannot load.'
            }
        }),
        users: createAdminUsersScreen({
            adapter: adapters.users,
            mode: 'server',
            realms: ['owner', 'admin'],
            showRealmEditor: false,
            labels: {
                realmLabel: 'Role',
                allRealms: 'All roles',
                colRealms: 'Roles',
                factRealms: 'Roles',
                savedEmailChanged: () => 'Changes saved.',
                markDeleteConfirmText: name => `Mark ${name} for deletion? The account, its games, and its scores are deleted for good after 30 days unless you restore it.`,
                factScheduledPurge: 'Marked for deletion at'
            }
        }),
        games: createGamesScreen({ adapter: adapters.games }),
        tokens: createAdminSessionsScreen({
            adapter: adapters.tokens,
            mode: 'server',
            types: ['session', 'add-score'],
            allowBulk: false,
            labels: {
                searchPlaceholder: 'User, game, or token ID',
                colUser: 'User or game',
                caption: size => `Session and add-score tokens, ${size} per page`
            }
        }),
        logs: createAdminLogsScreen({
            adapter: adapters.logs,
            levels: LOG_LEVELS
        }),
        changelog: createAdminChangelogScreen({
            adapter: adapters.changelog,
            labels: { empty: 'This server has no CHANGELOG.md.' }
        })
    };
    return SCREENS.map(({ name, title, icon }) => ({ ...built[name], name, title, icon }));
}
