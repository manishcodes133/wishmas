import { env } from '@/lib/env'
import { getAccessToken, onSessionEvent, refreshSession } from './session'

/**
 * A minimal STOMP 1.2 client over the browser WebSocket, shared by the whole app.
 *
 * - Authenticates on CONNECT with the in-memory access token (never put in the URL).
 * - Reconnects with backoff; before reconnecting after an authentication error it refreshes the
 *   session first. Comes back immediately when the browser goes online again.
 * - Heart-beats both ways (10 s) and treats 30 s of silence as a dead connection.
 * - Connects only while something is subscribed, and stops when the session ends.
 */

export type SocketState = 'idle' | 'connecting' | 'connected' | 'reconnecting' | 'offline'

type FrameListener = (body: unknown) => void
type StateListener = (state: SocketState) => void

interface Frame {
  command: string
  headers: Record<string, string>
  body: string
}

const HEARTBEAT_MS = 10_000
const SILENCE_LIMIT_MS = 30_000
const MAX_BACKOFF_MS = 30_000

function socketUrl(): string {
  if (env.apiBaseUrl) return `${env.apiBaseUrl.replace(/^http/, 'ws')}/ws`
  const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws'
  return `${scheme}://${window.location.host}/ws`
}

function escapeHeader(value: string): string {
  return value.replace(/\\/g, '\\\\').replace(/\n/g, '\\n').replace(/:/g, '\\c').replace(/\r/g, '\\r')
}

function unescapeHeader(value: string): string {
  return value.replace(/\\(.)/g, (_, c: string) => (c === 'n' ? '\n' : c === 'c' ? ':' : c === 'r' ? '\r' : c))
}

function encode(command: string, headers: Record<string, string>, body = ''): string {
  const lines = Object.entries(headers).map(([k, v]) => `${k}:${command === 'CONNECT' ? v : escapeHeader(v)}`)
  return `${command}\n${lines.join('\n')}\n\n${body}\0`
}

function parse(chunk: string): Frame[] {
  const frames: Frame[] = []
  for (const raw of chunk.split('\0')) {
    const text = raw.replace(/^[\r\n]+/, '')
    if (!text) continue
    const split = text.indexOf('\n\n')
    const head = split === -1 ? text : text.slice(0, split)
    const body = split === -1 ? '' : text.slice(split + 2)
    const [command, ...headerLines] = head.split('\n')
    const headers: Record<string, string> = {}
    for (const line of headerLines) {
      const i = line.indexOf(':')
      if (i > 0) headers[line.slice(0, i)] ??= unescapeHeader(line.slice(i + 1))
    }
    frames.push({ command: (command ?? '').trim(), headers, body })
  }
  return frames
}

class StompSocket {
  private ws: WebSocket | null = null
  private state: SocketState = 'idle'
  private readonly subscriptions = new Map<string, Set<FrameListener>>()
  private readonly stateListeners = new Set<StateListener>()
  private attempt = 0
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null
  private heartbeatTimer: ReturnType<typeof setInterval> | null = null
  private lastSeen = 0
  private authFailed = false
  private wanted = false

  constructor() {
    if (typeof window !== 'undefined') {
      window.addEventListener('online', () => this.wanted && this.state !== 'connected' && this.reconnectNow())
      window.addEventListener('offline', () => this.wanted && this.setState('offline'))
    }
    onSessionEvent((event) => {
      if (event.type === 'expired') this.shutdown()
    })
  }

  getState(): SocketState {
    return this.state
  }

  onState(listener: StateListener): () => void {
    this.stateListeners.add(listener)
    listener(this.state)
    return () => this.stateListeners.delete(listener)
  }

  /** Subscribes to a destination (e.g. /user/queue/chat). Connects on first use. */
  subscribe(destination: string, listener: FrameListener): () => void {
    let set = this.subscriptions.get(destination)
    const isNew = !set
    if (!set) {
      set = new Set()
      this.subscriptions.set(destination, set)
    }
    set.add(listener)
    if (isNew && this.state === 'connected') this.sendSubscribe(destination)
    this.wanted = true
    if (this.state === 'idle') this.connect()
    return () => {
      set.delete(listener)
      if (set.size === 0) {
        this.subscriptions.delete(destination)
        if (this.state === 'connected') this.send('UNSUBSCRIBE', { id: destination })
      }
      if (this.subscriptions.size === 0) this.shutdown()
    }
  }

