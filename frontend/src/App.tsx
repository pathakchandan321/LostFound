import { verifyClaim } from '../../src/main/resources/static/js/claim-chat.js'
import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { ArrowUpRight, Bell, Box, Check, CircleHelp, Clock3, ImagePlus, LogOut, PackageCheck, Search, ShieldCheck, Sparkles, X } from 'lucide-react'

type User = { id: number; username: string; email: string; phone?: string; role: string }
type Item = { id: number; itemName: string; description: string; location: string; imagePath?: string; status: string; reporter?: string; dateLost?: string; dateFound?: string }
type Claim = { id: number; lostItemId: number; lostItemName: string; foundItemId: number; foundItemName: string; claimant: string; message?: string; status: string; claimedAt: string }
type Notice = { type: 'success' | 'error'; text: string }

const apiBase = import.meta.env.VITE_API_BASE_URL ?? ''
async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(`${apiBase}/api${path}`, { credentials: 'include', ...init })
  const contentType = response.headers.get('content-type') ?? ''
  const payload = contentType.includes('application/json') ? await response.json() : null
  if (response.redirected && response.url.includes('/api/login')) throw new Error('Please sign in to continue.')
  if (!response.ok) throw new Error(payload?.message ?? payload?.error ?? `Request failed (${response.status})`)
  return payload as T
}
const imageUrl = (path?: string) => path ? `${apiBase}/uploads/${encodeURIComponent(path.split('/').pop() ?? path)}` : ''

