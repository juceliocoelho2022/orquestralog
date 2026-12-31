# Rastreamento integrado · v0.2.0

A central recebe um contrato genérico de movimentação, guarda o recebimento e aplica as regras do fluxo de cargas. O envio manual da tela **Rastreamento** permite testar a integração sem um serviço externo. Não há consulta automática, GPS, webhook público, autenticação de transportadora ou conector de fornecedor nesta versão.

## Experimente na interface

1. Em **Cargas**, copie o rastreio de uma carga planejada.
2. Abra **Rastreamento**, mantenha uma origem como `DEMO-CARRIER` e informe um identificador exclusivo.
3. Selecione **Coletada**, preencha local, horário e descrição e clique em **Receber evento**.
4. Confira a situação **Aplicado** e consulte o histórico da carga: origem e identificador externo acompanham a movimentação.
5. Reenvie o mesmo conteúdo com a mesma origem e identificador: o recebimento é reconhecido sem nova movimentação.
6. Para testar rejeição, envie **Em trânsito** para outra carga ainda planejada. O motivo aparece na central. Receba a coleta com outro identificador e horário anterior ao evento rejeitado; depois use **Reprocessar** no evento em trânsito.

Um identificador reutilizado com conteúdo diferente recebe conflito. **Novo identificador** prepara uma nova movimentação. A tela não altera o conteúdo de um evento já recebido.

## Contrato HTTP

Todos os caminhos exigem autenticação. São usados os mesmos usuários locais da aplicação. A API não deve ser exposta diretamente à internet como webhook de transportadora.

| Método | Caminho | Perfis | Resultado |
| --- | --- | --- | --- |
| POST | `/api/integrations/tracking/events` | ADMIN / OPERATOR | Recebe e tenta aplicar um evento |
| GET | `/api/integrations/tracking/events` | ADMIN / OPERATOR / VIEWER | Lista paginada, filtros `q`, `state`, `page`, `size` |
| POST | `/api/integrations/tracking/events/{id}/retry` | ADMIN / OPERATOR | Reprocessa pendente ou rejeitado; aplicado permanece inalterado |
| GET | `/api/integrations/tracking/summary` | ADMIN / OPERATOR / VIEWER | Totais da central por situação |

```json
{
  "source": "DEMO-CARRIER",
  "eventId": "coleta-2026-001",
  "tracking": "COPIE-O-RASTREIO-EXISTENTE",
  "status": "PICKED_UP",
  "location": "Terminal São Paulo",
  "note": "Coleta confirmada no terminal.",
  "occurredAt": "2026-12-31T14:00:00Z"
}
```

Ajuste o rastreio e o instante do exemplo à base local. Horários devem conter fuso, como `Z` para UTC ou `-03:00`. Não use a data fixa do exemplo em um evento novo.

`source` aceita de 1 a 64 caracteres: letras ASCII, dígitos, ponto, sublinhado e hífen, iniciando com letra ou dígito. É normalizado para maiúsculas. `eventId` tem até 120 caracteres e diferencia maiúsculas de minúsculas. Rastreio tem até 40, local até 160 e descrição até 1000 caracteres. Campos de texto são aparados. Instantes são normalizados para microssegundos antes da comparação e armazenamento.

| HTTP | Significado |
| --- | --- |
| 201 | Novo recebimento persistido; confira `state` para saber se foi aplicado ou rejeitado |
| 200 | Reenvio idêntico reconhecido (`duplicate=true`), consulta ou reprocessamento concluído |
| 400 | Campos ou formatos inválidos; não gera recebimento |
| 401 / 403 | Autenticação ou perfil insuficiente |
| 404 | Identificador de recebimento inexistente no reprocessamento |
| 409 | Origem e identificador já existem com outro conteúdo, ou conflito transacional |

A resposta traz `id`, origem, identificador, conteúdo normalizado, horários de recebimento/processamento, `state`, `reason`, `attempts` e `duplicate`. A marca `duplicate` descreve a resposta da requisição; não é uma situação persistida nem substitui `state`.

## Situações e recuperação

- **PENDING**: recebimento gravado, ainda sem processamento concluído. Pode permanecer assim se o processo parar entre as duas transações. O operador pode reprocessar depois da reinicialização.
- **APPLIED**: carga, movimentação, recebimento e auditoria confirmados em uma única transação. Novas tentativas não repetem a movimentação.
- **REJECTED**: rejeição de negócio com motivo e contagem de tentativas preservados. Um reenvio idêntico não dispara nova tentativa; o operador escolhe quando reprocessar.

São rejeitados: rastreio ausente, transição não permitida, evento anterior à última movimentação confirmada e horário mais de cinco minutos no futuro. Cargas entregues ou canceladas continuam protegidas pelas regras existentes. Em entrega confirmada, `deliveredAt` usa o instante fornecido pela origem; esse instante alimenta o indicador de pontualidade.

A ordem é validada pelo instante e pelo fluxo de status. Não há reordenação automática, correção do conteúdo de um evento nem busca de etapas faltantes. Eventos com o mesmo instante podem ser aceitos se a transição for válida. Horário da origem é um dado declarado pelo usuário autenticado, não uma evidência verificada com a transportadora.

## Persistência e concorrência

A migração Flyway **V2** cria `inbound_tracking_event` e acrescenta `source` e `external_event_id` ao histórico. Registros antigos recebem origem `manual`; a migração V1 é preservada. Faça backup antes de atualizar uma base importante. Não execute a versão 0.1 depois de migrar sem um plano de restauração.

A restrição única `(source,event_key)` resolve colisões de recebimento no banco. Conflitos concorrentes são relidos em uma nova transação; o conteúdo original é imutável. O processamento bloqueia o recebimento e a carga no banco, incluindo incrementos da versão de carga. Testes com quatro entregas simultâneas da mesma chave verificam uma única movimentação.

O registro inicial e o processamento são duas transações deliberadas: uma falha transitória na segunda deixa um recebimento recuperável. O processamento de entrada é síncrono. A v0.2.1 acrescenta um worker opcional para recuperar PENDING antigos; rejeitados continuam manuais. Não há fila distribuída, backoff persistente, isolamento por empresa ou identidade própria de serviço. Esses recursos e um adaptador específico dependem do contrato e da transportadora escolhidos.
