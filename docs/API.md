# API HTTP · v0.1.0

Base local compilada: `http://localhost:8090/api`. Desenvolvimento Maven: porta 8080. Autenticação: cabeçalho `Authorization: Basic <base64(usuario:senha)>`; as senhas dependem do perfil de execução. JSON em gravações. Datas ISO-8601 com fuso, preferencialmente UTC (`Z`).

## Endpoints

| Método | Caminho | Resultado / permissão de escrita |
| --- | --- | --- |
| GET | `/me` | Usuário, perfil, flag demo e versão |
| GET | `/dashboard` | Indicadores e fila de atenção |
| GET | `/parties/{kind}` | Clientes/transportadoras/motoristas |
| POST | `/parties/{kind}` | Cria cadastro; ADMIN |
| PUT | `/parties/{kind}/{id}` | Atualiza cadastro; ADMIN |
| GET | `/vehicles` | Veículos |
| POST | `/vehicles` | Cria veículo; ADMIN |
| PUT | `/vehicles/{id}` | Atualiza veículo; ADMIN |
| GET | `/shipments` | Lista paginada |
| POST | `/shipments` | Cria carga; ADMIN/OPERATOR |
| GET | `/shipments/{id}` | Carga + eventos + ocorrências |
| PUT | `/shipments/{id}` | Atualiza dados; ADMIN/OPERATOR |
| POST | `/shipments/{id}/events` | Registra posição/status; ADMIN/OPERATOR |
| GET | `/shipments/export.csv` | Exporta todas as cargas do filtro |
| GET | `/incidents` | Lista ocorrências |
| POST | `/incidents` | Abre ocorrência; ADMIN/OPERATOR |
| PATCH | `/incidents/{id}` | Atende/resolve; ADMIN/OPERATOR |
| GET | `/assistant/status` | Configuração e limites do assistente |
| POST | `/assistant/query` | Consulta assistente; todos os perfis |
| GET | `/audit` | Auditoria paginada; ADMIN |

Fora da base `/api`, `GET /actuator/health` retorna a saúde resumida e não exige login.

## Valores e filtros

`kind`: `CUSTOMER`, `CARRIER`, `DRIVER`.

`GET /shipments?q=Curitiba&status=IN_TRANSIT&overdue=false&page=0&size=20`

Busca por rastreio, cliente, descrição, origem ou destino; pesquisa sem distinção entre maiúsculas/minúsculas, mas a equivalência de acentos depende do banco. Página começa em zero. Tamanho é limitado entre 1 e 100. Status e `overdue` são opcionais. O CSV aplica os mesmos filtros, ignorando paginação.

Paginação: `{ "content": [], "totalElements": 0, "totalPages": 0, "page": 0, "size": 20 }`.

`GET /incidents?status=OPEN`; sem status retorna todas. Auditoria aceita `page` e `size`.

## Exemplos de corpos

Cadastro (`active` deve ser enviado explicitamente):

```json
{ "name": "Cliente Exemplo", "email": "operacao@example.com", "country": "BR", "active": true, "version": 0 }
```

Veículo:

```json
{ "plate": "DEMO-002", "model": "Caminhão", "capacityKg": 12000.00, "carrierId": "UUID_DA_TRANSPORTADORA", "active": true, "version": 0 }
```

Carga: substitua os identificadores pelos UUIDs retornados nos cadastros. Os textos `UUID_...` são marcadores de documentação, não valores válidos para enviar.

```json
{
  "description": "Componentes industriais",
  "customerId": "UUID_DO_CLIENTE",
  "carrierId": "UUID_DA_TRANSPORTADORA",
  "driverId": null,
  "vehicleId": null,
  "origin": "São Paulo",
  "originCountry": "BR",
  "destination": "Curitiba",
  "destinationCountry": "BR",
  "transportMode": "ROAD",
  "priority": "HIGH",
  "eta": "2027-01-05T18:00:00Z",
  "weightKg": 800.00,
  "freightAmount": 2400.00,
  "currency": "BRL",
  "version": 0
}
```

Modal: `ROAD`, `AIR`, `SEA`, `RAIL`. Prioridade: `LOW`, `NORMAL`, `HIGH`, `CRITICAL`.

Movimentação, com a versão retornada pela última leitura da carga:

```json
{ "status": "PICKED_UP", "location": "São Paulo", "note": "Coleta confirmada pela operação.", "version": 0 }
```

Status: `PLANNED`, `PICKED_UP`, `IN_TRANSIT`, `CUSTOMS`, `OUT_FOR_DELIVERY`, `DELIVERED`, `CANCELLED`. A API valida as transições permitidas.

Ocorrência:

```json
{ "shipmentId": "UUID_DA_CARGA", "title": "Atraso na coleta", "description": "Coleta não realizada no horário combinado.", "severity": "HIGH" }
```

Gravidade: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`. Atualização:

```json
{ "status": "RESOLVED", "resolution": "Coleta confirmada e previsão revisada pela equipe.", "version": 0 }
```

Situação: `OPEN`, `IN_PROGRESS`, `RESOLVED`. `resolution` é obrigatória para resolver. Ajustar a previsão da carga é uma operação separada.

Assistente:

```json
{ "question": "Quais cargas precisam de atenção hoje?" }
```

Retorna `runId`, `provider`, `answer`, `warning`, `tools`, `sources` e `generatedAt`. `provider` indica `rules`, `ollama:<modelo>` ou `rules-fallback`. O fallback retorna HTTP 200 com `warning`, porque existe uma resposta válida pelas regras.

## Erros

| HTTP | Significado |
| --- | --- |
| 400 | Corpo, enum, data, país, moeda ou campo inválido |
| 401 | Credencial ausente/incorreta |
| 403 | Perfil sem permissão |
| 404 | Identificador inexistente |
| 409 | Transição, associação, capacidade, duplicidade ou versão em conflito |
| 429 | Assistente ocupado, com duas consultas já em andamento |

Erros da aplicação usam `application/problem+json`, com `status`, `title` e/ou `detail`. Não faça retry automático de gravações sem reler o estado. Para eventos externos futuros, idempotência será adicionada antes da integração.

## Rastreamento integrado (v0.2.0)

Contrato, exemplos, códigos HTTP, idempotência e permissões em [RASTREAMENTO.md](RASTREAMENTO.md).
