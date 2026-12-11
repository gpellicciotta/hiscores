/* Score submission: with a sharing link (`#/games/{{game-id}}?token={{token}}`) or as a signed-in user (`#/games/{{game-id}}/add-score`). */

import { attachForm } from '../../vendor/design/js/form.js';
import { button, h } from '../../vendor/design/js/dom-builders.js';
import { describeSubmitError, describeSubmitResult, localTimeToIso, parseScore, validatePlayerName } from '../format.js';
import { banner, fieldMarkup, gameNotFound, isUnknownGame, loadFailure, loading, show, signInNotice, viewHeader } from './common.js';

/** Return whether required score inputs are valid. */
export function scoreReady(player, score, signedIn) {
    return (signedIn || !validatePlayerName(player, true)) && !parseScore(score).error;
}

/**
 * Show the score form with a sharing link.
 * @param {object} context the view context
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
export function showTokenScore(context) {
    return showScoreForm(context, context.query.get('token'));
}

/**
 * Show the score form for a signed-in user who needs no sharing link.
 * @param {object} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showSignedInScore(context) {
    if (!context.app.user()) {
        context.root.replaceChildren(signInNotice(context, 'Sign in to add a score', 'Owners and administrators add scores to their games here. Players without an account use a sharing link.'));
        return undefined;
    }
    return showScoreForm(context, null);
}

/**
 * Show the score form of a game.
 * @param {{root: HTMLElement, params: Record<string, string>, api: Record<string, Function>, app: {user: () => object | null, startSignIn: (returnTo: string) => void}, win: Window}} context the view context
 * @param {string | null} token the add-score token of the sharing link, or null without one
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
function showScoreForm({ root, params, api, app, win }, token) {
    const id = params['game-id'];
    const doc = root.ownerDocument;
    let live = true;

    /** Load the game and show the form. */
    async function load() {
        root.replaceChildren(viewHeader('Submit a score'), loading('Loading the game…'));
        try {
            const game = await api.getGame(id);
            if (live) {
                render(game);
            }
        }
        catch (error) {
            if (live) {
                root.replaceChildren(...(isUnknownGame(error) ? gameNotFound() : [viewHeader('Submit a score'), loadFailure('The game', error, load)]));
            }
        }
    }

    /**
     * Show the form of a loaded game.
     * @param {object} game the game
     */
    function render(game) {
        const user = app.user();
        const leaderboard = `#/games/${encodeURIComponent(game.id)}`;
        const result = h('div', { 'data-result': '' });
        let scoreField = null;
        const form = h('form', { class: 'form score-form', novalidate: true });
        const player = fieldMarkup(doc, user
            ? { label: 'Player', name: 'player-name', hint: 'Your score is saved under your account name.' }
            : { label: 'Player name', name: 'player-name', hint: 'Shown on the leaderboard, up to 250 characters.' });
        if (user) {
            player.control.value = user.name?.trim() || user.email || '';
            player.control.readOnly = true;
        }
        const score = fieldMarkup(doc, { label: 'Score', name: 'score' });
        score.control.setAttribute('inputmode', 'numeric');
        score.control.setAttribute('autocomplete', 'off');
        const time = fieldMarkup(doc, { label: 'Achievement time', name: 'achievement-time', type: 'datetime-local', hint: 'Optional. Leave empty to use the time of submission.' });
        const submit = h('button', { class: 'button', type: 'submit' }, 'Submit score');
        const updateSubmit = () => {
            submit.disabled = !scoreReady(player.control.value, score.control.value, Boolean(user)); 
        };
        player.control.addEventListener('input', updateSubmit);
        score.control.addEventListener('input', updateSubmit);
        updateSubmit();
        form.append(player.element, score.element, time.element,
            h('div', { class: 'form__actions' }, h('a', { class: 'button button--secondary', href: leaderboard }, 'Cancel'), submit));
        const viaLink = token && !user
            ? banner(doc, 'info', 'You are submitting with a sharing link. Sign in to save the score under your account.',
                button('Sign in', () => app.startSignIn(win.location.hash), { kind: 'quiet' }))
            : null;

        /**
         * Send the score.
         * @param {{data: FormData}} submission the validated form
         */
        async function send({ data }) {
            const value = parseScore(String(data.get('score'))).value;
            const body = { score: value };
            if (!user) {
                body['player-name'] = String(data.get('player-name')).trim();
            }
            const achieved = localTimeToIso(String(data.get('achievement-time')));
            if (achieved) {
                body['achievement-time'] = achieved;
            }
            try {
                const answer = await api.submitScore(game.id, body, token ? { addScoreToken: token } : {});
                if (!live) {
                    return;
                }
                const { kept, text } = describeSubmitResult(answer, value);
                result.replaceChildren(banner(doc, kept ? 'success' : 'info', text, h('a', { class: 'button button--quiet', href: leaderboard }, 'View leaderboard')));
                score.control.value = '';
                updateSubmit();
                scoreField.clear();
                score.control.focus();
            }
            catch (error) {
                if (!live) {
                    return;
                }
                const { blocked, message } = describeSubmitError(error, { viaToken: Boolean(token) });
                result.replaceChildren(banner(doc, 'danger', message));
                if (blocked) {
                    for (const control of form.querySelectorAll('.field__control')) {
                        control.disabled = true;
                    }
                    submit.disabled = true;
                }
            }
        }

        show(root, viewHeader(game.name, 'Submit a score'), viaLink, result, form);
        const controller = attachForm(form, {
            onSubmit: send,
            busyMessage: 'Sending the score.',
            fields: {
                'player-name': { validate: value => (user ? null : validatePlayerName(value, true) || null) },
                score: { validate: value => parseScore(value).error ?? null }
            }
        });
        scoreField = controller.fields.get('score');
    }

    load();
    return () => {
        live = false;
    };
}
