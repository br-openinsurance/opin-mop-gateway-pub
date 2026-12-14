# Fórmula do header `path` MOP (specs em `swagger/v2/`)

Referência para montar o header **`path`** enviado ao `POST /v1/anonymize/data`, a partir de um arquivo OpenAPI em `src/main/resources/swagger/v2/`.

> **Escopo:** o header `path` cobre **somente** operações das APIs Open Insurance indexadas em `swagger/v2/` (consents, customers, `insurance-*`, `quote-*`, `products-services`, etc.). **Endpoints OAuth/FAPI não entram no escopo** — veja [Fora do escopo: OAuth e token endpoint](#fora-do-escopo-oauth-e-token-endpoint).

---

## Fórmula

```
path_MOP = normalize( basePath + operationPath )
```

Onde:

| Símbolo | Origem no YAML | Descrição |
|---------|----------------|-----------|
| **basePath** | `servers[0].url` | Apenas o **path** da URL (sem host, sem query). Ex.: `https://api.seguro.com.br/open-insurance/consents/v3` → `/open-insurance/consents/v3` |
| **operationPath** | chave em `paths:` | Path relativo da operação. Ex.: `/consents`, `/consents/{consentId}`, `/lead/request` |
| **normalize()** | — | Garante `/` inicial, remove `/` final (exceto raiz), substitui `{param}` por valores reais |

### Concatenação

```
basePath     = /open-insurance/consents/v3
operationPath = /consents
path_MOP     = /open-insurance/consents/v3/consents
```

Regra: **não** duplicar barra entre base e operação (`base` não termina com `/`, `operation` começa com `/`).

---

## Algoritmo (passo a passo)

1. Abra o `.yaml` correto em `swagger/v3/` ou `swagger/v2/` (ex.: `swagger/v3/consents_v3.yaml`).
2. Leia **`servers[0].url`** e extraia só o path:
   - `https://host/open-insurance/consents/v3` → `/open-insurance/consents/v3`
3. Localize a operação em **`paths`** (ex.: `POST /consents` → path `/consents`).
4. Se o path tiver parâmetros (`{consentId}`, `{policyId}`, …), **substitua pelo valor real**:
   - `/consents/{consentId}` + `urn:prudential:C1DD93123` → `/consents/urn:prudential:C1DD93123`
5. Una: `path_MOP = basePath + operationPath` (com valores substituídos).
6. Envie no header HTTP:
   ```http
   path: /open-insurance/consents/v3/consents
   operation: POST
   ```

> O header **`operation`** é o verbo HTTP da chamada Open Insurance original (`GET`, `POST`, `PUT`, `DELETE`). Ele **não** entra na fórmula do `path`, mas deve ser coerente com a operação escolhida no YAML.

---

## Exemplos por API

### Consents v2 / v3

| Arquivo | basePath | operationPath | path_MOP |
|---------|----------|---------------|----------|
| `consents_v2.yaml` | `/open-insurance/consents/v2` | `/consents` | `/open-insurance/consents/v2/consents` |
| `consents_v3.yaml` | `/open-insurance/consents/v3` | `/consents` | `/open-insurance/consents/v3/consents` |
| `consents_v3.yaml` | `/open-insurance/consents/v3` | `/consents/urn:prudential:C1DD93123` | `/open-insurance/consents/v3/consents/urn:prudential:C1DD93123` |

### Resources v2 / v3

| Arquivo | basePath | operationPath | path_MOP |
|---------|----------|---------------|----------|
| `resources_v2.yaml` | `/open-insurance/resources/v2` | `/resources` | `/open-insurance/resources/v2/resources` |
| `resources_v3.yaml` | `/open-insurance/resources/v3` | `/resources` | `/open-insurance/resources/v3/resources` |

### Endorsement

| Arquivo | basePath | operationPath | path_MOP |
|---------|----------|---------------|----------|
| `endorsement_v2.yaml` | `/open-insurance/endorsement/v2` | `/request/{consentId}` | `/open-insurance/endorsement/v2/request/urn:...` |

### Cotação Auto

| Arquivo | basePath | operationPath | path_MOP |
|---------|----------|---------------|----------|
| `quote-auto_v2.yaml` | `/open-insurance/quote-auto/v2` | `/lead/request` | `/open-insurance/quote-auto/v2/lead/request` |
| `quote-auto_v2.yaml` | `/open-insurance/quote-auto/v2` | `/request/{consentId}` | `/open-insurance/quote-auto/v2/request/urn:...` |

### Open Data (vários produtos, mesma base)

Vários arquivos compartilham `servers.url` = `.../open-insurance/products-services/v1` e diferenciam pelo path:

| Arquivo | operationPath | path_MOP |
|---------|---------------|----------|
| `business.yaml` | `/business` | `/open-insurance/products-services/v1/business` |
| `person.yaml` | `/person` | `/open-insurance/products-services/v1/person` |
| `rural.yaml` | `/rural` | `/open-insurance/products-services/v1/rural` |

### Dados transacionais (insurance-*)

| Arquivo | basePath (exemplo) | path_MOP (padrão) |
|---------|-------------------|-------------------|
| `insurance-auto_v2.yaml` | `/open-insurance/insurance-auto/v2` | base + path da operação (ex.: `/.../policies/{policyId}/...`) |

---

## Fora do escopo: OAuth e token endpoint

**Não reporte** ao MOP Client eventos de emissão ou renovação de token OAuth2/FAPI. Eles **não** possuem spec em `swagger/v2/` e **não** devem ser enviados no header `path`.

| Evento | Reportar ao MOP? | Motivo |
|--------|:----------------:|--------|
| `client_credentials` (obter token) | **Não** | Infraestrutura do Authorization Server (FAPI-BR), fora das specs Open Insurance |
| `refresh_token` (renovar token) | **Não** | Idem |
| Resposta com `access_token` / `refresh_token` | **Não** | Credenciais sensíveis; não há schema Open Insurance para validação |

### Paths OAuth (exemplos — **não** usar no header `path`)

Estes paths vêm do **Diretório de Participantes** / perfil FAPI-BR. O gateway **não** os indexa:

```
/open-insurance/security/v1/{authorisationServerId}/as/token.oauth2
```

Exemplo que retorna `NOT_FOUND` (comportamento esperado):

```json
{
  "violation": "Operation path not found from URL '/open-insurance/security/v1/zurich-santander-seguros/as/token.oauth2'.",
  "code": "NOT_FOUND"
}
```

### O que reportar em vez do token

Reporte a **transação da API Open Insurance** que consome o `access_token`, não a chamada ao token endpoint:

```
1. POST token (client_credentials)     →  não reporta ao MOP
2. POST /open-insurance/consents/v3/consents  →  reporta ao MOP
3. GET  /open-insurance/customers/v2/...      →  reporta ao MOP
```

Exemplo — criação de consentimento (após obter token via `client_credentials`):

```http
origin: client
path: /open-insurance/consents/v3/consents
operation: POST
httpType: Request
```

Outros canais (PCM, Diretório, ingestão de métricas) usam APIs próprias — ver [`SWAGGER_FASES.md`](SWAGGER_FASES.md) (seção *Infraestrutura*).

---

## Template de requisição MOP

```http
POST /v1/anonymize/data HTTP/1.1
X-Correlation-Id: {uuid}
origin: client
path: {path_MOP}
operation: {GET|POST|PUT|DELETE}
httpType: {Request|Response}
statusCode: {obrigatório quando httpType=Response — use o status da spec OpenAPI, ex.: 201 para POST /consents}
consentId: {obrigatório em Response 2xx de fases 2 e 3}
clientSSId: {obrigatório nas Fases 2 e 3 — receptora}
serverASId: {obrigatório nas Fases 2 e 3 — transmissora}
traceOrigin: {opcional, ex.: CLIENT}
Content-Type: application/json

{ ... payload JSON conforme requestBody ou response do spec ... }
```

### Combinação `origin` + `httpType` + `statusCode`

O gateway valida o body JSON conforme a **mensagem HTTP original** da transação Open Insurance. Os três headers trabalham juntos:

| `origin` | `httpType` | `statusCode` | Schema OpenAPI validado | Quem envia o evento |
|----------|------------|--------------|-------------------------|---------------------|
| `client` | `Request` | opcional (100–599) | **requestBody** de `path` + `operation` | Receptora reportando o que **enviou** |
| `server` | `Request` | opcional (100–599) | **requestBody** de `path` + `operation` | Transmissora reportando o que **recebeu** |
| `server` | `Response` | **obrigatório** (100–599) | **response body** do status na spec | Transmissora reportando o que **respondeu** |
| `client` | `Response` | **obrigatório** (100–599) | **response body** do status na spec | Receptora reportando o que **recebeu** |

A mesma transação correlaciona os quatro eventos pelo mesmo `X-Correlation-Id`, `path` e `operation`. A validação usa só o `httpType` (não gera outro `origin`/`httpType`).

`httpType=Response` sem `statusCode` → **HTTP 400**.

#### Header `consentId`

Vale **somente** para `POST /v1/anonymize/data`.

Header HTTP: **`consentId`** (camelCase, sem underscore). **Não** enviar `consent_id`: proxies (Nginx com `underscores_in_headers` desligado) descartam o nome com `_`, o gateway não vê o valor e responde HTTP 400 (`Header 'consentId' is required and cannot be empty`). Somente URN (RFC8141), max. 256 caracteres, ex. `urn:prudential:C1DD93123`. O valor entra em `request.header.consentId`.

- **Obrigatório:** Response com status **200–299** nas Fases 2 e 3. Ausência → **HTTP 400**. **Não** se exige em `/open-insurance/dynamic-fields/` (não há consentimento nessa API) nem nos webhooks `products-services` / `dynamic-fields`.
- **Opcional:** Fase 1 (dados abertos); `httpType=Request` (ex. POST de criação de consentimento); Response 4xx/5xx.
- Se o header for enviado em qualquer cenário, formato inválido → **HTTP 400**.

#### Header `eventTimestamp` (obrigatório)

Vale **somente** para `POST /v1/anonymize/data`. **Obrigatório em todo evento** (todas as fases).

- Formato: `ISO 8601 / RFC 3339` (exemplo `2026-11-03T15:42:33Z`).
- Ingresso: header HTTP `eventTimestamp`.
- O valor original é copiado para `request.header.eventTimestamp` e `trace.eventTimestamp` e encaminhado à PCM **sem** substituição pela data/hora de recebimento (`metadata.timestamp` permanece o instante do gateway).
- Ausência, nulo ou vazio → **HTTP 400** (`Header 'eventTimestamp' is required and cannot be empty`).
- Formato inválido → **HTTP 400**. Em ambos os casos o evento **não** é enviado ao MOP.
- Eventos da mesma interação (`X-Correlation-Id`) podem ter `eventTimestamp` diferentes.

#### Header `x-fapi-interaction-id` (obrigatório)

Vale **somente** para `POST /v1/anonymize/data`. **Obrigatório em todo evento** das Fases 1, 2 e 3, em Request e em Response.

- Ingresso: header HTTP `x-fapi-interaction-id` (com hífen; `fapi_interaction_id` com underscore é descartado por proxies).
- Ausência, nulo ou vazio → **HTTP 400** (`Header 'x-fapi-interaction-id' is required and cannot be empty`). O evento **não** é enviado ao MOP.
- O valor é ecoado em `request.header` do payload enviado ao MOP.

#### `request.url` no payload enviado ao MOP

O corpo que o gateway entrega ao `/process` traz `request.url` com o **endpoint do contrato OpenAPI** da operação reportada. Os segmentos que na spec são parâmetros (`{nome}`) mantêm o nome do parâmetro. O valor concreto fica só em `trace.path`.

| Header `path` (concreto) | `trace.path` | `request.url` |
|---|---|---|
| `/open-insurance/consents/v2/consents/urn:seguradora:ABC123` | `/open-insurance/consents/v2/consents/urn:seguradora:ABC123` | `/open-insurance/consents/v2/consents/{consentId}` |
| `/open-insurance/channels/v1/referenced-network/country_12345/service_123` | `/open-insurance/channels/v1/referenced-network/country_12345/service_123` | `/open-insurance/channels/v1/referenced-network/{countrySubDivision}/{serviceType}` |
| `/open-insurance/consents/v3/consents` (sem parâmetro) | `/open-insurance/consents/v3/consents` | `/open-insurance/consents/v3/consents` |

- Fórmula: `basePath` do `servers.url` da spec + chave de `paths` casada com o `path` (a mesma resolução da validação OpenAPI, na mesma versão `v1`, `v2` ou `v3` do path).
- Vale para todas as operações dos contratos em `swagger/` (todas as fases).
- `path` sem operação correspondente na spec: `request.url` repete o `path` concreto normalizado.
- Antes desta regra o campo vinha do header `url` / `X-Forwarded-Uri` e, sem eles, saía como `/`.

#### `statusCode` com `httpType=Response`

- Deve ser o **status HTTP real da API Open Insurance**, não o status da resposta do gateway MOP.
- O validador escolhe o schema em `responses['{statusCode}']` do YAML. Se o status não existir na operação, pode cair no schema `default` (geralmente `ResponseError` com campo `errors`).
- Exemplo: POST `/open-insurance/consents/v3/consents` — sucesso é **`201`** (`ResponseConsent`), não `200`. Com `statusCode: 200` e body de sucesso (`data`, `links`), a validação falha pedindo `errors`.

#### Exemplos rápidos (consents v3)

**Request (cliente cria consentimento):**

```http
origin: client
httpType: Request
path: /open-insurance/consents/v3/consents
operation: POST
```

Body: schema `CreateConsent`.

**Request recebido pela transmissora:**

```http
origin: server
httpType: Request
path: /open-insurance/consents/v3/consents
operation: POST
```

Body: o mesmo schema `CreateConsent` (o JSON que chegou nela).

**Response (servidor confirma criação):**

```http
origin: server
httpType: Response
statusCode: 201
path: /open-insurance/consents/v3/consents
operation: POST
```

Body: schema `ResponseConsent` (resposta `201`).

**Response recebido pela receptora:**

```http
origin: client
httpType: Response
statusCode: 201
path: /open-insurance/consents/v3/consents
operation: POST
```

Body: o mesmo schema `ResponseConsent` (o JSON que ela recebeu de volta).

### Regras dos headers `httpType` e `statusCode`

| `httpType` | `statusCode` | Comportamento |
|------------|--------------|---------------|
| `Request` | omitido | Aceito. |
| `Request` | informado | Deve ser código HTTP válido (100–599). |
| `Response` | omitido | **HTTP 400** — `statusCode` obrigatório. |
| `Response` | informado | Obrigatório; 100–599; deve existir em `responses` da operação na spec. |

### Regras do header `origin` e acoplamento com `httpType`

| `origin` | `httpType` obrigatório | Validação OpenAPI do body |
|----------|------------------------|---------------------------|
| `client` ou `server` | `Request` | **requestBody** da operação (`operation` + `path`) |
| `client` ou `server` | `Response` | **response body** da operação (`statusCode` + `operation` + `path`) |

`origin` identifica quem reporta (receptora ou transmissora). Não restringe o `httpType`.

---

## Erros comuns

| Erro | Causa | Correção |
|------|-------|----------|
| `path not found from` … `token.oauth2` | Endpoint **OAuth/FAPI** enviado no `path` | **Não reportar** tokens ao MOP; use o path da **API Open Insurance** (ex.: `/open-insurance/consents/v3/consents`). Ver [Fora do escopo: OAuth](#fora-do-escopo-oauth-e-token-endpoint) |
| `path not found from` (demais paths) | path_MOP não existe em nenhum yaml de `swagger/v2/` | Confira a fórmula `basePath + operationPath`; use o arquivo correto (v2 vs v3) |
| Path com `{consentId}` literal | Placeholder não substituído | Trocar `{consentId}` pelo URN real |
| Só `/consents` no header | Faltou o basePath | Aplicar a fórmula completa; gateway rejeita com HTTP 400 se não começar com `/open-insurance/` |
| `statusCode: 200` em POST consents | Status de sucesso na spec é **201** | Usar `statusCode: 201` com `httpType: Response` (`origin` `client` ou `server`) |
| Body com `data`/`links` e erro pedindo `errors` | `statusCode` não casa com schema de sucesso | Conferir `responses` da operação no YAML |
| URL completa no header | Host incluído | Enviar **somente** o path: `/open-insurance/...` |
| Barra final | `/consents/` | Remover barra final (gateway normaliza, mas prefira sem) |
| v2 vs v3 | Arquivo errado | `consents_v3.yaml` → base termina em `/v3`; v2 em `/v2` |

---

## Relação com validação

| Onde validar | Spec a usar | Path na validação |
|--------------|-------------|-------------------|
| **Gateway MOP (runtime)** | `swagger/v2/` | path_MOP completo + `operation` + `httpType` (+ `statusCode` se Response) |
| **Local / CI** (openapi4j, Postman) | Arquivo em `swagger/v2/` | Path **relativo** do yaml (`/consents`) + método HTTP correto |

### Comportamento do `OpenApiValidationService`

1. No **startup**, `ApplicationStartupListener` chama `loadAllSpecs()` e registra log `[OPENAPI]`; verifica se `/open-insurance/consents/v3/consents` resolve no registry.
2. Resolve `path` MOP → spec em `swagger/v2/` via `OpenApiCurrentSpecRegistry` (fórmula `basePath + operationPath`).
3. Usa header **`operation`** (`GET`, `POST`, `PUT`, `DELETE`, …) na validação openapi4j.
4. Usa header **`httpType`** (independente de **`origin`**):
   - `httpType=Request` → valida **requestBody**
   - `httpType=Response` → valida **response body** (usa `statusCode` do header)
5. O **RequestValidator** do openapi4j recebe o **path MOP completo** (ex.: `/open-insurance/consents/v3/consents`), não apenas o segmento relativo do YAML (`/consents`).
6. Campos `type: string` com `format: double|float|int32|int64` (ex.: `shareholding`) são ajustados no carregamento da spec (`OpenApiSpecCompatibilityPatcher`) para validar como **string** via `pattern`, conforme a spec Open Insurance.
7. Se nenhum spec modular casar, retorna `NOT_FOUND` (`Operation path not found from URL '...'`).

---

## Índice rápido: arquivo → basePath

Consulte sempre `servers[0].url` no arquivo. Referência frequente:

| Padrão no nome do arquivo | basePath típico |
|---------------------------|-----------------|
| `consents_v2.yaml` | `/open-insurance/consents/v2` |
| `consents_v3.yaml` | `/open-insurance/consents/v3` |
| `resources_v2.yaml` | `/open-insurance/resources/v2` |
| `resources_v3.yaml` | `/open-insurance/resources/v3` |
| `quote-*_v2.yaml` | `/open-insurance/quote-{nome}/v2` |
| `insurance-*.yaml` | `/open-insurance/insurance-{nome}/v1` |
| `*-*.yaml` (open data) | `/open-insurance/products-services/v1` |
| `endorsement_v2.yaml` | `/open-insurance/endorsement/v2` |
| `customers_v2.yaml` | `/open-insurance/customers/v2` |
| `channels / intermediary` | `/open-insurance/channels/v1` |

---

## Referências no repositório

- Specs Open Insurance (validação): [`swagger/v3/`](../src/main/resources/swagger/v3/), [`swagger/v2/`](../src/main/resources/swagger/v2/), fallback [`swagger/v1/`](../src/main/resources/swagger/v1/)
- Fórmula do header `path`: este documento
- Cenários QA: [`docs/CENARIOS_TESTE_QA.md`](CENARIOS_TESTE_QA.md)
