# Evolução do OrquestraLog

## 0.1.0 — Base entregue

Operação local, cargas, cadastros, movimentações, ocorrências, métricas, auditoria, perfis, CSV, regras e conexão opcional ao Ollama.

## 0.2.0 — Central de rastreamento entregue

- Contrato genérico autenticado para recebimento de eventos.
- Persistência, idempotência por origem/identificador, rejeições com motivo e reprocessamento manual.
- Origem e identificador externo no histórico, validação de ordem e testes concorrentes.
- Tela de rastreamento com filtros, paginação e permissões.
- Separação de Vitest e Playwright na CI.

Detalhes e limites: [rastreamento](RASTREAMENTO.md).

## 0.2.1 — Recuperação e execução local

- Recuperação opcional de recebimentos PENDING antigos, com lote e intervalo configuráveis.
- Rechecagem de estado sob bloqueio; APPLIED e REJECTED não entram no ciclo automático.
- API autenticada e painel com estado da recuperação.
- Carregamento de `.env`, modo PostgreSQL explícito, porta configurável e atualizador protegido.

## 0.2.x — Integração específica e escala

- Contrato para eventos externos e adaptador de uma transportadora escolhida.
- Política persistente de falhas transitórias e backoff para a recuperação.
- Atualização automática do histórico, com origem do dado e monitoramento de disponibilidade.
- Agregações de indicadores no banco e paginação dos cadastros/ocorrências.
- Testes de contrato com respostas reais anonimizadas fornecidas pela empresa.

## 0.3 — Documentos e conhecimento

- Upload controlado, classificação e extração de informações de documentos.
- Busca com fontes e controle de acesso aos documentos.
- Comparação de campos entre documentos e carga, com revisão humana.
- RAG com avaliação de recuperação e qualidade das respostas.

## 0.4 — Operação empresarial

- Usuários persistidos, SSO/OIDC e segregação por empresa/cliente/filial.
- Aprovações de mudanças de custo e plano de transporte.
- Múltiplos trechos, atribuições por viagem e disponibilidade de frota.
- Observabilidade, backup/restore exercitados e processamento assíncrono quando necessário.

## 0.5 — Planejamento e previsões

- Histórico suficiente para modelos de ETA e avaliação por rota/modal.
- Comparação de opções de transporte com tarifas e disponibilidade verificadas.
- Experimentos com agentes especializados somente quando o fluxo exigir coordenação adicional.

A ordem pode mudar conforme os dados e o primeiro problema real. A próxima etapa sugerida é escolher uma rota, uma integração de rastreio e um indicador de sucesso mensurável.