function App() {
  const [user, setUser] = useState<User | null>(null)
  const [lost, setLost] = useState<Item[]>([])
  const [found, setFound] = useState<Item[]>([])
  const [matches, setMatches] = useState<Item[]>([])
  const [claims, setClaims] = useState<Claim[]>([])
  const [adminClaims, setAdminClaims] = useState<Claim[]>([])
  const [notice, setNotice] = useState<Notice | null>(null)
  const [busy, setBusy] = useState(false)
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [tab, setTab] = useState<'overview' | 'reports' | 'matches' | 'claims'>('overview')

  const refresh = useCallback(async () => {
    try {
      const me = await api<User>('/auth/me')
      setUser(me)
      const [lostItems, foundItems, potential, myClaims] = await Promise.all([
        api<Item[]>('/lost-items'), api<Item[]>('/found-items'), api<Item[]>('/matches'), api<Claim[]>('/claims'),
      ])
      setLost(lostItems); setFound(foundItems); setMatches(potential); setClaims(myClaims)
      if (me.role === 'ADMIN') setAdminClaims(await api<Claim[]>('/admin/claims'))
    } catch {
      setUser(null)
    }
  }, [])

  useEffect(() => { void refresh() }, [refresh])
  const tell = (type: Notice['type'], text: string) => { setNotice({ type, text }); window.setTimeout(() => setNotice(null), 4200) }

  async function authenticate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true)
    const data = new FormData(event.currentTarget)
    try {
      if (mode === 'register') {
        await api<User>('/auth/register', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: data.get('username'), email: data.get('email'), password: data.get('password'), phone: data.get('phone') }) })
        tell('success', 'Account created. Sign in to continue.'); setMode('login')
      } else {
        const response = await fetch(`${apiBase}/api/login`, { method: 'POST', credentials: 'include', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams({ username: String(data.get('username')), password: String(data.get('password')) }) })
        if (!response.ok || response.url.includes('error=true')) throw new Error('That username or password did not match.')
        await refresh(); tell('success', 'Welcome back!')
      }
    } catch (error) { tell('error', error instanceof Error ? error.message : 'Could not sign in.') }
    finally { setBusy(false) }
  }

  async function submitReport(event: FormEvent<HTMLFormElement>, kind: 'lost' | 'found') {
    event.preventDefault(); setBusy(true)
    const formElement = event.currentTarget
    const form = new FormData(formElement)
    try {
      await api<Item>(`/${kind}-items`, { method: 'POST', body: form })
      formElement.reset(); await refresh(); tell('success', `Your ${kind} item was reported.`)
    } catch (error) { tell('error', error instanceof Error ? error.message : 'Could not save this report.') }
    finally { setBusy(false) }
  }

  async function createClaim(lostItemId: number, foundItemId: number) {
    const proof = await verifyClaim(matches.find(i => i.id === foundItemId)?.itemName ?? 'Matched item', lost.find(i => i.id === lostItemId)?.itemName ?? String(lostItemId))
    if (!proof) return
    try {
      await api<Claim>('/claims', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ lostItemId, foundItemId, ...proof }) })
      await refresh(); tell('success', 'Claim sent to the campus team for review.')
    } catch (error) { tell('error', error instanceof Error ? error.message : 'Could not submit your claim.') }
  }

  async function adminAction(id: number, action: 'approve' | 'reject' | 'handover') {
    try {
      const { token } = await api<{ token: string }>('/admin/csrf')
      await api<Claim>(`/admin/claims/${id}/${action}`, { method: 'POST', headers: { 'X-CSRF-TOKEN': token } }); await refresh(); tell('success', `Claim ${action === 'handover' ? 'marked as returned' : `${action}d`}.`) }
    catch (error) { tell('error', error instanceof Error ? error.message : 'Could not update claim.') }
  }

  async function logout() {
    await fetch(`${apiBase}/api/logout`, { method: 'POST', credentials: 'include' }); setUser(null); setLost([]); setFound([]); setClaims([]); tell('success', 'You are signed out.')
  }

  if (!user) return <main className="auth-shell">
    <section className="auth-story"><a className="brand brand-light" href="#"><span className="brand-symbol"><Search size={17}/></span> find<span className="brand-accent">x</span></a><div className="story-content"><span className="eyebrow"><Sparkles size={14}/> CAMPUS LOST &amp; FOUND</span><h1>Good things<br/>find their way <i>back.</i></h1><p>One small report can reunite someone with something they thought was gone.</p><div className="story-note"><span className="note-icon"><PackageCheck size={19}/></span><div><b>Made for your campus</b><small>Report it. Find it. Bring it home.</small></div></div></div><span className="auth-foot">A little kindness goes a long way.</span></section>
    <section className="auth-panel"><div className="auth-card"><div className="mobile-brand"><span className="brand-symbol"><Search size={17}/></span> find<span className="brand-accent">x</span></div><span className="eyebrow muted">YOUR CAMPUS COMMUNITY</span><h2>{mode === 'login' ? 'Welcome back' : 'Join FindX'}</h2><p className="muted">{mode === 'login' ? 'Sign in to keep your reports moving.' : 'Create an account to report or claim an item.'}</p><form onSubmit={authenticate} className="form-stack">
      {mode === 'register' && <><label>Your name<input name="username" required autoComplete="name" placeholder="e.g. Alex Morgan"/></label><label>Email address<input name="email" type="email" required autoComplete="email" placeholder="you@campus.edu"/></label><label>Phone <span className="optional">optional</span><input name="phone" autoComplete="tel" placeholder="For pickup coordination"/></label></>}
      {mode === 'login' && <label>Username<input name="username" required autoComplete="username" placeholder="Your username"/></label>}
      <label>Password<input name="password" type="password" required minLength={mode === 'register' ? 6 : undefined} autoComplete={mode === 'login' ? 'current-password' : 'new-password'} placeholder="At least 6 characters"/></label>
      <button className="button primary wide" disabled={busy}>{busy ? 'Please wait…' : mode === 'login' ? 'Sign in' : 'Create account'} <ArrowUpRight size={17}/></button>
    </form><p className="switch-auth">{mode === 'login' ? 'New to FindX?' : 'Already have an account?'} <button onClick={() => setMode(mode === 'login' ? 'register' : 'login')}>{mode === 'login' ? 'Create an account' : 'Sign in'}</button></p><div className="secure-note"><ShieldCheck size={15}/> Your account and contact details stay private.</div></div></section>
    {notice && <Toast notice={notice} close={() => setNotice(null)}/>}</main>

  const itemCount = lost.length + found.length
  const nav = [{ id: 'overview', label: 'Overview', icon: Box }, { id: 'reports', label: 'My reports', icon: Search }, { id: 'matches', label: `Potential matches${matches.length ? ` · ${matches.length}` : ''}`, icon: Sparkles }, { id: 'claims', label: 'Claims', icon: ShieldCheck }] as const
  return <div className="app-shell"><aside className="sidebar"><a className="brand" href="#home"><span className="brand-symbol"><Search size={17}/></span> find<span className="brand-accent">x</span></a><div className="campus-pill"><span className="online-dot"/> CAMPUS COMMUNITY</div><nav className="side-nav">{nav.map(({ id, label, icon: Icon }) => <button key={id} className={tab === id ? 'nav-item active' : 'nav-item'} onClick={() => setTab(id)}><Icon size={17}/>{label}</button>)}</nav><div className="sidebar-bottom"><div className="help-card"><CircleHelp size={18}/><b>Need a hand?</b><span>Ask our campus helper.</span><Chat/></div><div className="profile-row"><span className="avatar">{user.username.slice(0, 1).toUpperCase()}</span><div className="profile-copy"><b>{user.username}</b><small>{user.role === 'ADMIN' ? 'Campus admin' : 'Student account'}</small></div><button className="icon-button" aria-label="Sign out" title="Sign out" onClick={logout}><LogOut size={17}/></button></div></div></aside>
    <main className="main-panel"><header className="topbar"><div className="mobile-brand"><span className="brand-symbol"><Search size={17}/></span> find<span className="brand-accent">x</span></div><div className="topbar-note"><span className="online-dot"/> Your campus, connected</div><div className="topbar-user"><span className="avatar small">{user.username.slice(0, 1).toUpperCase()}</span><span>{user.username}</span></div></header>
      <div className="page-content"><div className="welcome-row"><div><div className="eyebrow muted">{new Intl.DateTimeFormat('en', { weekday: 'long', month: 'long', day: 'numeric' }).format(new Date()).toUpperCase()}</div><h1>{tab === 'overview' ? <>A good day to <i>find it.</i></> : nav.find(n => n.id === tab)?.label}</h1><p>{tab === 'overview' ? `Hey ${user.username}, here's what's happening around campus.` : 'Keep your campus reports in one easy place.'}</p></div><button className="button primary" onClick={() => setTab('reports')}><ImagePlus size={17}/> Report an item</button></div>
      {tab === 'overview' && <><div className="stat-grid"><Stat icon={<ArrowUpRight/>} label="Items reported" value={itemCount} detail="Your campus reports"/><Stat icon={<Sparkles/>} label="Possible matches" value={matches.length} detail="Worth a closer look"/><Stat icon={<Clock3/>} label="Open claims" value={claims.filter(c => c.status !== 'HANDOVER_COMPLETED' && c.status !== 'REJECTED').length} detail="Waiting for a next step"/></div><div className="content-grid"><section className="panel reports-panel"><div className="panel-heading"><div><span className="eyebrow muted">YOUR ACTIVITY</span><h2>Recent reports</h2></div><button className="text-button" onClick={() => setTab('reports')}>See all <ArrowUpRight size={15}/></button></div>{[...lost.map(i => ({ ...i, kind: 'Lost' })), ...found.map(i => ({ ...i, kind: 'Found' }))].slice(0, 4).map(item => <ItemRow key={`${item.kind}-${item.id}`} item={item} kind={item.kind}/>) }{!itemCount && <Empty title="Nothing reported yet" text="Start with a lost or found item and we’ll help with the next step."/>}</section><section className="panel match-panel"><div className="panel-heading"><div><span className="eyebrow muted">A LITTLE HOPE</span><h2>Potential matches</h2></div><span className="count-badge">{matches.length}</span></div>{matches.slice(0, 3).map(item => <MatchRow key={item.id} item={item} lostItems={lost} onClaim={createClaim}/>) }{!matches.length && <Empty title="No matches just yet" text="We'll show possible matches here as new items are reported."/>}</section></div>
      <section className="report-cta"><div className="cta-icon"><Bell size={19}/></div><div><b>Found something that needs its owner?</b><span>A quick report can make someone's day.</span></div><button className="button dark" onClick={() => setTab('reports')}>Share a find <ArrowUpRight size={16}/></button></section>
      {user.role === 'ADMIN' && <AdminQueue claims={adminClaims} action={adminAction}/>}</>}
      {tab === 'reports' && <div className="content-grid forms-grid"><ReportForm kind="lost" busy={busy} submit={submitReport}/><ReportForm kind="found" busy={busy} submit={submitReport}/><section className="panel reports-panel span-two"><div className="panel-heading"><div><span className="eyebrow muted">YOUR ACTIVITY</span><h2>All reports</h2></div></div>{[...lost.map(i => ({ ...i, kind: 'Lost' })), ...found.map(i => ({ ...i, kind: 'Found' }))].map(i => <ItemRow key={`${i.kind}-${i.id}`} item={i} kind={i.kind}/>)}{!itemCount && <Empty title="Your list starts here" text="Use a form above to report a lost or found item."/>}</section></div>}
      {tab === 'matches' && <section className="panel"><div className="panel-heading"><div><span className="eyebrow muted">POSSIBLE CONNECTIONS</span><h2>Found items that could be yours</h2></div></div>{matches.map(item => <MatchRow key={item.id} item={item} lostItems={lost} onClaim={createClaim}/>) }{!matches.length && <Empty title="No matches just yet" text="New potential matches will show up here."/>}</section>}
      {tab === 'claims' && <><section className="panel"><div className="panel-heading"><div><span className="eyebrow muted">CLAIM STATUS</span><h2>Your claim activity</h2></div></div>{claims.map(c => <div className="claim-row" key={c.id}><div className="claim-icon"><ShieldCheck size={18}/></div><div className="claim-copy"><b>{c.lostItemName} <span>↔</span> {c.foundItemName}</b><small>Claimed {new Date(c.claimedAt).toLocaleDateString()} {c.message ? `· ${c.message}` : ''}</small></div><Status value={c.status}/></div>)}{!claims.length && <Empty title="No claims yet" text="When you find a possible match, you can start a claim from that item."/>}</section>{user.role === 'ADMIN' && <AdminQueue claims={adminClaims} action={adminAction}/>}</>}
      </div></main>{notice && <Toast notice={notice} close={() => setNotice(null)}/>}</div>
}

