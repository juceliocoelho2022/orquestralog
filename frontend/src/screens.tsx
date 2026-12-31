import { useState, type FormEvent } from 'react';
import { Activity, ArrowDownToLine, ArrowRight, CheckCheck, Clock3, Globe2, Package, Plus, Search, Send, ShieldCheck, Sparkles, TriangleAlert, X } from 'lucide-react';
import { downloadCSV, post } from './api';
import { Empty, ErrorBox, Loading, ModeIcon, ShipmentTable } from './components';
import { useData } from './hooks';
import type { AgentAnswer, AgentStatus, AuditEntry, Dashboard, Incident, Page, Party, PartyKind, Shipment, Vehicle } from './types';
import { incidentLabels, modeLabels, severityLabels, statusLabels } from './types';
import { date, message, money, number } from './utils';

export function DashboardScreen({ revision, open, navigate, ask }: { revision: number; open: (id: string) => void; navigate: () => void; ask: () => void }) {
 const { data: d, error, loading } = useData<Dashboard>('/dashboard', revision);
 if (loading) return <Loading/>;
 if (error || !d) return <ErrorBox error={error}/>;
 const modes = Object.entries(d.byMode).filter(([, n]) => n > 0);
 let cursor = 0; const colors = ['#23ccb4', '#6d9bff', '#a78bfa', '#f5bb65'];
 const segments = modes.map(([, n], i) => { const start = cursor; cursor += d.total ? n / d.total * 100 : 0; return `${colors[i]} ${start}% ${cursor}%`; }).join(',');
 return <>
  <div className="overview-banner"><div><span className="eyebrow"><i className="live-dot"/> VISIBILIDADE DA OPERAÇÃO</span><h2>Cada carga. Cada etapa.<br/><span>Uma operação conectada.</span></h2><p>Acompanhe o que está em movimento e concentre sua atenção onde ela faz diferença.</p></div><div className="banner-orbit" aria-hidden="true"><Globe2 size={154} strokeWidth={0.7}/><span className="orbit-tag orbit-one">GRU → FRA</span><span className="orbit-tag orbit-two">SSZ → RTM</span><span className="orbit-dot"/></div></div>
  <div className="stats-grid">
   <Stat title="Cargas ativas" value={d.active} note={`${d.total} cargas cadastradas`} icon={<Package/>} color="teal"/>
   <Stat title="Prazos vencidos" value={d.overdue} note="Cargas ativas após a previsão" icon={<Clock3/>} color="amber"/>
   <Stat title="Ocorrências abertas" value={d.openIncidents} note="Inclui as que estão em atendimento" icon={<TriangleAlert/>} color="purple"/>
   <Stat title="Entregas no prazo" value={d.onTimeRate === null ? '—' : number(d.onTimeRate) + '%'} note={`${d.delivered} entregas confirmadas`} icon={<CheckCheck/>} color="blue"/>
  </div>
  <div className="dashboard-columns"><section className="panel distribution"><div className="panel-heading"><div><h3>Distribuição por modal</h3><p>Todas as cargas cadastradas</p></div><Globe2 size={18}/></div><div className="distribution-body"><div className="donut" style={{ background: segments ? `conic-gradient(${segments})` : 'var(--line)' }}><div><strong>{d.total}</strong><small>cargas</small></div></div><div className="mode-legend">{modes.map(([k, n], i) => <div key={k}><i style={{ background: colors[i] }}/><ModeIcon mode={k}/><span>{modeLabels[k]}</span><strong>{n}</strong></div>)}</div></div></section>
   <section className="panel assistant-promo"><span className="ai-symbol"><Sparkles size={23}/></span><div><p className="eyebrow">ASSISTENTE OPERACIONAL</p><h3>Transforme dados em<br/>próximos passos.</h3><p>Consulte prioridades e ocorrências com informações da sua operação.</p><button className="text-button" onClick={ask}>Consultar assistente <ArrowRight size={16}/></button></div></section></div>
  <section className="panel"><div className="panel-heading"><div><h3>Fila de atenção <span className="count">{d.attention.length}</span></h3><p>Até 25 cargas · prioridade crítica, prazo vencido ou ocorrência aberta</p></div><button className="text-button" onClick={navigate}>Ver cargas <ArrowRight size={15}/></button></div><ShipmentTable rows={d.attention} open={open}/></section>
  <section className="freight-strip"><div><span className="eyebrow">FRETES CONTRATADOS</span><p>Totais por moeda · exclui cargas canceladas</p></div>{Object.entries(d.freightByCurrency).map(([currency, amount]) => <div key={currency}><small>{currency}</small><strong>{money(amount, currency)}</strong></div>)}</section>
  <p className="footnote">Atualizado em {date(d.generatedAt)}. Previsões são cadastradas pela operação; eventos integrados podem atualizar o histórico. GPS e consultas automáticas a transportadoras não estão conectados.</p>
 </>;
}
function Stat({ title, value, note, icon, color }: { title: string; value: number | string; note: string; icon: React.ReactNode; color: string }) {
 return <section className="stat panel"><div><span>{title}</span><span className={'stat-icon ' + color}>{icon}</span></div><strong>{value}</strong><p>{note}</p></section>;
}
export function ShipmentsScreen({ revision, open, create, writable, notify }: { revision: number; open: (id: string) => void; create: () => void; writable: boolean; notify: (s: string) => void }) {
 const [query, setQuery] = useState(''), [status, setStatus] = useState(''), [overdue, setOverdue] = useState(false), [page, setPage] = useState(0);
 const params = new URLSearchParams({ q: query, overdue: String(overdue), page: String(page), size: '20', ...(status ? { status } : {}) }).toString();
 const { data, error, loading } = useData<Page<Shipment>>('/shipments?' + params, revision);
 const [exporting, setExporting] = useState(false);
 async function exportData() { setExporting(true); try { await downloadCSV(params); notify('Exportação concluída.'); } catch (e) { notify(message(e)); } finally { setExporting(false); } }
 return <><div className="page-actions"><div><h2>Gestão de cargas</h2><p>Da coleta à entrega, com histórico em cada etapa.</p></div><div className="inline"><button className="button" onClick={exportData} disabled={exporting}><ArrowDownToLine size={16}/>{exporting ? 'Exportando…' : 'Exportar CSV'}</button>{writable && <button className="button primary" onClick={create}><Plus size={17}/>Nova carga</button>}</div></div>
  <section className="panel"><div className="toolbar"><div className="search"><Search size={17}/><input value={query} onChange={e => { setQuery(e.target.value); setPage(0); }} placeholder="Rastreio, cliente, origem ou destino" aria-label="Pesquisar cargas"/>{query && <button className="icon-button" onClick={() => setQuery('')} aria-label="Limpar busca"><X size={14}/></button>}</div><select aria-label="Filtrar por status" value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">Todos os status</option>{Object.entries(statusLabels).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select><label className="check"><input type="checkbox" checked={overdue} onChange={e => { setOverdue(e.target.checked); setPage(0); }}/>Só prazos vencidos</label></div>
   <ErrorBox error={error}/>{loading ? <Loading/> : data && <><ShipmentTable rows={data.content} open={open}/><div className="pagination"><span>{data.totalElements} carga(s) · página {data.page + 1} de {Math.max(1, data.totalPages)}</span><div className="inline"><button className="button" disabled={page === 0} onClick={() => setPage(p => p - 1)}>Anterior</button><button className="button" disabled={page + 1 >= data.totalPages} onClick={() => setPage(p => p + 1)}>Próxima</button></div></div></>}
  </section></>;
}
export function IncidentsScreen({ revision, create, update, open, writable }: { revision: number; create: () => void; update: (i: Incident) => void; open: (id: string) => void; writable: boolean }) {
 const [status, setStatus] = useState('');
 const { data, error, loading } = useData<Incident[]>('/incidents' + (status ? '?status=' + status : ''), revision);
 return <><div className="page-actions"><div><h2>Central de ocorrências</h2><p>Organize os atendimentos e registre a solução aplicada.</p></div>{writable && <button className="button primary" onClick={create}><Plus size={17}/>Nova ocorrência</button>}</div>
  <div className="inline spaced"><select value={status} onChange={e => setStatus(e.target.value)} aria-label="Filtrar ocorrências"><option value="">Todas as situações</option>{Object.entries(incidentLabels).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select><span className="muted">{data?.length ?? 0} ocorrência(s)</span></div><ErrorBox error={error}/>
  {loading ? <Loading/> : !data?.length ? <Empty>Nenhuma ocorrência nesta situação.</Empty> : <div className="incident-grid">{data.map(i => <article className="panel incident-card" key={i.id}><div className="inline between"><span className={'priority priority-' + i.severity.toLowerCase()}>{severityLabels[i.severity]}</span><span className={'badge incident-' + i.status.toLowerCase()}>{incidentLabels[i.status]}</span></div><button className="tracking" onClick={() => open(i.shipmentId)}>{i.tracking}</button><h3>{i.title}</h3><p>{i.description}</p>{i.resolution && <div className="resolution"><strong>Solução registrada</strong><p>{i.resolution}</p></div>}<div className="incident-footer"><small>{date(i.createdAt)}</small>{writable && i.status !== 'RESOLVED' && <button className="text-button" onClick={() => update(i)}>Atender <ArrowRight size={15}/></button>}</div></article>)}</div>}
 </>;
}
export function CatalogScreen({ revision, admin, editParty, editVehicle }: { revision: number; admin: boolean; editParty: (kind: PartyKind, p?: Party) => void; editVehicle: (v?: Vehicle) => void }) {
 const [kind, setKind] = useState<PartyKind | 'VEHICLE'>('CUSTOMER');
 const { data, loading, error } = useData<(Party | Vehicle)[]>(kind === 'VEHICLE' ? '/vehicles' : '/parties/' + kind, revision);
 const labels = { CUSTOMER: 'Clientes', CARRIER: 'Transportadoras', DRIVER: 'Motoristas', VEHICLE: 'Veículos' };
 return <><div className="page-actions"><div><h2>Rede operacional</h2><p>Cadastros que conectam sua operação.</p></div>{admin && <button className="button primary" onClick={() => kind === 'VEHICLE' ? editVehicle() : editParty(kind)}><Plus size={17}/>Adicionar cadastro</button>}</div><div className="tabs">{Object.entries(labels).map(([k, v]) => <button className={kind === k ? 'active' : ''} key={k} onClick={() => setKind(k as typeof kind)}>{v}</button>)}</div>
  {!admin && <p className="muted">A edição dos cadastros está disponível para administradores.</p>}
  <section className="panel"><ErrorBox error={error}/>{loading ? <Loading/> : !data?.length ? <Empty>Nenhum cadastro encontrado. Adicione o primeiro para começar.</Empty> : <div className="table-scroll"><table><thead><tr><th>{kind === 'VEHICLE' ? 'Veículo' : 'Nome'}</th><th>{kind === 'VEHICLE' ? 'Transportadora' : 'E-mail'}</th><th>{kind === 'VEHICLE' ? 'Capacidade' : 'País'}</th><th>Situação</th>{admin && <th>Ação</th>}</tr></thead><tbody>{data.map(item => {
   const vehicle = 'plate' in item;
   return <tr key={item.id}><td><strong>{vehicle ? item.plate : item.name}</strong>{vehicle && <small>{item.model}</small>}</td><td>{vehicle ? item.carrierName : item.email}</td><td>{vehicle ? number(item.capacityKg) + ' kg' : item.country}</td><td><span className={'badge ' + (item.active ? 'status-delivered' : 'status-cancelled')}>{item.active ? 'Ativo' : 'Inativo'}</span></td>{admin && <td><button className="text-button" onClick={() => vehicle ? editVehicle(item) : editParty(kind as PartyKind, item)}>Editar</button></td>}</tr>;
  })}</tbody></table></div>}</section></>;
}
export function AssistantScreen() {
 const { data: status, error } = useData<AgentStatus>('/assistant/status');
 const [question, setQuestion] = useState(''), [busy, setBusy] = useState(false), [queryError, setQueryError] = useState('');
 const [messages, setMessages] = useState<{ question: string; response: AgentAnswer }[]>([]);
 async function ask(text: string) {
  if (!text.trim() || busy) return; setBusy(true); setQueryError(''); setQuestion('');
  try { const response = await post<AgentAnswer>('/assistant/query', { question: text }); setMessages(m => [...m, { question: text, response }]); }
  catch (e) { setQuestion(text); setQueryError(message(e)); } finally { setBusy(false); }
 }
 function submit(e: FormEvent) { e.preventDefault(); void ask(question); }
 return <div className="assistant-page"><div className="page-actions"><div><h2>Assistente operacional</h2><p>Consulte sua operação e avalie os próximos passos.</p></div><span className="badge status-delivered"><ShieldCheck size={14}/>Somente leitura</span></div>
  <div className="agent-mode"><Sparkles size={19}/><div><strong>{status?.provider === 'ollama' ? 'Modelo local · ' + status.model : 'Regras operacionais · sem modelo generativo'}</strong><p>{status?.provider === 'ollama' ? 'O modelo pode consultar ferramentas. Confira as fontes antes de decidir.' : 'Respostas calculadas com os dados cadastrados. Ative o Ollama quando quiser usar um modelo de IA.'}</p></div></div><ErrorBox error={error || queryError}/>
  <div className="chat-area">{!messages.length && <div className="chat-welcome"><span className="ai-symbol"><Sparkles size={32}/></span><h2>O que precisa de atenção hoje?</h2><p>Veja prioridades, consulte um rastreio ou encontre ocorrências abertas.</p><div className="suggestions">{['Quais cargas precisam de atenção hoje?', 'Quais ocorrências estão abertas?', 'Quais são os procedimentos em caso de atraso?'].map(q => <button key={q} onClick={() => ask(q)} disabled={busy}>{q}<ArrowRight size={16}/></button>)}</div></div>}
   {messages.map(({ question: q, response: r }) => <article key={r.runId} className="chat-exchange"><div className="question-bubble">{q}</div><div className="agent-response"><span className="ai-symbol small"><Sparkles size={17}/></span><div><strong>OrquestraLog <span className="muted">· {r.provider}</span></strong>{r.warning && <p className="warning">{r.warning}</p>}<div className="answer-text">{r.answer}</div><details><summary>Consultas e fontes</summary>{r.tools.map((t, n) => <p key={n}>{t.tool} — {t.description}</p>)}<p>Fontes: {r.sources.join(' · ')}</p><small>Registro: {r.runId} · {date(r.generatedAt)}</small></details></div></div></article>)}
   {busy && <div role="status" className="loading"><span className="spinner"/>Consultando a operação…</div>}
  </div><form className="chat-input" onSubmit={submit}><label className="sr-only" htmlFor="question">Pergunta ao assistente</label><textarea id="question" maxLength={2000} rows={2} value={question} onChange={e => setQuestion(e.target.value)} placeholder="Pergunte sobre cargas, ocorrências ou prioridades…" required/><button className="button primary" disabled={busy || !question.trim()} aria-label="Enviar pergunta"><Send size={20}/></button></form><p className="footnote">O assistente não altera cargas, contrata fretes ou envia mensagens. Cada pergunta é uma consulta independente.</p>
 </div>;
}
export function AuditScreen({ revision }: { revision: number }) {
 const [page, setPage] = useState(0); const { data, error, loading } = useData<Page<AuditEntry>>('/audit?page=' + page, revision);
 return <><div className="page-actions"><div><h2>Histórico de auditoria</h2><p>Alterações operacionais e consultas do assistente.</p></div><Activity size={22}/></div><section className="panel"><ErrorBox error={error}/>{loading ? <Loading/> : data && <><div className="table-scroll"><table><thead><tr><th>Data local</th><th>Usuário</th><th>Ação</th><th>Detalhes</th></tr></thead><tbody>{data.content.map(a => <tr key={a.id}><td>{date(a.occurredAt)}</td><td>{a.actor}</td><td><code>{a.action}</code></td><td>{a.detail}<small className="mono">{a.entityId}</small></td></tr>)}</tbody></table></div><div className="pagination"><span>{data.totalElements} registros</span><div className="inline"><button className="button" disabled={!page} onClick={() => setPage(p => p - 1)}>Anterior</button><button className="button" disabled={page + 1 >= data.totalPages} onClick={() => setPage(p => p + 1)}>Próxima</button></div></div></>}</section></>;
}
export function AboutScreen() {
 return <><div className="page-actions"><div><h2>Uma base para evoluir</h2><p>OrquestraLog · versão 0.2.0</p></div><Globe2 size={24}/></div><div className="about-grid"><section className="panel about-card"><Package size={26}/><h3>Operação conectada</h3><p>Cargas, clientes, parceiros, veículos, eventos e ocorrências em um único ambiente.</p><p>Modalidades: rodoviária, aérea, marítima e ferroviária. Motorista e veículo são atribuídos ao modal rodoviário.</p></section><section className="panel about-card"><Clock3 size={26}/><h3>Datas e indicadores</h3><p>Horários são armazenados em UTC e apresentados no fuso deste dispositivo: <strong>{Intl.DateTimeFormat().resolvedOptions().timeZone}</strong>.</p><p>Entrega no prazo = entregas confirmadas até a previsão vigente ÷ total entregue. Sem entregas, o indicador aparece como “—”.</p></section><section className="panel about-card"><Sparkles size={26}/><h3>Assistência verificável</h3><p>O modo padrão usa regras. A integração opcional com Ollama permite consultar ferramentas por um modelo local, com limites de chamadas e retorno às regras em caso de falha.</p><p>Nenhum provedor de IA pago é necessário para explorar o sistema.</p></section><section className="panel about-card"><ShieldCheck size={26}/><h3>Próximas evoluções</h3><p>Integrações com rastreamento e TMS, documentos com busca, isolamento por empresa, gestão de usuários e previsões de entrega.</p><p>Esta versão é um piloto local. Dados de exemplo são fictícios. Antes de disponibilizar a operação na internet, planeje autenticação corporativa, HTTPS, backups e controles de acesso por cliente.</p></section></div></>;
}
