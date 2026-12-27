/**
 * Hermes 桥接插件：把 DSHA 引擎开放给原生界面。
 *
 * HTTP 收指令，WebSocket 推事件。
 * 事件是全量的（session/event 的每一帧），界面想画什么都行。
 */
import { createServer } from 'node:http';
import { randomUUID } from 'node:crypto';
import { createUserMessage } from '@deepseek-ai/dsh-llm';

export const name = 'hermes-bridge';
export const inject = ['agents', 'loader', 'sdkAppStartup'];
export const using = [];
export const Config = null;

const clients = new Set();
const sessions = new Map();
let server = null;
let ctxRef = null;

function log(line) {
  process.stderr.write('### HERMES bridge: ' + line + '\n');
}

function broadcast(payload) {
  const text = JSON.stringify(payload);
  for (const ws of clients) {
    if (ws.writableEnded) continue;
    try {
      ws.write(text + '\n');
    } catch (_) {}
  }
}

/** 所有会话事件原样转发，界面自己挑。 */
function forwardSessionEvent(payload) {
  if (!payload || typeof payload !== 'object') return;
  const sessionId = payload.sessionId;
  if (sessionId && !sessions.has(String(sessionId))) return;
  broadcast({ kind: 'event', sessionId: String(sessionId || ''), event: payload.event ?? payload });
}

function forwardStream(frame) {
  broadcast({ kind: 'stream', frame });
}

async function getSession(sessionId) {
  const key = String(sessionId || 'hermes-main');
  const have = sessions.get(key);
  if (have) return have;
  const rec = {
    handle: await ctxRef.agents.create({
      sessionId: key,
      meta: { cwd: process.cwd() },
      agentOptions: {}
    })
  };
  sessions.set(key, rec);
  log('session ready ' + key);
  broadcast({ kind: 'ready', sessionId: key });
  return rec;
}

async function readBody(req) {
  const parts = [];
  for await (const chunk of req) parts.push(chunk);
  if (parts.length === 0) return {};
  try {
    return JSON.parse(Buffer.concat(parts).toString('utf8'));
  } catch (_) {
    return {};
  }
}

function reply(res, code, body) {
  const text = JSON.stringify(body);
  res.writeHead(code, {
    'Content-Type': 'application/json',
    'Content-Length': Buffer.byteLength(text),
    Connection: 'close'
  });
  res.end(text);
}

export function apply(ctx, config) {
  ctxRef = ctx;
  const port = Number(config?.port || process.env.HERMES_BRIDGE_PORT || 8790);

  const disposeEvent = ctx.on('session/event', forwardSessionEvent);
  const disposeStream = ctx.on('agent/assistant-stream', forwardStream);

  // 服务就绪后广播一次，界面据此判断能不能开始说话
  ctx.on('ready', () => {
    broadcast({ kind: 'up' });
  });

  server = createServer(async (req, res) => {
    const url = new URL(req.url, 'http://127.0.0.1');
    const path = url.pathname;

    if (req.method === 'GET' && path === '/events') {
      res.writeHead(200, {
        'Content-Type': 'application/x-ndjson',
        'Cache-Control': 'no-cache',
        Connection: 'keep-alive'
      });
      res.write('');
      clients.add(res);
      req.on('close', () => clients.delete(res));
      res.on('error', () => clients.delete(res));
      return;
    }

    if (req.method === 'GET' && path === '/health') {
      reply(res, 200, { ok: true, sessions: [...sessions.keys()], clients: clients.size });
      return;
    }

    if (req.method === 'POST' && path === '/prompt') {
      const body = await readBody(req);
      const text = String(body.text || '').trim();
      const sessionId = String(body.sessionId || 'hermes-main');
      if (!text) {
        reply(res, 400, { ok: false, error: 'empty text' });
        return;
      }
      try {
        const rec = await getSession(sessionId);
        const message = createUserMessage({
          content: [{ type: 'text', text }],
          source: { kind: 'user' }
        });
        rec.handle.agent.followup(message);
        reply(res, 200, { ok: true, sessionId, messageId: message.id });
      } catch (e) {
        log('prompt failed: ' + (e && e.message));
        reply(res, 500, { ok: false, error: String(e && e.message || e) });
      }
      return;
    }

    if (req.method === 'POST' && path === '/abort') {
      const body = await readBody(req);
      const sessionId = String(body.sessionId || 'hermes-main');
      try {
        const rec = sessions.get(sessionId);
        if (rec && rec.handle.agent.abort) rec.handle.agent.abort();
        reply(res, 200, { ok: true });
      } catch (e) {
        reply(res, 500, { ok: false, error: String(e && e.message || e) });
      }
      return;
    }

    reply(res, 404, { ok: false, error: 'not found' });
  });

  server.listen(port, '127.0.0.1', () => log('listening on ' + port));

  ctx.on('dispose', () => {
    try { disposeEvent(); } catch (_) {}
    try { disposeStream(); } catch (_) {}
    for (const ws of clients) {
      try { ws.end(); } catch (_) {}
    }
    clients.clear();
    try { server?.close(); } catch (_) {}
    server = null;
  });
}

export default { name, inject, using, Config, apply };
