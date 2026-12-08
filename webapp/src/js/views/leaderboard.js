/* Leaderboard (`#/games/{{game-id}}`): the ranked top scores of a game, with a choice of how many to show. */

import { dataTable, emptyState, h, select } from '../../vendor/design/js/dom-builders.js';
import { canManageGame, formatDate, formatScore } from '../format.js';
import { gameNotFound, isUnknownGame, loadFailure, loading, show, viewHeader } from './common.js';

const SIZES = [10, 25, 100];

/**
 * List the sizes the Show list offers: the usual ones below the size of the game, then the size itself.
 * @param {number} scoreCount the number of scores the game keeps
 * @returns {number[]} the sizes, smallest first
 */
export function sizesFor(scoreCount) {
    return [...SIZES.filter(size => size < scoreCount), scoreCount];
}

/**
 * Build the table of ranked scores.
 * @param {string} gameName the name of the game
 * @param {object[]} scores the scores, best first
 * @returns {HTMLElement} the table in its frame
 */
function scoreTable(gameName, scores) {
    const columns = [{ label: 'Rank', numeric: true }, 'Player', { label: 'Score', numeric: true }, 'Achieved'];
    const rows = scores.map(score => h('tr', { 'data-score-id': score.id },
        h('td', { class: 'table__numeric' }, String(score.rank)),
        h('td', {}, score['player-name']),
        h('td', { class: 'table__numeric' }, formatScore(score.score)),
        h('td', {}, formatDate(score['achievement-time']))));
    return dataTable(`${gameName} leaderboard`, columns, rows);
}

/**
 * Show the leaderboard of a game.
 * @param {{root: HTMLElement, params: Record<string, string>, api: Record<string, Function>, app: {user: () => object | null}}} context the view context
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
export function showLeaderboard({ root, params, api, app }) {
    const id = params['game-id'];
    let sequence = 0;

    /** Load the game, then its scores, and show them. */
    async function loadGame() {
        const mine = ++sequence;
        root.replaceChildren(viewHeader('Leaderboard'), loading('Loading the leaderboard…'));
        let game;
        try {
            game = await api.getGame(id);
        }
        catch (error) {
            if (mine === sequence) {
                root.replaceChildren(...(isUnknownGame(error) ? gameNotFound() : [viewHeader('Leaderboard'), loadFailure('The game', error, loadGame)]));
            }
            return;
        }
        if (mine !== sequence) {
            return;
        }
        showGame(game);
    }

    /**
     * Show a loaded game with its scores.
     * @param {object} game the game
     */
    function showGame(game) {
        const manage = canManageGame(app.user(), game);
        const details = [`Top ${game['score-count']}`, game.description, game['owner-name'] ? `by ${game['owner-name']}` : null].filter(Boolean).join(' · ');
        const body = h('div', { 'data-scores': '' });
        const sizes = sizesFor(game['score-count']);
        const limit = select(sizes.map(size => [String(size), `Top ${size}`]), String(game['score-count']), { id: 'score-limit' });
        limit.addEventListener('change', () => loadScores(game, body, Number(limit.value), manage));
        show(root,
            viewHeader(game.name, details),
            manage ? h('div', { class: 'form__actions' }, h('a', { class: 'button', href: `#/games/${encodeURIComponent(game.id)}/add-score` }, 'Add score')) : null,
            h('div', { class: 'toolbar', role: 'search', 'aria-label': 'Leaderboard size' },
                h('div', { class: 'field' }, h('label', { class: 'field__label', for: 'score-limit' }, 'Show'), limit)),
            body);
        loadScores(game, body, game['score-count'], manage);
    }

    /**
     * Load the top scores of a game and show them.
     * @param {object} game the game
     * @param {HTMLElement} body the area for the scores
     * @param {number} size how many scores to ask for
     * @param {boolean} manage whether the user may add scores
     */
    async function loadScores(game, body, size, manage) {
        const mine = ++sequence;
        body.replaceChildren(loading('Loading scores…'));
        try {
            const scores = await api.listScores(game.id, { limit: size });
            if (mine !== sequence) {
                return;
            }
            if (scores.length === 0) {
                show(body, emptyState('Scores appear here as soon as the first one is submitted.',
                    manage ? h('a', { class: 'button', href: `#/games/${encodeURIComponent(game.id)}/add-score` }, 'Add score') : null, { icon: 'note', title: 'No scores yet' }));
                return;
            }
            show(body, scoreTable(game.name, scores),
                manage ? null : h('p', { class: 'app-footer' }, 'Have a sharing link for this game? Open it to submit a score.'));
        }
        catch (error) {
            if (mine === sequence) {
                body.replaceChildren(loadFailure('The scores', error, () => loadScores(game, body, size, manage)));
            }
        }
    }

    loadGame();
    return () => {
        sequence++;
    };
}
