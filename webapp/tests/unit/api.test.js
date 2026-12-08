import { describe, expect, it } from 'vitest';
import { describeStatus, fetchStatus } from '../../src/js/api.js';

const payload = { status: 'ok', version: '0.1.0-pre', 'uptime-seconds': 3, database: { status: 'up' } };

describe('fetchStatus', () => {
    it('requests /api/status as JSON and returns the payload', async () => {
        const calls = [];
        const fetchImpl = async (url, options) => {
            calls.push({ url, options });
            return { ok: true, status: 200, json: async () => payload };
        };
        expect(await fetchStatus(fetchImpl)).toEqual(payload);
        expect(calls).toEqual([{ url: '/api/status', options: { headers: { Accept: 'application/json' } } }]);
    });

    it('rejects when the server answers an error status', async () => {
        const fetchImpl = async () => ({ ok: false, status: 503, json: async () => ({}) });
        await expect(fetchStatus(fetchImpl)).rejects.toThrow('The server answered 503');
    });
});

describe('describeStatus', () => {
    it('names the version, the status, and the database', () => {
        expect(describeStatus(payload)).toBe('Server v0.1.0-pre is ok; database up.');
    });
});
