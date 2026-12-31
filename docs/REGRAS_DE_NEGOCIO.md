# Regras de negócio · v0.1.0

## Identidade e acesso

| Operação | Administrador | Operador | Consulta |
| --- | --- | --- | --- |
| Painel, cargas, cadastros e ocorrências | Ler | Ler | Ler |
| Cadastrar/editar cadastros e veículos | Sim | Não | Não |
| Criar/editar cargas e movimentações | Sim | Sim | Não |
| Abrir/atender ocorrências | Sim | Sim | Não |
| Consultar assistente e exportar CSV | Sim | Sim | Sim |
| Consultar auditoria | Sim | Não | Não |

Autorização é aplicada no servidor. Não há criação de usuários nesta versão; os três perfis são configurados por variáveis de ambiente.

## Cargas

- Código `OLG-ANO-XXXXXXXX` gerado pelo servidor. Não pode ser alterado.
- Cliente e transportadora são obrigatórios, ativos e do tipo correto. Motorista é opcional e deve ser do tipo motorista ativo.
- Veículo opcional deve estar ativo, pertencer à transportadora selecionada e comportar o peso da carga individual.
- Motorista e veículo somente para modal rodoviário nesta versão.
- Origem/destino exigem cidade e país ISO 3166-1 de duas letras reconhecido pelo Java.
- Peso deve ser positivo; frete pode ser zero. Duas casas decimais, até 12 dígitos inteiros.
- Moeda deve ser reconhecida por `java.util.Currency`. Não há conversão cambial.
- Previsão é um instante obrigatório; datas passadas são aceitas para registrar operação já em andamento.
- Criação inicia como planejada e registra o primeiro evento. Atualizar dados não altera o status.
- Alterações exigem a versão atual. Uma gravação com versão antiga retorna HTTP 409.
- Cargas entregues ou canceladas não podem ser editadas ou receber novas movimentações.
- Um evento pode manter o mesmo status enquanto a carga estiver ativa. Mesmo assim, incrementa a versão da carga.
- O horário do evento é o horário UTC do servidor, não um valor fornecido pelo usuário.
- A entrega confirmada preenche `deliveredAt`. Cancelar preserva os eventos e ocorrências existentes.

```mermaid
flowchart TD
    P["Planejada"] --> C["Coletada"]
    C --> T["Em trânsito"]
    T --> A["Na alfândega"]
    A --> T
    T --> R["Em entrega"]
    A --> R
    R --> E["Entregue"]
```

Qualquer estado ativo permite cancelamento. O diagrama omite essa ligação repetida e as movimentações que mantêm o mesmo estado.

## Ocorrências

- Vínculo obrigatório com carga existente. Não se abre ocorrência em carga cancelada.
- Uma carga entregue ainda pode ter ocorrência, por exemplo, avaria identificada no recebimento.
- Gravidade: baixa, média, alta ou crítica. Situação inicial: aberta.
- Pode passar de aberta para em atendimento ou diretamente para resolvida.
- Em atendimento não volta para aberta. Resolvida é final nesta versão.
- Resolver exige texto não vazio descrevendo a solução e registra `resolvedAt` no servidor.
- A resolução não altera automaticamente o status ou a previsão da carga.

## Cadastros e auditoria

- Cadastros são inativados; não há exclusão física pela API.
- Inativar preserva vínculos históricos. Novas gravações de cargas exigem cadastros ativos.
- A placa/identificação de veículo é única após normalização para maiúsculas.
- O veículo não pode trocar de transportadora enquanto estiver associado a carga ativa.
- A auditoria é gravada na mesma transação da mudança. Se a mudança falhar, o evento de sucesso não é salvo.
- Não há função de editar ou excluir a auditoria na API. Administradores do banco ainda possuem acesso direto; não é armazenamento inviolável.

## Indicadores

- **Ativa:** status diferente de entregue/cancelada.
- **Prazo vencido:** carga ativa com `eta < agora`.
- **Pontualidade:** entregas com `deliveredAt <= eta` dividido por todas as entregas, em percentual. Sem entregas, retorna `null` e a tela mostra “—”. Considera a previsão vigente, não um SLA contratual imutável.
- **Ocorrências abertas:** aberta ou em atendimento, independentemente do status da carga.
- **Fila de atenção:** cargas ativas vencidas, com ocorrência aberta ou prioridade crítica; críticas primeiro, depois menor previsão. Mostra até 25.
- **Fretes contratados:** soma por moeda, excluindo canceladas. Não representa receita recebida, lucro ou resultado contábil.
- **Distribuição por modal:** todas as cargas, incluindo entregues/canceladas.

## Assistente

Somente consultas. As ferramentas não modificam dados, fazem pagamentos, enviam mensagens ou contratam fretes. O modo por regras responde apenas aos tipos de consulta implementados; o modo Ollama pode compor respostas usando as ferramentas permitidas. Toda pergunta registra usuário, provedor, resposta e ferramentas em `agent_run`, sem gravar senhas.

## Eventos integrados

Origem e identificador formam uma chave única imutável. Reenvio idêntico não repete a movimentação. Rejeições preservam o motivo e exigem ação explícita para reprocessar; eventos aplicados nunca são aplicados novamente. Validação de status, ordem cronológica e proteção de cargas finalizadas permanecem no backend. Veja [contrato e limites](RASTREAMENTO.md).
