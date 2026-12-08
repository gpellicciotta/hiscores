import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { dirname, extname, isAbsolute, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';

// Mirrors the server: the Admin Console answers under /admin, and the web app, which holds the shared modules, answers everywhere else.
const adminRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const webappRoot = resolve(adminRoot, '../webapp/src');
export const PREFIX = '/admin';
const types = {
    '.html': 'text/html; charset=utf-8',
    '.js': 'text/javascript; charset=utf-8',
    '.mjs': 'text/javascript; charset=utf-8',
    '.css': 'text/css; charset=utf-8',
    '.json': 'application/json',
    '.svg': 'image/svg+xml',
    '.png': 'image/png',
    '.ico': 'image/x-icon',
    '.webmanifest': 'application/manifest+json',
    '.woff2': 'font/woff2'
};

export function contentType(path) {
    return types[extname(path)] || 'application/octet-stream';
}

/**
 * Map a request path to a file below one of the roots.
 * @param {string} url the request URL
 * @param {{admin?: string, webapp?: string}} [roots] the roots, replaceable in tests
 * @returns {{path: string, fallback: string | null} | null} the file, and the page for an unknown extensionless route; null when the path leaves its root
 */
export function resolveRequest(url, { admin = adminRoot, webapp = webappRoot } = {}) {
    try {
        const pathname = decodeURIComponent(url.split('?')[0]);
        if (pathname.includes('\0')) {
            return null;
        }
        const underAdmin = pathname === PREFIX || pathname.startsWith(`${PREFIX}/`);
        const root = underAdmin ? admin : webapp;
        const local = underAdmin ? pathname.slice(PREFIX.length) : pathname;
        const target = resolve(root, `.${local === '' || local.endsWith('/') ? `${local || '/'}index.html` : local}`);
        const outside = relative(root, target);
        if (outside.startsWith('..') || isAbsolute(outside)) {
            return null;
        }
        return { path: target, fallback: underAdmin && !extname(pathname) ? resolve(admin, 'index.html') : null };
    }
    catch {
        return null;
    }
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
    const { values } = parseArgs({ options: { port: { type: 'string', default: '4174' } } });
    const port = Number(values.port);
    if (!Number.isInteger(port) || port < 1 || port > 65535) {
        console.error('Port must be an integer from 1 through 65535.');
        process.exitCode = 2;
    }
    else {
        const server = createServer(async (request, response) => {
            if (!['GET', 'HEAD'].includes(request.method)) {
                response.writeHead(405, { Allow: 'GET, HEAD' }).end();
                return;
            }
            const found = resolveRequest(request.url);
            if (!found) {
                response.writeHead(403).end();
                return;
            }
            // `/admin/users` is a route of the page, so an extensionless path with no file gets the page, as on the server.
            for (const path of [found.path, found.fallback].filter(Boolean)) {
                try {
                    const body = await readFile(path);
                    response.writeHead(200, { 'Content-Type': contentType(path) });
                    response.end(request.method === 'HEAD' ? undefined : body);
                    return;
                }
                catch (error) {
                    if (!['ENOENT', 'ENOTDIR', 'EISDIR'].includes(error.code)) {
                        response.writeHead(500).end();
                        return;
                    }
                }
            }
            response.writeHead(404).end();
        });
        server.on('error', error => {
            console.error(error.message);
            process.exitCode = 1;
        });
        server.listen(port, '127.0.0.1', () => console.log(`Serving /admin at http://127.0.0.1:${port}/admin/`));
    }
}
