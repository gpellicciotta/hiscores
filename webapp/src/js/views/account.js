/* Account (`#/account`): the profile with its time zone, the theme, sign out, and marking the account for deletion. */

import { attachThemeSwitch } from '../../vendor/design/js/theme-switch.js';
import { button, errorBanner, h, inlineConfirm } from '../../vendor/design/js/dom-builders.js';
import { banner, loadFailure, loading, viewHeader } from './common.js';

/** The recovery period of a marked account, in days (docs/specs/rest-api-spec.md, Update a User). */
const RECOVERY_DAYS = 30;
const DAY_MS = 24 * 60 * 60 * 1000;

/**
 * List the Settings cards in display and DOM order: Account first, then Appearance, and the Danger zone last.
 * @param {{'deletion-time'?: string | null} | null} [user] the account, or null for a visitor
 * @returns {string[]} the card titles; visitors and accounts marked for deletion get no Danger zone
 */
export function settingsCardNames(user = null) {
    return user && !isMarkedForDeletion(user) ? ['Account', 'Appearance', 'Danger zone'] : ['Account', 'Appearance'];
}

/** Whether a changed profile can be saved. */
export function canSaveProfile(saved, chosen, marked) {
    return !marked && chosen !== saved;
}

/**
 * Tell whether a value is an IANA time zone this browser knows.
 * @param {unknown} zone the value
 * @returns {boolean} true for a zone such as `Europe/Amsterdam` or `UTC`
 */
export function isValidTimeZone(zone) {
    if (typeof zone !== 'string' || zone.trim() === '') {
        return false;
    }
    try {
        new Intl.DateTimeFormat('en', { timeZone: zone });
        return true;
    }
    catch {
        return false;
    }
}

/**
 * List the zones to choose from: UTC first, then the zones of the browser sorted, and the current zone when the browser lacks it.
 * @param {string} [current] the zone of the account
 * @returns {string[]} the zone names without duplicates
 */
export function timeZoneChoices(current = 'UTC') {
    const known = typeof Intl.supportedValuesOf === 'function' ? Intl.supportedValuesOf('timeZone') : [];
    const zones = new Set(['UTC', ...known.toSorted()]);
    if (isValidTimeZone(current)) {
        zones.add(current);
    }
    return [...zones];
}

/**
 * Tell whether an account is marked for deletion.
 * @param {{'deletion-time'?: string | null} | null} user the account
 * @returns {boolean} true when it has a deletion time
 */
export function isMarkedForDeletion(user) {
    return Boolean(user?.['deletion-time']);
}

/**
 * Compute the day a marked account is removed.
 * @param {string | null | undefined} deletionTime the ISO time the account was marked
 * @returns {string} the UTC day as `YYYY-MM-DD`, or an empty text for a missing or malformed time
 */
export function removalDate(deletionTime) {
    const marked = Date.parse(deletionTime ?? '');
    return Number.isNaN(marked) ? '' : new Date(marked + RECOVERY_DAYS * DAY_MS).toISOString().slice(0, 10);
}

/**
 * Describe a failed account change for people.
 * @param {{status: number, code: string}} error the API error
 * @param {string} what what was attempted, such as `Your profile could not be saved`
 * @returns {string} the message
 */
function failureText(error, what) {
    if (error.status === 0) {
        return 'The server cannot be reached. Check your connection and try again.';
    }
    if (error.code === 'own-admin-account') {
        return 'An administrator cannot mark their own account for deletion.';
    }
    return `${what}. Try again.`;
}

/**
 * Build a card with a title.
 * @param {string} title the title
 * @param {...unknown} children the content
 * @returns {HTMLElement} the card
 */
function card(title, ...children) {
    const id = `account-${title.toLowerCase().replaceAll(' ', '-')}`;
    return h('section', { class: 'card', 'aria-labelledby': id }, h('h2', { class: 'card__title', id }, title), ...children);
}

/**
 * Build the theme switch.
 * @param {string} appName the app name that isolates the stored theme
 * @returns {HTMLElement} the switch
 */
function themeSwitch(appName) {
    const option = (value, label) => h('label', { class: 'segmented__option' }, h('input', { type: 'radio', name: 'theme', value, checked: value === 'system' }), label);
    const element = h('fieldset', { class: 'segmented', 'data-theme-switch': '' },
        h('legend', { class: 'segmented__legend' }, 'Theme'),
        h('div', { class: 'segmented__options' }, option('system', 'System'), option('light', 'Light'), option('dark', 'Dark')));
    attachThemeSwitch(element, { appName });
    return element;
}

