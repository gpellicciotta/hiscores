import { describe, expect, it } from 'vitest';
import { describeReleaseStatus, formatStatusSummary, formatVersion, groupEntriesByCategory, latestReleasedVersion } from '../../src/js/views/help.js';

describe('groupEntriesByCategory', () => {
    it('groups entries by category in order of first appearance', () => {
        const entries = [
            { category: 'FrontEnd', text: 'Added the Help view.' },
            { category: 'BackEnd', text: 'Added the changelog route.' },
            { category: 'FrontEnd', text: 'Added the Inbox view.' },
            { category: 'DevOps', text: 'Fixed the release script.' }
        ];
        expect(groupEntriesByCategory(entries)).toEqual([
            {
                category: 'FrontEnd',
                entries: [
                    { category: 'FrontEnd', text: 'Added the Help view.' },
                    { category: 'FrontEnd', text: 'Added the Inbox view.' }
                ]
            },
            {
                category: 'BackEnd',
                entries: [{ category: 'BackEnd', text: 'Added the changelog route.' }]
            },
            {
                category: 'DevOps',
                entries: [{ category: 'DevOps', text: 'Fixed the release script.' }]
            }
        ]);
    });

    it('falls back to Other when a category is missing or blank and trims surrounding spaces', () => {
        const entries = [
            { category: '  FrontEnd  ', text: 'First change.' },
            { category: '', text: 'Uncategorized change.' },
            { category: null, text: 'Another uncategorized change.' },
            { text: 'Missing category field.' },
            { category: 'FrontEnd', text: 'Second frontend change.' }
        ];
        expect(groupEntriesByCategory(entries)).toEqual([
            {
                category: 'FrontEnd',
                entries: [
                    { category: 'FrontEnd', text: 'First change.' },
                    { category: 'FrontEnd', text: 'Second frontend change.' }
                ]
            },
            {
                category: 'Other',
                entries: [
                    { category: 'Other', text: 'Uncategorized change.' },
                    { category: 'Other', text: 'Another uncategorized change.' },
                    { category: 'Other', text: 'Missing category field.' }
                ]
            }
        ]);
    });

    it('returns an empty list for empty or non-array inputs', () => {
        expect(groupEntriesByCategory([])).toEqual([]);
        expect(groupEntriesByCategory(null)).toEqual([]);
        expect(groupEntriesByCategory(undefined)).toEqual([]);
    });
});

describe('formatVersion', () => {
    it('adds a leading v to numeric versions and keeps an existing prefix', () => {
        expect(formatVersion('0.1.2-pre')).toBe('v0.1.2-pre');
        expect(formatVersion('0.1.0')).toBe('v0.1.0');
        expect(formatVersion('v0.1.1')).toBe('v0.1.1');
    });

    it('returns an empty text for missing or blank versions', () => {
        expect(formatVersion('')).toBe('');
        expect(formatVersion(null)).toBe('');
        expect(formatVersion(undefined)).toBe('');
    });
});

describe('formatStatusSummary', () => {
    it('shows the version and formatted build date', () => {
        expect(formatStatusSummary({ version: '0.1.2', 'build-time': '2026-12-08T10:15:00Z' }, 'UTC')).toBe('Version 0.1.2 · Built Dec 8, 2026');
    });

    it('strips a leading v and omits an unknown or missing build date', () => {
        expect(formatStatusSummary({ version: 'v0.1.2-pre', 'build-time': 'unknown' })).toBe('Version 0.1.2-pre');
        expect(formatStatusSummary({ version: '0.1.2', 'build-time': null })).toBe('Version 0.1.2');
        expect(formatStatusSummary({ version: '0.1.2' })).toBe('Version 0.1.2');
    });

    it('returns an empty text without a version', () => {
        expect(formatStatusSummary(null)).toBe('');
        expect(formatStatusSummary({})).toBe('');
    });
});

describe('describeReleaseStatus', () => {
    it('maps each documented changelog status to its label, icon, and danger flag', () => {
        expect(describeReleaseStatus('released')).toEqual({ status: 'released', label: 'Released', icon: 'check', danger: false });
        expect(describeReleaseStatus('in-development')).toEqual({ status: 'in-development', label: 'In development', icon: 'clock', danger: false });
        expect(describeReleaseStatus('frozen')).toEqual({ status: 'frozen', label: 'Frozen', icon: 'more', danger: false });
        expect(describeReleaseStatus('broken')).toEqual({ status: 'broken', label: 'Broken', icon: 'alert', danger: true });
    });

    it('falls back cleanly for an unknown status', () => {
        expect(describeReleaseStatus('archived')).toEqual({ status: 'archived', label: 'Archived', icon: 'more', danger: false });
    });
});

describe('latestReleasedVersion', () => {
    it('picks the newest release whose status is released', () => {
        const releases = [
            { version: '0.1.2-pre', status: 'in-development', date: null, entries: [] },
            { version: '0.1.1', status: 'released', date: '2026-12-08', entries: [] },
            { version: '0.1.0', status: 'released', date: '2026-12-01', entries: [] }
        ];
        expect(latestReleasedVersion(releases)).toBe('0.1.1');
    });

    it('returns null when no release is marked released', () => {
        expect(latestReleasedVersion([{ version: '0.1.0-pre', status: 'in-development', date: null, entries: [] }])).toBeNull();
        expect(latestReleasedVersion([])).toBeNull();
    });
});
