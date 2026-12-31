import { test, expect, type Page } from '@playwright/test';
async function login(page: Page, username = 'admin', password = 'Orquestra@Local2026') {
 await page.goto('/'); await page.getByLabel('Usuário', { exact: true }).fill(username); await page.getByLabel('Senha', { exact: true }).fill(password);
 await page.getByRole('button', { name: 'Entrar no workspace' }).click(); await expect(page.getByText('Fila de atenção', { exact: false }).first()).toBeVisible();
}
test('painel, temas, navegação e dados no servidor', async ({ page }) => {
 const errors: string[] = []; page.on('pageerror', e => errors.push(e.message));
 await login(page); await page.getByLabel('Tema', { exact: true }).selectOption('light'); await expect(page.locator('html')).toHaveAttribute('data-theme', 'light');
 await page.getByLabel('Tema', { exact: true }).selectOption('moderate'); await page.getByLabel('Tema', { exact: true }).selectOption('dark');
 await page.screenshot({ path: '../docs/orquestralog-dashboard.png', fullPage: true });
 await page.getByRole('button', { name: 'Cargas', exact: true }).click(); await page.getByLabel('Pesquisar cargas').fill('Frankfurt');
 await expect(page.getByRole('button', { name: /^OLG-\d{4}-00000001$/ })).toBeVisible();
 await page.getByRole('button', { name: /^OLG-\d{4}-00000001$/ }).click();
 await expect(page.getByRole('dialog').getByRole('heading', { name: 'Histórico de movimentações' })).toBeVisible();
 await page.getByLabel('Fechar janela').click(); expect(errors).toEqual([]);
});
test('cadastra carga, registra posição, abre e resolve ocorrência', async ({ page }) => {
 await login(page); await page.getByRole('button', { name: 'Cargas', exact: true }).click(); await page.getByRole('button', { name: 'Nova carga', exact: true }).click();
 const dialog = page.getByRole('dialog');
 await dialog.getByLabel('Descrição da carga *', { exact: true }).fill('E2E Carga de validação');
 await dialog.getByLabel('Cliente *', { exact: true }).selectOption({ label: 'Aurora Comércio Global' });
 await dialog.getByLabel('Transportadora *', { exact: true }).selectOption({ label: 'Atlas Transportes Demo' });
 await dialog.getByLabel('Cidade de origem *', { exact: true }).fill('São Paulo'); await dialog.getByLabel('Cidade de destino *', { exact: true }).fill('Curitiba');
 await dialog.getByLabel('Peso em kg *', { exact: true }).fill('250'); await dialog.getByLabel('Valor do frete *', { exact: true }).fill('1200');
 await dialog.getByRole('button', { name: 'Salvar carga' }).click();
 await expect(dialog.getByRole('heading', { name: 'E2E Carga de validação', exact: true })).toBeVisible();
 await dialog.getByLabel('Status *', { exact: true }).selectOption('PICKED_UP'); await dialog.getByLabel('Local confirmado *', { exact: true }).fill('Terminal E2E');
 await dialog.getByLabel('Descrição *', { exact: true }).fill('Coleta confirmada pelo teste de navegador.'); await dialog.getByRole('button', { name: 'Registrar movimentação', exact: true }).click();
 await expect(dialog.getByText('Coletada · Terminal E2E')).toBeVisible(); await dialog.getByRole('button', { name: 'Abrir ocorrência', exact: true }).click();
 await page.getByRole('dialog').getByLabel('Título *', { exact: true }).fill('E2E Conferência de coleta');
 await page.getByRole('dialog').getByLabel('Descrição *', { exact: true }).fill('Aguardando confirmação documental de teste.');
 await page.getByRole('dialog').getByRole('button', { name: 'Abrir ocorrência', exact: true }).click();
 await expect(page.getByRole('dialog')).not.toBeVisible(); await page.getByRole('button', { name: 'Ocorrências', exact: true }).click();
 const card = page.locator('article').filter({ has: page.getByRole('heading', { name: 'E2E Conferência de coleta' }) });
 await card.getByRole('button', { name: 'Atender', exact: false }).click(); await page.getByRole('dialog').getByLabel('Situação', { exact: true }).selectOption('RESOLVED');
 await page.getByRole('dialog').getByLabel('Solução aplicada *', { exact: true }).fill('Documentos conferidos e coleta confirmada.');
 await page.getByRole('dialog').getByRole('button', { name: 'Atualizar ocorrência' }).click(); await expect(card.getByText('Resolvida', { exact: true })).toBeVisible();
});
test('assistente apresenta consultas e fontes sem alterar cargas', async ({ page }) => {
 await login(page); await page.getByRole('button', { name: 'Assistente', exact: false }).first().click();
 await page.getByRole('button', { name: 'Quais ocorrências estão abertas?', exact: false }).click();
 await expect(page.getByText('Há 3 ocorrência(s) não resolvida(s).', { exact: false })).toBeVisible();
 await page.getByText('Consultas e fontes', { exact: true }).click(); await expect(page.getByText('Fontes: /api/dashboard · /api/incidents', { exact: true })).toBeVisible();
});
test('perfil consulta e layout de celular', async ({ page }) => {
 await page.setViewportSize({ width: 390, height: 844 }); await login(page, 'consulta', 'Consulta@Local2026');
 await page.getByLabel('Abrir menu').click(); await page.getByRole('button', { name: 'Cargas', exact: true }).click();
 await expect(page.getByRole('heading', { name: 'Gestão de cargas' })).toBeVisible(); await expect(page.getByRole('button', { name: 'Nova carga' })).toHaveCount(0);
 await expect(page.getByRole('button', { name: 'Auditoria', exact: true })).toHaveCount(0);
 await page.screenshot({ path: '../docs/orquestralog-mobile.png', fullPage: true });
 const dimensions = await page.evaluate(() => ({ viewport: innerWidth, body: document.documentElement.scrollWidth }));
 expect(dimensions.body).toBeLessThanOrEqual(dimensions.viewport);
});