  private setState(state: SocketState) {
    this.state = state
    for (const listener of this.stateListeners) listener(state)
  }

  private async connect() {
    this.clearTimers()
    this.setState(this.attempt === 0 ? 'connecting' : 'reconnecting')
    if (this.authFailed || !getAccessToken()) {
      try {
        await refreshSession()
        this.authFailed = false
      } catch {
        this.scheduleReconnect()
        return
      }
    }
    if (!this.wanted) return
    const token = getAccessToken()
    if (!token) {
      this.scheduleReconnect()
      return
    }
    let ws: WebSocket
    try {
      ws = new WebSocket(socketUrl(), ['v12.stomp'])
    } catch {
      this.scheduleReconnect()
      return
    }
    this.ws = ws
    ws.onopen = () => {
      ws.send(encode('CONNECT', { 'accept-version': '1.2', host: window.location.hostname, 'heart-beat': `${HEARTBEAT_MS},${HEARTBEAT_MS}`, Authorization: `Bearer ${token}` }))
    }
    ws.onmessage = (event) => {
      this.lastSeen = Date.now()
      if (typeof event.data !== 'string') return
      for (const frame of parse(event.data)) this.handle(frame)
    }
    ws.onclose = () => {
      if (this.ws !== ws) return
      this.ws = null
      this.clearTimers()
      if (this.wanted) this.scheduleReconnect()
      else this.setState('idle')
    }
  }

  private handle(frame: Frame) {
    switch (frame.command) {
      case 'CONNECTED':
        this.attempt = 0
        this.setState('connected')
        for (const destination of this.subscriptions.keys()) this.sendSubscribe(destination)
        this.startHeartbeat()
        break
      case 'MESSAGE': {
        const listeners = this.subscriptions.get(frame.headers.destination ?? '') ?? this.subscriptions.get(frame.headers.subscription ?? '')
        if (!listeners) return
        let body: unknown
        try {
          body = JSON.parse(frame.body)
        } catch {
          return
        }
        for (const listener of listeners) listener(body)
        break
      }
      case 'ERROR': {
        const message = `${frame.headers.message ?? ''} ${frame.body}`.toLowerCase()
        if (message.includes('token') || message.includes('authentication') || message.includes('expired')) this.authFailed = true
        this.ws?.close()
        break
      }
    }
  }

  private sendSubscribe(destination: string) {
    // The subscription id is the destination, so MESSAGE frames can be routed back to it.
    this.send('SUBSCRIBE', { id: destination, destination })
  }

  private send(command: string, headers: Record<string, string>, body = '') {
    if (this.ws?.readyState === WebSocket.OPEN) this.ws.send(encode(command, headers, body))
  }

  private startHeartbeat() {
    this.lastSeen = Date.now()
    this.heartbeatTimer = setInterval(() => {
      if (this.ws?.readyState === WebSocket.OPEN) this.ws.send('\n')
      if (Date.now() - this.lastSeen > SILENCE_LIMIT_MS) this.ws?.close()
    }, HEARTBEAT_MS)
  }

  private scheduleReconnect() {
    if (!this.wanted) return
    this.setState(typeof navigator !== 'undefined' && !navigator.onLine ? 'offline' : 'reconnecting')
    const delay = Math.min(MAX_BACKOFF_MS, 1000 * 2 ** this.attempt) * (0.75 + Math.random() * 0.5)
    this.attempt += 1
    this.reconnectTimer = setTimeout(() => void this.connect(), delay)
  }

  private reconnectNow() {
    this.attempt = 0
    this.ws?.close()
    if (!this.ws) void this.connect()
  }

  private clearTimers() {
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer)
    if (this.heartbeatTimer) clearInterval(this.heartbeatTimer)
    this.reconnectTimer = null
    this.heartbeatTimer = null
  }

  private shutdown() {
    this.wanted = false
    this.clearTimers()
    this.attempt = 0
    const ws = this.ws
    this.ws = null
    if (ws) {
      if (ws.readyState === WebSocket.OPEN) ws.send(encode('DISCONNECT', {}))
      ws.close()
    }
    this.setState('idle')
  }
}

export const stompSocket = new StompSocket()
