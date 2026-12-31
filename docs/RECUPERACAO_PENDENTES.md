# Recuperação de pendentes · v0.2.1

A recepção confirma o registro antes de processar a carga. Se houver uma interrupção entre essas transações, o recebimento pode permanecer `PENDING`. O worker opcional seleciona os mais antigos e tenta concluir o processamento.

O padrão é **desativado**. Para habilitar no Windows com PostgreSQL existente:

```powershell
.\Iniciar-OrquestraLog.ps1 -Modo PostgreSQL -Porta 8091 -RecuperacaoPendentes
```

No IntelliJ, use a pasta principal como Working directory e o argumento `--app.tracking.recovery.enabled=true`. A configuração base importa o `.env` da pasta de trabalho; senhas da aplicação são diferentes da senha do banco. O inicializador não encerra processos que ocupam uma porta: informe outra porta ou encerre a instância anterior.

| Propriedade / chave no .env | Padrão | Comportamento |
| --- | --- | --- |
| `APP_TRACKING_RECOVERY_ENABLED` | `false` | Habilita o worker |
| `TRACKING_RECOVERY_BATCH_SIZE` | `20` | Até 100 candidatos por passagem; mínimo 1 |
| `TRACKING_RECOVERY_MIN_AGE_SECONDS` | `60` | Idade mínima de 1 a 86400 s antes de selecionar um pendente |
| `TRACKING_RECOVERY_DELAY_MS` | `30000` | Intervalo após terminar a passagem anterior |
| `TRACKING_RECOVERY_INITIAL_DELAY_MS` | `30000` | Espera inicial após iniciar o agendamento |

O endpoint autenticado `GET /api/integrations/tracking/recovery` informa `enabled`, `batchSize`, `minAgeSeconds` e `delayMs`. Não expõe senhas e não permite alterar a configuração pela API. A central mostra essas informações aos usuários autenticados.

O estado é rechecado depois de bloquear o recebimento na transação. Se uma requisição ou outra instância já mudou o estado, a recuperação ignora o registro. Eventos `APPLIED` não se repetem; `REJECTED` exigem revisão/reprocessamento explícito. Uma rejeição de negócio durante a recuperação fica registrada e não entra novamente no ciclo. A auditoria registra `TRACKING_RECOVERED` com ator `system` nas passagens do agendador.

Uma falha transitória com rollback mantém o pendente para uma próxima passagem. Não há política de backoff persistente, fila distribuída ou garantia de ausência de starvation durante falhas contínuas nos registros mais antigos. O lote limita candidatos, e não um tempo máximo de execução. Cada instância habilitada pode selecionar candidatos; os bloqueios e a rechecagem protegem o processamento.

A v0.2.1 usa o mesmo esquema V2 da v0.2.0, sem migração adicional. O atualizador preserva `.env`, dados e configurações existentes; valida hashes dos arquivos controlados antes de escrever, guarda cópias em `backups` e pode ser reaplicado. Alterações locais desconhecidas nos arquivos controlados interrompem a instalação para evitar sobrescrita. O rollback de escrita cobre as fontes; uma falha posterior no build deixa as fontes instaladas e o backup disponível.
