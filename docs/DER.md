# Modelo de dados

As tabelas são criadas pela migração `V1__initial.sql`. Identificadores são UUID; datas são instantes UTC; valores monetários e pesos usam `NUMERIC(14,2)`.

```mermaid
erDiagram
    PARTY ||--o{ SHIPMENT : "cliente / transportadora / motorista"
    PARTY ||--o{ VEHICLE : "transportadora"
    VEHICLE o|--o{ SHIPMENT : "atribuição opcional"
    SHIPMENT ||--o{ TRACKING_EVENT : "movimentações"
    SHIPMENT ||--o{ INCIDENT : "ocorrências"
    PARTY {
        uuid id PK
        bigint version
        varchar kind
        varchar name
        varchar email
        varchar country
        boolean active
        timestamp created_at
    }
    VEHICLE {
        uuid id PK
        bigint version
        varchar plate UK
        varchar model
        decimal capacity_kg
        uuid carrier_id FK
        boolean active
    }
    SHIPMENT {
        uuid id PK
        bigint version
        bigint event_sequence
        varchar tracking UK
        varchar description
        uuid customer_id FK
        uuid carrier_id FK
        uuid driver_id FK
        uuid vehicle_id FK
        varchar origin
        varchar origin_country
        varchar destination
        varchar destination_country
        varchar transport_mode
        varchar status
        varchar priority
        timestamp eta
        timestamp delivered_at
        decimal weight_kg
        decimal freight_amount
        varchar currency
        timestamp created_at
    }
    TRACKING_EVENT {
        uuid id PK
        uuid shipment_id FK
        varchar status
        varchar location
        varchar note
        varchar actor
        timestamp occurred_at
    }
    INCIDENT {
        uuid id PK
        bigint version
        uuid shipment_id FK
        varchar title
        varchar description
        varchar severity
        varchar status
        varchar resolution
        timestamp created_at
        timestamp resolved_at
    }
```

Tabelas de registro, independentes do diagrama operacional:

| Tabela | Colunas |
| --- | --- |
| `audit_entry` | id, actor, action, entity_id, detail, occurred_at |
| `agent_run` | id, actor, question, provider, answer, tools, created_at |

`actor` é o login atual; não há tabela de usuários nesta versão. `party.kind` diferencia `CUSTOMER`, `CARRIER` e `DRIVER`; os tipos dos relacionamentos são validados na camada de serviço. Índices iniciais cobrem status/previsão de carga, cliente, eventos por carga/data e situação/gravidade de ocorrências.

## Extensão V2

`inbound_tracking_event`: recebimento persistente com PK `id`, chave única `(source,event_key)`, conteúdo imutável, `state`, `reason`, `attempts`, horários e FK opcional `applied_event_id → tracking_event.id`. O rastreio é texto, permitindo preservar eventos para uma carga ainda ausente. `tracking_event` recebe `source` (padrão `manual`) e `external_event_id` opcionais para o histórico.