test('recebe evento integrado, reprocessa rejeição e reconhece reenvio', async ({ page }) => {
 await login(page);
 const auth = 'Basic ' + Buffer.from('admin:Orquestra@Local2026').toString('base64');
 const shipments = await page.request.get('/api/shipments?size=100', { headers: { Authorization: auth } });
 const list = await shipments.json();
 const shipment = list.content.find((s: { status: string }) => s.status === 'PLANNED');
 expect(shipment).toBeTruthy();
 await page.getByRole('button', { name: 'Rastreamento', exact: true }).click();
 await page.getByLabel('Rastreio da carga *', { exact: true }).fill(shipment.tracking);
 await page.getByLabel('Identificador do evento *', { exact: true }).fill('e2e-transit-' + shipment.id);
 await page.getByLabel('Status recebido *', { exact: true }).selectOption('IN_TRANSIT');
 await page.getByLabel('Local do evento *', { exact: true }).fill('Terminal integração E2E');
 await page.getByLabel('Descrição do evento *', { exact: true }).fill('Evento para validar reprocessamento.');
 const sourceTime = new Date(Date.now() + 60000).toISOString();
 // Keep the source event later than the missing predecessor, regardless of the browser timezone.
 const localTime = new Date(Date.parse(sourceTime) - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 16);
 await page.getByLabel('Horário do evento *', { exact: true }).fill(localTime);
 await page.getByRole('button', { name: 'Receber evento', exact: true }).click();
 await expect(page.getByRole('status').filter({ hasText: 'Rejeitado' })).toBeVisible();
 const row = page.getByRole('row').filter({ hasText: 'e2e-transit-' + shipment.id });
 await expect(row.getByText('Rejeitado', { exact: true })).toBeVisible();
 const predecessor = await page.request.post('/api/integrations/tracking/events', { headers: { Authorization: auth }, data: {
  source: 'E2E-CARRIER', eventId: 'e2e-pickup-' + shipment.id, tracking: shipment.tracking,
  status: 'PICKED_UP', location: 'Coleta E2E', note: 'Coleta confirmada.', occurredAt: new Date().toISOString(),
 }});
 expect(predecessor.status()).toBe(201);
 await row.getByRole('button', { name: 'Reprocessar', exact: true }).click();
 await expect(page.getByRole('row').filter({ hasText: 'e2e-transit-' + shipment.id }).getByText('Aplicado', { exact: true })).toBeVisible();
 const detail = await page.request.get('/api/shipments/' + shipment.id, { headers: { Authorization: auth } });
 const detailData = await detail.json();
 expect(detailData.shipment.status).toBe('IN_TRANSIT');
 await page.getByRole('button', { name: 'Receber evento', exact: true }).click();
 await expect(page.getByRole('status').filter({ hasText: 'evento já recebido' })).toBeVisible();
 await expect(page.getByRole('row').filter({ hasText: 'e2e-transit-' + shipment.id }).getByText('Aplicado', { exact: true })).toBeVisible();
 await expect(page.getByRole('button', { name: 'Receber evento', exact: true })).toBeEnabled();
 await page.screenshot({ path: '../docs/orquestralog-tracking.png', fullPage: true });
 const afterReplay = await page.request.get('/api/shipments/' + shipment.id, { headers: { Authorization: auth } });
 expect((await afterReplay.json()).events.length).toBe(detailData.events.length);
});

test('consulta pode ler rastreamento mas não recebe nem reprocessa eventos', async ({ page }) => {
 await page.setViewportSize({ width: 390, height: 844 });
 await login(page, 'consulta', 'Consulta@Local2026');
 await page.getByLabel('Abrir menu').click();
 await page.getByRole('button', { name: 'Rastreamento', exact: true }).click();
 await expect(page.getByRole('heading', { name: 'Central de rastreamento', exact: true })).toBeVisible();
 await expect(page.getByLabel('Recuperação de pendentes').getByText('Recuperação automática desativada', { exact: true })).toBeVisible();
 await expect(page.getByRole('button', { name: 'Receber evento', exact: true })).toHaveCount(0);
 await expect(page.getByRole('button', { name: 'Reprocessar', exact: true })).toHaveCount(0);
 expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
});
