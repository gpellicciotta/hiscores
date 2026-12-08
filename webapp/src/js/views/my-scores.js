/* My scores (`#/my-scores`): the scores of the signed-in user, grouped by game with the best rank first. */

import { button, dataTable, emptyState, h } from '../../vendor/design/js/dom-builders.js';
import { formatDate, formatScore, groupByGame } from '../format.js';
import { loadFailure, loading, show, signInNotice, viewHeader } from './common.js';

/**
 * Describe how many scores the user has.
 * @param {number} scores the number of scores
 * @param {number} games the number of games
 * @param {boolean} more whether more scores can be loaded
 * @returns {string} for example `4 scores in 3 games · grouped by game, best rank first`
 */
function describeTotals(scores, games, more) {
    const count = `${scores} ${scores === 1 ? 'score' : 'scores'} in ${games} ${games === 1 ? 'game' : 'games'}`;
    return `${count}${more ? ' so far' : ''} · grouped by game, best rank first`;
}

/**
 * Build the section of one game.
 * @param {{gameId: number, gameName: string, scores: object[]}} group the scores of the game
 * @returns {HTMLElement} the section
 */
function gameSection(group) {
    const rows = group.scores.map(score => h('tr', { 'data-score-id': score.id },
        h('td', { class: 'table__numeric' }, `#${score.rank}`),
        h('td', { class: 'table__numeric' }, formatScore(score.score)),
        h('td', {}, formatDate(score['achievement-time']))));
    return h('section', { 'aria-label': group.gameName },
        h('h2', {}, h('a', { href: `#/games/${encodeURIComponent(group.gameId)}` }, group.gameName)),
        dataTable(`${group.gameName} scores`, [{ label: 'Rank', numeric: true }, { label: 'Score', numeric: true }, 'Achieved'], rows));
}

/**
 * Show the scores of the signed-in user.
 * @param {{root: HTMLElement, api: Record<string, Function>, app: {user: () => object | null}}} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showMyScores(context) {
    const { root, api, app } = context;
    if (!app.user()) {
        root.replaceChildren(signInNotice(context, 'Sign in to see your scores', 'Scores you submit while signed in appear here.'));
        return undefined;
    }
    let live = true;
    let scores = [];

    /**
     * Load a page of scores and show everything loaded so far.
     * @param {string | null} bookmark the end bookmark of the page loaded last, or null for the first page
     */
    async function load(bookmark) {
        if (bookmark === null) {
            scores = [];
            root.replaceChildren(viewHeader('My scores'), loading('Loading your scores…'));
        }
        try {
            const page = await api.listUserScores('me', bookmark === null ? { page: 'first' } : { page: 'next', 'page-bookmark': bookmark });
            if (!live) {
                return;
            }
            scores = [...scores, ...page.elements];
            render(page['end-bookmark']);
        }
        catch (error) {
            if (live) {
                const failure = loadFailure('Your scores', error, () => load(bookmark));
                if (bookmark === null) {
                    root.replaceChildren(viewHeader('My scores'), failure);
                }
                else {
                    root.append(failure);
                }
            }
        }
    }

    /**
     * Show the scores loaded so far.
     * @param {string | null} next the bookmark of the next page, or null on the last page
     */
    function render(next) {
        if (scores.length === 0) {
            root.replaceChildren(viewHeader('My scores'), emptyState('Scores you submit while signed in appear here.',
                h('a', { class: 'button', href: '#/' }, 'Browse games'), { icon: 'status-completed', title: 'No scores yet' }));
            return;
        }
        const groups = groupByGame(scores);
        show(root, viewHeader('My scores', describeTotals(scores.length, groups.length, next !== null)),
            ...groups.map(gameSection),
            next === null ? null : button('Load more', () => load(next)));
    }

    load(null);
    return () => {
        live = false;
    };
}
