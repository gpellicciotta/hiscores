/**
 * The Hiscores server: configuration, the command line, the REST API handlers, and static web app serving.
 *
 * <p>{@link com.pellicciotta.hiscores.server.HiscoresServer} wires the handlers in a fixed order: API routes first,
 * then the Admin Console at {@code /admin}, then the web app with its single-page fallback. Settings come from one
 * resolver, {@link com.pellicciotta.hiscores.server.ServerConfig}, so no other class reads the environment.</p>
 */
package com.pellicciotta.hiscores.server;