/**
 * Show the account of the signed-in user.
 * @param {{root: HTMLElement, api: Record<string, Function>, app: object, win: Window, appName: string, toaster: {show: Function}}} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showAccount(context) {
    const { root, api, app, appName, toaster, win } = context;
    if (!app.user()) {
        const cards = {
            Account: () => card('Account', h('p', {}, 'Not signed in. Sign in to create games, track your scores, and set your time zone.'),
                h('div', { class: 'card__actions' }, button('Sign in', () => app.startSignIn(win.location.hash || '#/settings'), { kind: 'primary' }))),
            Appearance: () => card('Appearance', themeSwitch(appName))
        };
        root.replaceChildren(viewHeader('Settings'), h('div', { class: 'account-cards', 'data-account-cards': '' },
            settingsCardNames(null).map(name => cards[name]())));
        return undefined;
    }
    let live = true;
    let problem = null;
    let current = null;

    /** Load the account from the server and show it. */
    async function load() {
        root.replaceChildren(viewHeader('Settings'), loading('Loading your account…'));
        try {
            render(await api.getUser('me'));
        }
        catch (error) {
            if (live) {
                root.replaceChildren(viewHeader('Settings'), loadFailure('Your account', error, load));
            }
        }
    }

    /**
     * Send one account change and show the answer.
     * @param {object} body the body of `PUT /api/users/me`
     * @param {string} failure what to say when it fails
     * @param {(user: object) => void} [after] runs once the change is saved
     * @param {string | null} [chosen] the time zone the user picked, kept in the form when the change fails
     * @returns {Promise<void>} resolves when the view shows the outcome
     */
    async function change(body, failure, after = () => {}, chosen = null) {
        try {
            const user = await api.updateUser('me', body);
            if (!live) {
                return;
            }
            problem = null;
            app.updateUser(user);
            render(user);
            after(user);
        }
        catch (error) {
            if (live) {
                problem = failureText(error, failure);
                render(current, chosen);
            }
        }
    }

    /**
     * Show the cards for an account.
     * @param {object} user the account as the server has it
     * @param {string | null} [chosen] a time zone picked but not saved, shown in the form instead of the saved one
     */
    function render(user, chosen = null) {
        current = user;
        const marked = isMarkedForDeletion(user);
        const zone = h('select', { class: 'field__control', id: 'account-time-zone', name: 'timezone', disabled: marked },
            timeZoneChoices(user.timezone).map(name => h('option', { value: name, selected: name === (user.timezone ?? 'UTC') }, name)));
        const save = h('button', { class: 'button', type: 'submit', disabled: true }, 'Save profile');
        zone.value = chosen ?? user.timezone ?? 'UTC';
        save.disabled = !canSaveProfile(user.timezone ?? 'UTC', zone.value, marked);
        zone.addEventListener('change', () => {
            save.disabled = !canSaveProfile(user.timezone ?? 'UTC', zone.value, marked);
        });
        const form = h('form', { class: 'form', novalidate: true },
            readonlyField('account-name', 'Name', user.name, 'Managed in your Auth account.'),
            readonlyField('account-email', 'Email', user.email, ''),
            h('div', { class: 'field' },
                h('label', { class: 'field__label', for: 'account-time-zone' }, 'Time zone'),
                zone,
                h('p', { class: 'field__hint' }, 'Times are shown in this zone.')),
            h('div', { class: 'form__actions' }, save));
        form.addEventListener('submit', event => {
            event.preventDefault();
            if (!isValidTimeZone(zone.value)) {
                return;
            }
            save.disabled = true;
            change({ timezone: zone.value }, 'Your profile could not be saved', () => toaster.show('Profile saved.'), zone.value);
        });
        const cards = {
            Account: () => card('Account', form, h('hr', { class: 'settings-divider' }),
                h('p', {}, 'Signed in for up to 30 days on this device.'),
                h('div', { class: 'card__actions' }, button('Sign out', () => app.signOut(), { kind: 'secondary' }))),
            Appearance: () => card('Appearance', themeSwitch(appName)),
            'Danger zone': dangerZone
        };
        root.replaceChildren(...[
            viewHeader('Settings'),
            marked ? banner(root.ownerDocument, 'warning', `Your account is marked for deletion and will be removed on ${removalDate(user['deletion-time'])}.`,
                button('Undo deletion', () => change({ 'undo-delete': true }, 'The deletion could not be undone'), { kind: 'quiet' })) : null,
            problem ? errorBanner(problem) : null,
            h('div', { class: 'account-cards', 'data-account-cards': '' }, settingsCardNames(user).map(name => cards[name]()))
        ].filter(Boolean));
    }

    /**
     * Build the Danger zone with its confirmation.
     * @returns {HTMLElement} the section
     */
    function dangerZone() {
        const trigger = button('Delete account', () => {}, { kind: 'primary', danger: true });
        const confirm = inlineConfirm(trigger, {
            label: 'Mark your account for deletion?',
            text: 'Mark your account for deletion?',
            confirmLabel: 'Mark for deletion',
            onConfirm: () => change({ delete: true }, 'Your account could not be marked for deletion')
        });
        return h('section', { class: 'danger-zone', 'aria-labelledby': 'account-danger-zone' },
            h('h2', { class: 'card__title', id: 'account-danger-zone' }, 'Danger zone'),
            h('p', {}, `Marks your account for deletion. You have ${RECOVERY_DAYS} days to undo it before the account is removed with your games and scores.`),
            h('div', { class: 'danger-zone__actions' }, confirm));
    }

    load();
    return () => {
        live = false;
    };
}

/**
 * Build a read-only field.
 * @param {string} id the control id
 * @param {string} label the label
 * @param {string} value the value
 * @param {string} hint the hint below the control, or an empty text
 * @returns {HTMLElement} the field
 */
function readonlyField(id, label, value, hint) {
    return h('div', { class: 'field' },
        h('label', { class: 'field__label', for: id }, label),
        h('input', { class: 'field__control', id, type: 'text', value, readonly: true }),
        hint ? h('p', { class: 'field__hint' }, hint) : null);
}