function ReportForm({ kind, busy, submit }: { kind: 'lost' | 'found'; busy: boolean; submit: (event: FormEvent<HTMLFormElement>, kind: 'lost' | 'found') => void }) {
  return <section className="panel report-form"><span className="eyebrow muted">{kind === 'lost' ? 'LOOKING FOR IT' : 'HELP IT FIND HOME'}</span><h2>{kind === 'lost' ? 'Report something lost' : 'Report something found'}</h2><p>Share a few details so we can connect it with the right person.</p><form onSubmit={e => submit(e, kind)} className="form-stack"><label>Item name<input name="itemName" required placeholder={kind === 'lost' ? 'e.g. Blue water bottle' : 'e.g. Set of keys'}/></label><label>Where {kind === 'lost' ? 'was it last seen?' : 'did you find it?'}<input name="location" required placeholder="Building, room or nearby landmark"/></label><label>Details<textarea name="description" required rows={3} placeholder="Color, brand or another identifying detail"/></label><label className="upload-box"><ImagePlus size={17}/> Add a photo <span>optional</span><input name="image" type="file" accept="image/*"/></label><button className="button primary wide" disabled={busy}>{busy ? 'Saving…' : kind === 'lost' ? 'Post lost item' : 'Post found item'} <ArrowUpRight size={16}/></button></form></section>
}
function Stat({ icon, label, value, detail }: { icon: ReactNode; label: string; value: number; detail: string }) { return <div className="stat-card"><span className="stat-icon">{icon}</span><span className="stat-label">{label}</span><b className="stat-value">{value}</b><small>{detail}</small></div> }
function ItemRow({ item, kind }: { item: Item; kind: string }) { return <div className="item-row"><div className="item-thumb">{item.imagePath ? <img src={imageUrl(item.imagePath)} alt=""/> : <PackageCheck size={19}/>}</div><div className="item-copy"><b>{item.itemName}</b><small>{kind} · {item.location}</small></div><Status value={item.status}/></div> }
function MatchRow({ item, lostItems, onClaim }: { item: Item; lostItems: Item[]; onClaim: (lostId: number, foundId: number) => void }) { const [lostId, setLostId] = useState(lostItems[0]?.id ?? 0); return <div className="match-row"><div className="item-thumb match-thumb">{item.imagePath ? <img src={imageUrl(item.imagePath)} alt=""/> : <Search size={18}/>}</div><div className="item-copy"><b>{item.itemName}</b><small>{item.location} · reported by {item.reporter ?? 'campus member'}</small></div>{lostItems.length > 1 && <select className="lost-select" aria-label="Choose which lost report to claim" value={lostId} onChange={e => setLostId(Number(e.target.value))}>{lostItems.map(l => <option key={l.id} value={l.id}>{l.itemName}</option>)}</select>}<button disabled={!lostId} className="button claim-button" onClick={() => lostId && onClaim(lostId, item.id)}>This could be mine <ArrowUpRight size={14}/></button></div> }
function Status({ value }: { value: string }) { return <span className={`status status-${value.toLowerCase().replaceAll('_', '-')}`}>{value.replaceAll('_', ' ')}</span> }
function Empty({ title, text }: { title: string; text: string }) { return <div className="empty-state"><span><PackageCheck size={20}/></span><b>{title}</b><p>{text}</p></div> }
function AdminQueue({ claims, action }: { claims: Claim[]; action: (id: number, action: 'approve' | 'reject' | 'handover') => void }) { return <section className="panel admin-queue"><div className="panel-heading"><div><span className="eyebrow muted">CAMPUS TEAM</span><h2>Claim review queue</h2></div><span className="count-badge">{claims.filter(c => c.status === 'PENDING' || c.status === 'HANDOVER_PENDING').length}</span></div>{claims.map(c => <div className="claim-row" key={c.id}><div className="claim-icon"><ShieldCheck size={18}/></div><div className="claim-copy"><b>{c.lostItemName} <span>↔</span> {c.foundItemName}</b><small>Submitted by {c.claimant} · {c.message}</small></div><Status value={c.status}/>{c.status === 'PENDING' && <div className="row-actions"><button className="approve" aria-label="Approve claim" onClick={() => action(c.id, 'approve')}><Check size={15}/></button><button className="reject" aria-label="Reject claim" onClick={() => action(c.id, 'reject')}><X size={15}/></button></div>}{c.status === 'HANDOVER_PENDING' && <button className="button primary compact" onClick={() => action(c.id, 'handover')}>Mark returned</button>}</div>)}{!claims.length && <Empty title="Queue is clear" text="New claims needing review will appear here."/>}</section> }
function Chat() { const [open, setOpen] = useState(false); const [answer, setAnswer] = useState(''); const [question, setQuestion] = useState(''); const [busy, setBusy] = useState(false); async function ask(event: FormEvent) { event.preventDefault(); setBusy(true); try { const data = await api<{ answer: string }>('/chatbot', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ message: question }) }); setAnswer(data.answer); } catch { setAnswer('I could not get an answer right now. Please ask the campus team.'); } finally { setBusy(false) } } return <><button className="chat-trigger" onClick={() => setOpen(!open)} aria-label="Open campus helper"><CircleHelp size={18}/></button>{open && <form className="chat-popover" onSubmit={ask}><div><b>Campus helper</b><button type="button" onClick={() => setOpen(false)}><X size={16}/></button></div><p>{answer || 'Ask me about reporting or claiming an item.'}</p><input value={question} onChange={e => setQuestion(e.target.value)} placeholder="Type a question…"/><button className="button primary" disabled={busy}>Ask <ArrowUpRight size={14}/></button></form>}</> }
function Toast({ notice, close }: { notice: Notice; close: () => void }) { return <div className={`toast ${notice.type}`} role="status"><span>{notice.type === 'success' ? <Check size={17}/> : <X size={17}/>}</span>{notice.text}<button onClick={close} aria-label="Close"><X size={15}/></button></div> }

export default App
