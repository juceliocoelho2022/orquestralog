import { useEffect, useState, type FormEvent } from 'react';
import { Activity, ArrowRight, Boxes, ChevronLeft, ChevronRight, CircleHelp, Globe2, LayoutDashboard, LogOut, Menu, Moon, Package, RefreshCw, ShieldCheck, SlidersHorizontal, Sparkles, Sun, TriangleAlert, X } from 'lucide-react';
import { api, clearCredentials, setCredentials } from './api';
import { ErrorBox, Field, Logo } from './components';
import { IncidentEditor, IncidentUpdate, PartyEditor, ShipmentDetail, ShipmentEditor, VehicleEditor } from './editors';
import { AboutScreen, AssistantScreen, AuditScreen, CatalogScreen, DashboardScreen, IncidentsScreen, ShipmentsScreen } from './screens';
import type { Incident, Party, PartyKind, Shipment, User, Vehicle } from './types';
import { roleLabels } from './types';
import { message } from './utils';
import { TrackingScreen } from './TrackingScreen';

type View = 'tracking' | 'dashboard' | 'shipments' | 'incidents' | 'catalog' | 'assistant' | 'audit' | 'about';
const nav = [
 { key: 'dashboard', label: 'Visão geral', icon: LayoutDashboard }, { key: 'shipments', label: 'Cargas', icon: Package },
 { key: 'incidents', label: 'Ocorrências', icon: TriangleAlert }, { key: 'catalog', label: 'Rede operacional', icon: Boxes },
 { key: 'tracking', label: 'Rastreamento', icon: RefreshCw },
 { key: 'assistant', label: 'Assistente', icon: Sparkles }, { key: 'audit', label: 'Auditoria', icon: Activity },
] as const;
export default function App() {
 const [user, setUser] = useState<User | null>(null), [view, setView] = useState<View>('dashboard');
 const [theme, setTheme] = useState(() => { try { return localStorage.getItem('orquestralog-theme') || 'dark'; } catch { return 'dark'; } });
 const [collapsed, setCollapsed] = useState(false), [mobile, setMobile] = useState(false), [revision, setRevision] = useState(0), [toast, setToast] = useState('');
 const [detailId, setDetailId] = useState<string | null>(null), [editing, setEditing] = useState<Shipment | 'new' | null>(null);
 const [party, setParty] = useState<{ kind: PartyKind; initial?: Party } | null>(null), [vehicle, setVehicle] = useState<Vehicle | 'new' | null>(null);
 const [incident, setIncident] = useState<Shipment | 'new' | null>(null), [updateIncident, setUpdateIncident] = useState<Incident | null>(null);
 useEffect(() => { const value = ['dark', 'moderate', 'light'].includes(theme) ? theme : 'dark'; document.documentElement.dataset.theme = value; try { localStorage.setItem('orquestralog-theme', value); } catch { /* Preferência opcional. */ } }, [theme]);
 useEffect(() => { if (!toast) return; const timer = setTimeout(() => setToast(''), 5000); return () => clearTimeout(timer); }, [toast]);
 function changed() { setRevision(r => r + 1); }
 function saved() { setParty(null); setVehicle(null); setIncident(null); setUpdateIncident(null); changed(); setToast('Registro salvo com sucesso.'); }
 function navigate(v: View) { setView(v); setMobile(false); }
 function logout() { clearCredentials(); setUser(null); setView('dashboard'); setDetailId(null); setEditing(null); setParty(null); setVehicle(null); setIncident(null); setUpdateIncident(null); }
 if (!user) return <Login logged={setUser} theme={theme} changeTheme={() => setTheme(theme === 'light' ? 'dark' : 'light')}/>;
 const admin = user.role === 'ADMIN', writable = user.role !== 'VIEWER';
 return <div className={'app ' + (collapsed ? 'collapsed ' : '') + (mobile ? 'mobile-open' : '')}>
  {mobile && <button className="sidebar-overlay" onClick={() => setMobile(false)} aria-label="Fechar menu"/>}
  <aside className="sidebar"><Logo compact={collapsed}/><div className="workspace-label">WORKSPACE <span>v{user.version}</span></div><nav aria-label="Menu principal">{nav.filter(n => n.key !== 'audit' || admin).map(({ key, label, icon: Icon }) => <button key={key} title={collapsed ? label : undefined} className={view === key ? 'active' : ''} onClick={() => navigate(key)} aria-current={view === key ? 'page' : undefined}><Icon size={20}/><span>{label}</span>{key === 'assistant' && <b className="ai-tag">AI</b>}</button>)}</nav>
   <div className="sidebar-bottom"><div className="pilot-card"><ShieldCheck size={20}/><strong>Operação com controle</strong><p>Histórico e permissões em cada etapa.</p></div><button className="nav-help" onClick={() => navigate('about')}><CircleHelp size={19}/><span>Sobre o OrquestraLog</span></button><button className="collapse-toggle" onClick={() => setCollapsed(c => !c)} aria-label={collapsed ? 'Expandir menu' : 'Recolher menu'}>{collapsed ? <ChevronRight size={18}/> : <><ChevronLeft size={18}/><span>Recolher menu</span></>}</button></div>
  </aside>
  <div className="main-shell"><header className="topbar"><div className="inline"><button className="icon-button mobile-menu" onClick={() => setMobile(true)} aria-label="Abrir menu"><Menu size={21}/></button><span className="breadcrumb">Workspace <ChevronRight size={13}/><strong>{view === 'about' ? 'Sobre' : nav.find(n => n.key === view)?.label}</strong></span></div><div className="topbar-right"><span className="environment"><i className="live-dot"/>{user.demo ? 'Demonstração' : 'Operação local'}</span><button className="icon-button" onClick={changed} title="Atualizar dados" aria-label="Atualizar dados"><RefreshCw size={17}/></button><label className="theme-select"><SlidersHorizontal size={16}/><select aria-label="Tema" value={theme} onChange={e => setTheme(e.target.value)}><option value="dark">Escuro</option><option value="moderate">Moderado</option><option value="light">Claro</option></select></label><div className="user-avatar">{user.username.slice(0, 2).toUpperCase()}</div><div className="user-info"><strong>{user.username}</strong><small>{roleLabels[user.role]}</small></div><button className="icon-button" onClick={logout} aria-label="Sair" title="Sair"><LogOut size={17}/></button></div></header>
   <main>{user.demo && <div className="demo-notice"><span><i/> Ambiente de demonstração</span>Dados fictícios para explorar os fluxos do sistema.</div>}
    {view === 'dashboard' && <DashboardScreen revision={revision} open={setDetailId} navigate={() => navigate('shipments')} ask={() => navigate('assistant')}/>}
    {view === 'shipments' && <ShipmentsScreen revision={revision} open={setDetailId} create={() => setEditing('new')} writable={writable} notify={setToast}/>}
    {view === 'incidents' && <IncidentsScreen revision={revision} create={() => setIncident('new')} update={setUpdateIncident} open={setDetailId} writable={writable}/>}
    {view === 'catalog' && <CatalogScreen revision={revision} admin={admin} editParty={(kind, initial) => setParty({ kind, initial })} editVehicle={v => setVehicle(v || 'new')}/>}
    {view === 'tracking' && <TrackingScreen revision={revision} writable={writable} changed={changed}/>}
    {view === 'assistant' && <AssistantScreen/>}
    {view === 'audit' && admin && <AuditScreen revision={revision}/>}
    {view === 'about' && <AboutScreen/>}
   </main><footer className="app-footer"><span>OrquestraLog · Inteligência que conecta cargas, pessoas e destinos.</span><span>v{user.version} · Piloto local</span></footer>
  </div>
  {toast && <div className="toast" role="status">{toast}<button className="icon-button" onClick={() => setToast('')} aria-label="Fechar aviso"><X size={16}/></button></div>}
  {detailId && <ShipmentDetail id={detailId} close={() => setDetailId(null)} edit={s => { setDetailId(null); setEditing(s); }} incident={s => { setDetailId(null); setIncident(s); }} writable={writable} revision={revision} changed={changed}/>}
  {editing && <ShipmentEditor initial={editing === 'new' ? undefined : editing} close={() => setEditing(null)} saved={s => { setEditing(null); changed(); setToast('Carga salva com sucesso.'); setDetailId(s.id); }}/ >}
  {party && <PartyEditor {...party} close={() => setParty(null)} saved={saved}/>}
  {vehicle && <VehicleEditor initial={vehicle === 'new' ? undefined : vehicle} close={() => setVehicle(null)} saved={saved}/>}
  {incident && <IncidentEditor shipment={incident === 'new' ? undefined : incident} close={() => setIncident(null)} saved={saved}/>}
  {updateIncident && <IncidentUpdate initial={updateIncident} close={() => setUpdateIncident(null)} saved={saved}/>}
 </div>;
}
function Login({ logged, theme, changeTheme }: { logged: (u: User) => void; theme: string; changeTheme: () => void }) {
 const [username, setUsername] = useState('admin'), [password, setPassword] = useState(''), [error, setError] = useState(''), [busy, setBusy] = useState(false);
 async function submit(e: FormEvent) {
  e.preventDefault(); setBusy(true); setError(''); setCredentials(username, password);
  try { const u = await api<User>('/me'); logged(u); setPassword(''); }
  catch (e) { clearCredentials(); setError(message(e)); } finally { setBusy(false); }
 }
 return <div className="login-page"><section className="login-story"><Logo/><div><span className="eyebrow">CENTRAL DE OPERAÇÕES LOGÍSTICAS</span><h1>O mundo se move.<br/><span>Sua operação<br/>acompanha.</span></h1><p>Cargas, parceiros e decisões conectados em um único lugar.</p><div className="login-pills"><span><Globe2 size={15}/>Visão global</span><span><Sparkles size={15}/>Assistência operacional</span></div></div><small>OrquestraLog · versão 0.2.1</small><Globe2 className="login-globe" size={520} strokeWidth={0.4}/></section>
  <section className="login-form-section"><button className="theme-login icon-button" onClick={changeTheme} aria-label="Alternar tema">{theme === 'light' ? <Moon size={21}/> : <Sun size={21}/>}</button><form onSubmit={submit} className="login-form"><span className="eyebrow">BEM-VINDO AO WORKSPACE</span><h2>Acesse sua operação</h2><p className="muted">Entre com seu perfil para acompanhar as cargas.</p><ErrorBox error={error}/><Field label="Usuário"><input name="username" autoComplete="username" required value={username} onChange={e => setUsername(e.target.value)}/></Field><Field label="Senha"><input name="password" type="password" autoComplete="current-password" required value={password} onChange={e => setPassword(e.target.value)}/></Field><button className="button primary login-submit" disabled={busy}>{busy ? 'Entrando…' : 'Entrar no workspace'}<ArrowRight size={18}/></button><details className="demo-login"><summary>Executando a demonstração local?</summary><p>No perfil demo sem senhas personalizadas, use <strong>admin</strong> e <strong>Orquestra@Local2026</strong>.</p><button type="button" className="text-button" onClick={() => { setUsername('admin'); setPassword('Orquestra@Local2026'); }}>Preencher acesso padrão de demonstração</button><p>Se iniciou com Docker, consulte as senhas geradas no arquivo .env.</p></details><p className="login-bottom"><ShieldCheck size={15}/>Sua sessão fica apenas na memória desta página.</p></form></section>
 </div>;
}
