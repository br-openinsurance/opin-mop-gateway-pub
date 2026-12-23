# Exemplos de erros de validação — MOP Client Gateway (Fases 1, 2 e 3)

Catálogo de **todos os erros de validação** que o gateway pode devolver, com a requisição que provoca cada um e a resposta esperada. Cobre os dois endpoints de entrada:

| Endpoint | Uso |
|---|---|
| `POST /v1/anonymize/data` | Rastreio de eventos Request/Response das APIs Open Insurance (Fases 1, 2 e 3) |
| `POST /v1/data-funil-consents` | Funil de consentimentos (PCM) — independente do rastreio |

> Baseado no código desta versão (`HeaderValidator`, `AnonymizerController`, `OpenApiValidationService`, `ConsentIdValidationService`, `ConsentFunnel*`) e nas mensagens reais do openapi4j 1.0.7. Os valores de IDs e datas são fictícios.

> **Catálogo em formato de response (para interface de erro):** [`erros-validacao-respostas.json`](erros-validacao-respostas.json) traz cada erro abaixo como objeto com `id`, `camada`, `fases`, `titulo`, `requestAlterar`, `correcao` (texto orientativo em português) e `response` (`status` HTTP + `body` exatamente como a API devolve). Os IDs (`H05`, `S04`, `FN08`...) seguem as tabelas deste documento.

> **Mesmos erros no formato de resposta com `validations`:** [`erros-validacao-formato-validations.json`](erros-validacao-formato-validations.json) apresenta os 95 erros no envelope `message` / `timestamp` / `context` / `request` / `validations` / `response`. O campo `httpStatusReal` indica o status que a API devolve de fato; erros bloqueantes (400/404/500/502) foram **adaptados** a esse envelope e não vêm assim da API hoje.

## Índice

1. [Como o gateway valida (5 camadas)](#1-como-o-gateway-valida-5-camadas)
2. [Requisições-base](#2-requisições-base)
3. [Camada 1 — Headers → HTTP 400](#3-camada-1--headers--http-400)
4. [Camada 2 — Corpo da requisição → HTTP 400](#4-camada-2--corpo-da-requisição--http-400)
5. [Camada 3 — Contrato OpenAPI → HTTP 200 com `validations`](#5-camada-3--contrato-openapi--http-200-com-validations)
6. [Camada 4 — Funil de consentimentos (PCM)](#6-camada-4--funil-de-consentimentos-pcm)
7. [Camada 5 — Erros de infraestrutura (202 / 500 / 502)](#7-camada-5--erros-de-infraestrutura-202--500--502)
8. [Matriz por fase](#8-matriz-por-fase)
9. [Observações](#9-observações)

---

## 1. Como o gateway valida (5 camadas)

Ordem em que o `POST /v1/anonymize/data` avalia a requisição. A primeira falha de cada camada **bloqueante** encerra o fluxo.

| # | Camada | Falhou → HTTP | O evento segue ao MOP? |
|---|---|---|---|
| 1 | Headers (`HeaderValidator`, `x-fapi-interaction-id`, `endpointUriPrefix`) | **400** | Não |
| 2 | Corpo (raiz deve ser objeto JSON) | **400** | Não |
| 3 | Contrato OpenAPI da spec v1/v2/v3 (body, path, operação) | **200** (ou **202**) com `validations.status = ERROR` | **Sim** — a falha vira pendência (`validations.pending`) enviada ao MOP |
| 4 | Funil PCM (`/data-funil-consents`) | **400** | Não |
| 5 | Infraestrutura (MOP fora, erro interno) | **202** / **500** / **502** | Fila de retry (202) |

Ponto-chave: **erro de schema OpenAPI não devolve 400**. O gateway registra a inconsistência em `validations` e entrega o evento ao MOP, que a contabiliza. Só os erros das camadas 1, 2 e 4 bloqueiam.

### Formatos de resposta

**Erro padrão (camada 1 e 2)** — HTTP 400:

```json
{
  "error": "Invalid header",
  "details": "Header 'origin' must be either 'client' or 'server'",
  "timestamp": "2026-12-21T12:30:00.123Z"
}
```

**Header obrigatório do Spring ausente** — HTTP 400 (corpo é um array):

```json
["Missing required header: path"]
```

**Sucesso com pendências (camada 3)** — HTTP 200:

```json
{
  "message": "Request processed successfully. Your data has been received and forwarded to the server.",
  "timestamp": "2026-12-21T12:30:00.123Z",
  "context": { "correlationId": "3f2b8c1e-7a4d-4e6b-9c1a-2d5e8f0a1b34", "clientSSId": "server", "serverASId": "" },
  "request": { "path": "/open-insurance/products-services/v3/business", "operation": "GET", "header": { "...": "..." } },
  "validations": {
    "status": "ERROR",
    "total": 3,
    "pending": [
      { "violation": "Field 'data' is required.", "code": "1026", "severity": "ERROR", "attribute": "body" }
    ]
  },
  "response": { "...": "resposta do MOP" }
}
```

`validations.status`: `SUCCESS` (nenhuma pendência), `WARNING` (só avisos) ou `ERROR` (alguma pendência com severidade `ERROR`).

---

## 2. Requisições-base

Os exemplos das seções 3 a 5 mudam **apenas uma linha** em relação a uma das bases abaixo. Em todos, o prefixo é `http://localhost:8080/v1`.

### 2.1 Base Fase 1 (Dados Abertos) — Response 200

`clientSSId`, `serverASId` e `consentId` são opcionais. Funciona igual com `/v1/`, `/v2/` ou `/v3/` no path.

```bash
curl -i -X POST "http://localhost:8080/v1/anonymize/data" \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: 3f2b8c1e-7a4d-4e6b-9c1a-2d5e8f0a1b34" \
  -H "origin: server" \
  -H "path: /open-insurance/products-services/v3/business" \
  -H "operation: GET" \
  -H "httpType: Response" \
  -H "statusCode: 200" \
  -H "eventTimestamp: 2026-12-21T09:30:00Z" \
  -H "x-fapi-interaction-id: 5b3c7a10-2f4e-4d7a-8a1b-9c0d1e2f3a4b" \
  -d '{"data":[],"links":{"self":"https://api.organizacao.com.br/open-insurance/products-services/v3/business"},"meta":{"totalRecords":0,"totalPages":0}}'
```

### 2.2 Base Fase 2/3 — Response 201 (Consents v3)

`clientSSId` e `serverASId` obrigatórios; `consentId` (URN) obrigatório em Response 2xx.

```bash
curl -i -X POST "http://localhost:8080/v1/anonymize/data" \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: 3f2b8c1e-7a4d-4e6b-9c1a-2d5e8f0a1b34" \
  -H "origin: server" \
  -H "path: /open-insurance/consents/v3/consents" \
  -H "operation: POST" \
  -H "httpType: Response" \
  -H "statusCode: 201" \
  -H "clientSSId: 2a59c2a3-529f-41c6-97e3-77395e9951ca" \
  -H "serverASId: f8cd7b48-197d-419b-8680-f42226111b6f" \
  -H "consentId: urn:prudential:C1DD93123" \
  -H "eventTimestamp: 2026-12-21T09:30:00Z" \
  -H "x-fapi-interaction-id: 5b3c7a10-2f4e-4d7a-8a1b-9c0d1e2f3a4b" \
  -d '{"data":{"consentId":"urn:prudential:C1DD93123","creationDateTime":"2026-12-21T09:30:00Z","status":"AWAITING_AUTHORISATION","statusUpdateDateTime":"2026-12-21T09:30:00Z","permissions":["RESOURCES_READ"],"expirationDateTime":"2027-03-21T09:30:00Z"},"links":{"self":"https://api.organizacao.com.br/open-insurance/consents/v3/consents/urn:prudential:C1DD93123"},"meta":{"totalRecords":1,"totalPages":1}}'
```

### 2.3 Qual path pertence a qual fase

| Fase | Exemplos de path (`/open-insurance/...`) |
|---|---|
| **1** — Dados Abertos | `products-services/vN/business`, `channels/vN/branches`, `channels/vN/referenced-network/{countrySubDivision}/{serviceType}` |
| **2** — Dados relacionados a movimentações | `customers/vN/personal/identifications`, `insurance-auto/vN/insurance-auto` |
| **3** — Iniciação de movimentação | `quote-auto/vN/lead/request`, `contract-life-pension/vN/...`, `claim-notification/vN/...` |
| **2 e 3** | `consents/vN/consents`, `resources/vN/resources` |

Lista completa: [`ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt`](ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt).

---

## 3. Camada 1 — Headers → HTTP 400

Todos retornam `{"error":"Invalid header","details":"...","timestamp":"..."}`. A tabela segue **a ordem real de avaliação**: o primeiro erro encontrado é o único devolvido.

### 3.1 Resposta completa de um caso (exemplo)

Requisição: base 2.1 trocando `-H "origin: server"` por `-H "origin: partner"`.

```http
HTTP/1.1 400
Content-Type: application/json

{"error":"Invalid header","details":"Header 'origin' must be either 'client' or 'server'","timestamp":"2026-12-21T12:30:00.123Z"}
```

### 3.2 Headers MOP obrigatórios (todas as fases)

Para enviar header **com valor vazio**, use `-H "nome;"` no curl.

| # | Cenário | Altere na base | `details` esperado |
|---|---|---|---|
| H01 | `X-Correlation-Id` ausente | remova `X-Correlation-Id` | *(corpo é array)* `["Missing required header: X-Correlation-Id"]` |
| H02 | `X-Correlation-Id` vazio | `-H "X-Correlation-Id;"` | `Header 'X-Correlation-Id' (correlationId) must not be empty` |
| H03 | `origin` ausente | remova `origin` | `["Missing required header: origin"]` |
| H04 | `origin` vazio | `-H "origin;"` | `Header 'origin' must not be empty` |
| H05 | `origin` inválido | `origin: partner` | `Header 'origin' must be either 'client' or 'server'` |
| H06 | `path` ausente | remova `path` | `["Missing required header: path"]` |
| H07 | `path` vazio | `-H "path;"` | `Header 'path' must not be empty` |
| H08 | `path` com o verbo embutido e `operation` igual | `path: POST /open-insurance/consents/v3/consents` + `operation: POST` | `Header 'path' must not include the HTTP method ('POST'). Send path: /open-insurance/consents/v3/consents and operation: POST` |
| H09 | `path` com verbo diferente de `operation` | `path: POST /open-insurance/consents/v3/consents` + `operation: GET` | `Header 'path' embeds HTTP method 'POST' but header 'operation' is 'GET'. Remove the verb from 'path' and keep only 'operation'.` |
| H10 | `path` curto (só o trecho da operação) | `path: /consents` | `Header 'path' must be the full Open Insurance path starting with /open-insurance/ (e.g. /open-insurance/consents/v3/consents). Do not send only the operation segment such as /consents. Effective path after normalization: '/consents'` |
| H11 | `path` fora de `/open-insurance/` | `path: /api/v1/clientes` | mesma mensagem de H10, com `Effective path ... '/api/v1/clientes'` |
| H12 | `operation` ausente | remova `operation` | `["Missing required header: operation"]` |
| H13 | `operation` vazio | `-H "operation;"` | `Header 'operation' must not be empty` |
| H14 | `operation` inválido | `operation: FETCH` | `Header 'operation' must be one of the following values: GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS, TRACE. Received: 'FETCH'` |
| H15 | `httpType` ausente | remova `httpType` | `["Missing required header: httpType"]` |
| H16 | `httpType` vazio | `-H "httpType;"` | `Header 'httpType' must be one of the following values: request, response. Received: ''` |
| H17 | `httpType` inválido | `httpType: Req` | `Header 'httpType' must be one of the following values: request, response. Received: 'Req'` |
| H18 | Response sem `statusCode` | `httpType: Response` e remova `statusCode` | `Header 'statusCode' is required when 'httpType' is 'response'` |
| H19 | `statusCode` não numérico | `statusCode: abc` | `Header 'statusCode' must be a valid HTTP status code (100-599). Received: 'abc'` |
| H20 | `statusCode` fora da faixa | `statusCode: 99` ou `600` | `Header 'statusCode' must be a valid HTTP status code (100-599). Received: '600'` |
| H21 | Request com `statusCode` inválido | `httpType: Request` + `statusCode: 700` | `Header 'statusCode' must be a valid HTTP status code (100-599). Received: '700'` |

> `path` também aceita a URL completa (`https://api.organizacao.com.br/open-insurance/consents/v3/consents`): esquema, host e query são descartados. Qualquer prefixo antes de `/open-insurance/` também é cortado. Os valores de `origin`, `httpType` e `operation` não diferenciam maiúsculas de minúsculas.

### 3.3 Identificadores das partes — só Fases 2 e 3 (base 2.2)

Na **Fase 1** estes headers são opcionais (a ausência **não** gera erro).

| # | Cenário | Altere na base 2.2 | `details` esperado |
|---|---|---|---|
| H22 | `clientSSId` ausente | remova `clientSSId` | `Header 'clientSSId' is required for Fase 2/3 events and cannot be empty` |
| H23 | `clientSSId` vazio | `-H "clientSSId;"` | idem H22 |
| H24 | `serverASId` ausente | remova `serverASId` | `Header 'serverASId' is required for Fase 2/3 events and cannot be empty` |
| H25 | `serverASId` vazio | `-H "serverASId;"` | idem H24 |

### 3.4 `consentId` — obrigatório só em Response 2xx de Fase 2/3

| # | Cenário | Altere | `details` esperado |
|---|---|---|---|
| H26 | `consentId` ausente (Fase 2/3, Response 200–299) | base 2.2 sem `consentId` | `Header 'consentId' is required and cannot be empty` |
| H27 | `consentId` fora do formato URN | `consentId: C1DD93123` | `Header 'consentId' must be a URN (RFC8141), e.g. urn:prudential:C1DD93123. Received: 'C1DD93123'` |
| H28 | `consentId` com mais de 256 caracteres | `consentId: urn:x:` + 260 caracteres | mesma mensagem de H27 |

**Quando `consentId` NÃO é exigido** (sem erro): Fase 1; `httpType: Request`; Response com `statusCode` 3xx/4xx/5xx; webhooks `/open-insurance/webhook/vN/products-services/.../capitalization-title` e `.../damage-and-person` (e `dynamic-fields`); e a API `/open-insurance/dynamic-fields/vN/...`. Se for enviado, o formato URN é **sempre** validado.

### 3.5 `eventTimestamp` — obrigatório em todo evento, todas as fases

| # | Cenário | Altere | `details` esperado |
|---|---|---|---|
| H29 | Ausente | remova `eventTimestamp` | `Header 'eventTimestamp' is required and cannot be empty` |
| H30 | Vazio | `-H "eventTimestamp;"` | idem H29 |
| H31 | Separador `h` (formato antigo) | `eventTimestamp: 2026-12-21T09h30:00` | `Header 'eventTimestamp' must match ISO 8601 / RFC 3339 (example 2026-11-03T15:42:33Z). Received: '2026-12-21T09h30:00'` |
| H32 | Sem offset/fuso | `eventTimestamp: 2026-12-21T09:30:00` | idem, `Received: '2026-12-21T09:30:00'` |
| H33 | Data impossível | `eventTimestamp: 2026-02-30T09:30:00Z` | idem, `Received: '2026-02-30T09:30:00Z'` |
| H34 | Texto livre | `eventTimestamp: ontem` | idem, `Received: 'ontem'` |

Formatos **aceitos**: `2026-11-03T15:42:33Z`, `2026-11-03T15:42:33.123Z`, `2026-12-08T18:42:33-03:00`.

### 3.6 `x-fapi-interaction-id` — obrigatório em todo evento (Request e Response)

| # | Cenário | Altere | `details` esperado |
|---|---|---|---|
| H35 | Ausente | remova `x-fapi-interaction-id` | `Header 'x-fapi-interaction-id' is required and cannot be empty` |
| H36 | Vazio | `-H "x-fapi-interaction-id;"` | idem H35 |

O nome usa hífen: variantes com `_` são descartadas por proxies (Nginx com `underscores_in_headers off`).

### 3.7 `endpointUriPrefix` — opcional, mas se vier precisa ser válido (evento **descartado**)

Regras: URI `http(s)` com pelo menos **8 caracteres** e padrão `^(https?://)?([a-zA-Z0-9-]+\.)+[a-zA-Z-]{2,}$`.

| # | Cenário | Altere | Resultado |
|---|---|---|---|
| H37 | Curto demais | `endpointUriPrefix: a.b.c` | HTTP 400 `DISCARDED` |
| H38 | Esquema inválido | `endpointUriPrefix: ftp://api.organizacao.com.br` | HTTP 400 `DISCARDED` |
| H39 | Com caminho/porta | `endpointUriPrefix: https://api.organizacao.com.br:8443/v1` | HTTP 400 `DISCARDED` |

Resposta (o evento **não** é enfileirado):

```json
{
  "error": "Invalid header",
  "details": "Header 'endpointUriPrefix' must be a URI of at least 8 characters matching ^(https?://)?([a-zA-Z0-9-]+\\.)+[a-zA-Z-]{2,}$",
  "timestamp": "2026-12-21T12:30:00.123Z",
  "validations": {
    "status": "DISCARDED",
    "total": 1,
    "pending": [
      {
        "violation": "Header 'endpointUriPrefix' must be a URI of at least 8 characters matching ^(https?://)?([a-zA-Z0-9-]+\\.)+[a-zA-Z-]{2,}$",
        "code": "INVALID_ENDPOINT_URI_PREFIX",
        "severity": "ERROR",
        "attribute": "endpointUriPrefix"
      }
    ]
  }
}
```

### 3.8 O que **não** é erro de header

| Situação | Resultado |
|---|---|
| Fase 1 sem `clientSSId`/`serverASId` | Aceito |
| Fase 1 sem `consentId`, mesmo em Response 200 | Aceito |
| `origin: client` com `httpType: Response` (ou `server` + `Request`) | Aceito — `origin` identifica quem reporta e **não** limita o `httpType` |
| `traceOrigin`, `X-Mop-Reportid` ausentes | Aceito (`X-Mop-Reportid` é gerado) |
| `consent_id` (com underscore) | Descartado do rastreio; use `consentId` |

---

## 4. Camada 2 — Corpo da requisição → HTTP 400

O corpo é opcional: vazio ou ausente vira `{}`. **JSON malformado também vira `{}`** (não é erro 400 — ver B05).

| # | Corpo enviado | Resultado |
|---|---|---|
| B01 | Array na raiz: `[{"data":{}}]` | HTTP **400** |
| B02 | String na raiz: `"texto"` | HTTP **400** |
| B03 | Número na raiz: `123` | HTTP **400** |
| B04 | `true` / `null` na raiz | HTTP **400** |
| B05 | JSON malformado: `{"data":` | **Não** é 400: tratado como `{}` e segue para a camada 3 (aparecerão os `Field '...' is required.`) |
| B06 | Corpo vazio ou só espaços | Tratado como `{}`, segue para a camada 3 |

Resposta para B01–B04:

```json
{
  "error": "Invalid JSON body",
  "details": "Request body must be a single JSON object. JSON arrays and other root types are not allowed—send one event per HTTP request.",
  "timestamp": "2026-12-21T12:30:00.123Z"
}
```

Outras respostas 400 sem passar pelo `HeaderValidator` (tratadas pelo `GlobalExceptionHandler`, corpo em array):

| Situação | Corpo da resposta |
|---|---|
| Header obrigatório do Spring ausente (`X-Correlation-Id`, `origin`, `path`, `operation`, `httpType`) | `["Missing required header: <nome>"]` |
| Corpo ilegível pelo conversor HTTP | `["Invalid or unreadable JSON payload."]` |
| URL inexistente (ex.: `POST /v1/anonymize/dados`) | HTTP 404 `["Endpoint not found."]` |

---

## 5. Camada 3 — Contrato OpenAPI → HTTP 200 com `validations`

O gateway resolve a spec pelo header `path` (`swagger/v1`, `v2` ou `v3` conforme o segmento `/vN/`), a operação pelo `operation`, e valida:

- `httpType: Request` → **body da requisição** + headers/parâmetros declarados na spec;
- `httpType: Response` → **body da resposta** do `statusCode` informado.

Resultado: HTTP **200** (ou **202** se o MOP estiver fora, ver seção 7) com `validations.status: "ERROR"` e a lista em `validations.pending[]`. O formato de cada item é:

```json
{ "violation": "<mensagem>", "code": "<código>", "severity": "ERROR", "attribute": "<caminho no body>" }
```

> `attribute` segue as migalhas (*crumbs*) do openapi4j, ex.: `body` para campos na raiz e `body.data` para campos dentro de `data`. O texto exato varia com o schema da spec.

### 5.1 Resolução de path e operação (códigos do gateway)

| # | Cenário | Altere na base | `violation` | `code` |
|---|---|---|---|---|
| C01 | Path inexistente em todas as specs | `path: /open-insurance/unknown/v99/resource` | `Operation path not found from URL '/open-insurance/unknown/v99/resource'.` | `NOT_FOUND` |
| C02 | Versão inexistente para a API | `path: /open-insurance/consents/v9/consents` | `Operation path not found from URL '/open-insurance/consents/v9/consents'.` | `NOT_FOUND` |
| C03 | Path existe, mas o verbo não | base 2.2 com `operation: DELETE` e `path: /open-insurance/consents/v3/consents` | `No DELETE operation for path '/open-insurance/consents/v3/consents'. Check that headers 'path' and 'operation' match the OpenAPI spec (e.g. POST /open-insurance/consents/v3/consents for create consent).` | `NOT_FOUND` |
| C04 | Path certo, `operation` trocado | base 2.1 com `operation: POST` | `No POST operation for path '/open-insurance/products-services/v3/business'. Check that headers ...` | `NOT_FOUND` |

Exemplo completo de C01 (HTTP 200):

```json
{
  "message": "Request processed successfully. Your data has been received and forwarded to the server.",
  "validations": {
    "status": "ERROR",
    "total": 1,
    "pending": [
      {
        "violation": "Operation path not found from URL '/open-insurance/unknown/v99/resource'.",
        "code": "NOT_FOUND",
        "severity": "ERROR",
        "attribute": ""
      }
    ]
  }
}
```

### 5.2 Erros de schema (códigos do openapi4j)

Mensagens reais do validador. Cada linha mostra a regra violada, o código e a mensagem.

| Regra do schema | `code` | `violation` |
|---|---|---|
| Campo obrigatório ausente (`required`) | `1026` | `Field 'data' is required.` |
| Tipo errado (`type`) | `1027` | `Type expected 'string', found 'integer'.` |
| Valor fora do `enum` | `1006` | `Value 'PERMISSION_QUE_NAO_EXISTE' is not defined in the schema.` |
| Não respeita `pattern` | `1024` | `'123' does not respect pattern '^\d{11}$'.` |
| Formato inválido (`format`: `date-time`, `date`, `email`, `uri`, `uuid`...) | `1007` | `Value '2026-13-45' does not match format 'date'.` |
| Propriedade extra (`additionalProperties: false`) | `1000` | `Additional property 'campoQueNaoExisteNaSpec' is not allowed.` |
| Abaixo de `minLength` | `1017` | `Min length is '1', found '0'.` |
| Acima de `maxLength` | `1012` | `Max length is '256', found '300'.` |
| Abaixo de `minItems` | `1016` | `Min items is '1', found '0'.` |
| Acima de `maxItems` | `1011` | `Max items is '10', found '11'.` |
| Abaixo do `minimum` | `1014` ou `1015` | `Minimum is '0', found '-1'.` (ou `Excluded minimum is ...`) |
| Acima do `maximum` | `1009` ou `1010` | `Maximum is '100', found '101'.` (ou `Excluded maximum is ...`) |
| Não é `multipleOf` | `1019` | `Value '7' is not a multiple of '5'.` |
| Itens repetidos (`uniqueItems`) | `1028` | `Uniqueness is not respected '[...]'.` |
| `null` em campo não `nullable` | `1021` | `Null value is not allowed.` |
| `oneOf` casa com mais de um schema | `1022` ou `1023` | `More than 1 schema is valid.` |
| `not` violado | `1020` | `Schema should not be valid.` |
| Dependência ausente (`dependencies`) | `1002` | `Missing dependency 'x' from 'y' definition.` |
| Parâmetro/header declarado como obrigatório na spec e ausente (só `Request`) | *(varia)* | `Parameter 'Authorization' is required.` |
| Content-Type não permitido para o body | *(varia)* | `Content type 'text/plain' is not allowed for body content.` |

**Falsos positivos suprimidos pelo gateway:** `Value '0.51' does not match format 'double'.` (também `float`, `int32`, `int64`) **não** aparece nas pendências — é incompatibilidade conhecida do openapi4j com números vindos como texto. Strings numéricas são coagidas antes da validação.

### 5.3 Exemplos por fase

Os mesmos tipos de erro valem para qualquer fase; o que muda é o path/spec. Em todos os exemplos abaixo as **fases 2 e 3 incluem** `clientSSId`, `serverASId`, `consentId` (nas Responses 2xx) e `eventTimestamp`, senão cai na camada 1.

#### Fase 1 — `GET /open-insurance/products-services/v3/business` (Response 200)

Base 2.1 trocando o corpo por `{}`. Spec: `swagger/v3/business_v3.yaml` (com `/v1/` valida `swagger/v1/business.yaml`; com `/v2/`, `swagger/v2/business_v2.yaml`).

```json
"validations": {
  "status": "ERROR",
  "total": 3,
  "pending": [
    { "violation": "Field 'data' is required.",  "code": "1026", "severity": "ERROR", "attribute": "body" },
    { "violation": "Field 'links' is required.", "code": "1026", "severity": "ERROR", "attribute": "body" },
    { "violation": "Field 'meta' is required.",  "code": "1026", "severity": "ERROR", "attribute": "body" }
  ]
}
```

Variações de Fase 1 (mesmo `path`/`operation`):

| # | Corpo | Erro esperado |
|---|---|---|
| F1-01 | `{"data":"texto","links":{},"meta":{}}` | `1027` `Type expected 'array', found 'string'.` em `data` |
| F1-02 | `{"data":[],"links":{},"meta":{},"extra":1}` | `1000` `Additional property 'extra' is not allowed.` (se o schema fecha a raiz) |
| F1-03 | Sem `statusCode` correspondente na spec (`statusCode: 201` em GET) | pendências do schema daquele status; o texto depende da spec |
| F1-04 | `path: /open-insurance/channels/v3/branches` com corpo `{}` | `Field 'data' is required.` etc. (spec `data_channels_v3.yaml`) |
| F1-05 | `path: /open-insurance/channels/v3/referenced-network/SP/1` (parâmetros de path) | resolve `{countrySubDivision}`/`{serviceType}`; `request.url` sai com o nome dos parâmetros |
| F1-06 | `path: /open-insurance/products-services/v3/produto-inexistente` | `NOT_FOUND` (C01) |

#### Fase 2 e 3 — `POST /open-insurance/consents/v3/consents` (Request)

Troque na base 2.2: `origin: client`, `httpType: Request`, remova `statusCode` e `consentId` (Request não exige `consentId`).

| # | Corpo | Erros esperados |
|---|---|---|
| P2-01 | `{"data":{}}` | `Field 'permissions' is required.`, `Field 'loggedUser' is required.`, `Field 'expirationDateTime' is required.` (código `1026`, atributo `body.data`) |
| P2-02 | `loggedUser.document.identification: "123"` e `rel: "cpf"` | `1024` `'123' does not respect pattern '^\d{11}$'.` e `1024` `'cpf' does not respect pattern '^[A-Z]{3}$'.` |
| P2-03 | `permissions: ["RESOURCES_READ","PERMISSION_QUE_NAO_EXISTE"]` | `1006` `Value 'PERMISSION_QUE_NAO_EXISTE' is not defined in the schema.` |
| P2-04 | `data` com `"campoQueNaoExisteNaSpec": true` | `1000` `Additional property 'campoQueNaoExisteNaSpec' is not allowed.` |
| P2-05 | `permissions: []` | `1016` `Min items is '1', found '0'.` |
| P2-06 | `expirationDateTime: "31/12/2026"` | `1007` `Value '31/12/2026' does not match format 'date-time'.` |
| P2-07 | `permissions: "RESOURCES_READ"` (string no lugar de array) | `1027` `Type expected 'array', found 'string'.` |
| P2-08 | Faltam `Authorization` / `x-idempotency-key` nos headers do evento | `Parameter 'Authorization' is required.` / `Parameter 'x-idempotency-key' is required.` |

Resposta de P2-01 (trecho):

```json
"validations": {
  "status": "ERROR",
  "total": 3,
  "pending": [
    { "violation": "Field 'permissions' is required.",        "code": "1026", "severity": "ERROR", "attribute": "body.data" },
    { "violation": "Field 'loggedUser' is required.",         "code": "1026", "severity": "ERROR", "attribute": "body.data" },
    { "violation": "Field 'expirationDateTime' is required.", "code": "1026", "severity": "ERROR", "attribute": "body.data" }
  ]
}
```

Response de `POST /consents` com `statusCode: 201` e corpo `{}` → `Field 'data' is required.` (e `links`/`meta` conforme a spec). Com `statusCode: 200`, o validador usa o schema de resposta **daquele status** (POST consents v3 só tem sucesso `201`); o corpo de sucesso deixa de casar. Use o `statusCode` previsto na spec.

#### Fase 2 — `GET /open-insurance/insurance-auto/v3/insurance-auto` (Response 200)

| # | Cenário | Observação |
|---|---|---|
| P2-09 | Response 200 com corpo `{}` | `Field 'data' is required.`, `Field 'links' is required.`, `Field 'meta' is required.` (lista paginada) |
| P2-10 | Response 200 **sem `consentId`** | **HTTP 400** na camada 1 (H26), não chega à camada 3 |
| P2-11 | Response 200 **sem `clientSSId`** | **HTTP 400** na camada 1 (H22) |

#### Fase 3 — `POST /open-insurance/quote-auto/v3/lead/request` (Request)

Spec `swagger/v3/quote-auto_v3.yaml`. Base 2.2 com `origin: client`, `httpType: Request`, sem `statusCode`/`consentId`.

| # | Corpo | Erro esperado |
|---|---|---|
| P3-01 | `{}` | `Field 'data' is required.` |
| P3-02 | `data` com campo fora da spec | `1000` `Additional property '...' is not allowed.` |
| P3-03 | `Response` `statusCode: 201` com corpo `{}` | pendências do `CreatedResponseQuoteRequestAutoLead` (`Field 'data' is required.`...) |
| P3-04 | `operation: GET` no path `.../lead/request` | `No GET operation for path '/open-insurance/quote-auto/v3/lead/request'. ...` (`NOT_FOUND`) |
| P3-05 | `path: /open-insurance/quote-auto/v3/request/urn:prudential:C1DD93123/quote-status` com `operation: GET` | resolve `{consentId}`; `request.url` = `/open-insurance/quote-auto/v3/request/{consentId}/quote-status` |

### 5.4 Pendências geradas pelo gateway (além do schema)

Estas validações também entram em `validations.pending`. Na prática são **redundantes** com a camada 1 (que já devolve 400), mas continuam ativas como rede de segurança — por exemplo no **replay** da fila de retry.

| `code` | `attribute` | Quando | `violation` |
|---|---|---|---|
| `MISSING_CONSENT_ID` | `consentId` | Fase 2/3, `httpType: Response` 200–299, sem `consentId` (exceto webhooks e dynamic-fields) | `The field consentId is required for phase 2/3 Response events with statusCode 200-299 (except webhook exceptions). Participant=<id>, correlationId=<id>, path=<path>` |
| `MISSING_EVENT_TIMESTAMP` | `eventTimestamp` | Header ausente | `The field eventTimestamp is required on interaction events (CLIENT or SERVER). Participant=..., correlationId=..., origin=...` |
| `INVALID_EVENT_TIMESTAMP` | `eventTimestamp` | Formato fora de ISO 8601 / RFC 3339 | `The field eventTimestamp must match ISO 8601 / RFC 3339 (example 2026-11-03T15:42:33Z). Received='...'. Participant=..., correlationId=..., origin=...` |

---

## 6. Camada 4 — Funil de consentimentos (PCM)

`POST /v1/data-funil-consents` — independente do rastreio: sem anonimização, sem fila, sem MOP `/process`. Exige `Content-Type: application/json`.

### 6.1 Requisição válida (HTTP 202)

```bash
curl -i -X POST "http://localhost:8080/v1/data-funil-consents" \
  -H "Content-Type: application/json" \
  -d '{
    "consentId": "urn:prudential:C1DD93123",
    "step": "consent-created",
    "origin": "CLIENT",
    "correlationId": "577869e5-4c63-4b19-9235-a18d22c80986",
    "timestamp": "2026-12-21T09:30:00",
    "clientSSId": "2a59c2a3-529f-41c6-97e3-77395e9951ca",
    "serverASId": "f8cd7b48-197d-419b-8680-f42226111b6f",
    "permissions": ["CUSTOMERS_PERSONAL_IDENTIFICATIONS_READ"],
    "additionalInfo": { "consent-user": "invalid-credentials" }
  }'
```

```json
{ "status": "ACCEPTED", "correlationId": "577869e5-4c63-4b19-9235-a18d22c80986", "consentId": "urn:prudential:C1DD93123", "step": "consent-created", "receivedAt": "2026-12-21T12:30:00" }
```

### 6.2 Formato de todo erro do funil (HTTP 400)

```json
{
  "status": "ERROR",
  "total": 1,
  "pending": [
    { "violation": "The field consentId is required and cannot be empty", "code": "400", "severity": "ERROR", "attribute": "consentId" }
  ]
}
```

Todos os campos com problema são listados de uma vez em `pending[]` (`total` = quantidade).

### 6.3 Catálogo de erros

| # | Cenário | Altere no corpo válido | `violation` | `code` | `attribute` |
|---|---|---|---|---|---|
| FN01 | `consentId` ausente/vazio | remova `consentId` | `The field consentId is required and cannot be empty` | `400` | `consentId` |
| FN02 | `consentId` fora do formato URN | `"consentId": "C1DD93123"` | `The field consentId must be a URN (RFC8141), e.g. urn:prudential:C1DD93123` | `400` | `consentId` |
| FN03 | `consentId` > 256 caracteres | `urn:x:` + 260 caracteres | `The field consentId must be at most 256 characters` | `400` | `consentId` |
| FN04 | `step` ausente/vazio | remova `step` | `The field step is required and cannot be empty` | `400` | `step` |
| FN05 | `origin` ausente | remova `origin` | `The field origin is required and cannot be empty` | `400` | `origin` |
| FN06 | `origin` inválido | `"origin": "PARTNER"` | `origin must be CLIENT or SERVER` | `400` | `origin` |
| FN07 | `correlationId` ausente | remova `correlationId` | `The field correlationId is required and cannot be empty` | `400` | `correlationId` |
| FN08 | `correlationId` não é UUID | `"correlationId": "corr-123"` | `correlationId must be a UUID` | `400` | `correlationId` |
| FN09 | `timestamp` ausente | remova `timestamp` | `The field timestamp is required and cannot be empty` | `400` | `timestamp` |
| FN10 | `timestamp` com `Z` ou fração | `"timestamp": "2026-12-21T09:30:00Z"` | `The field timestamp must match yyyy-MM-dd'T'HH:mm:ss` | `400` | `timestamp` |
| FN11 | `clientSSId` ausente | remova `clientSSId` | `The field clientSSId is required and cannot be empty` | `400` | `clientSSId` |
| FN12 | `clientSSId` não é UUID | `"clientSSId": "client"` | `clientSSId must be a UUID` | `400` | `clientSSId` |
| FN13 | `serverASId` ausente | remova `serverASId` | `The field serverASId is required and cannot be empty` | `400` | `serverASId` |
| FN14 | `serverASId` não é UUID | `"serverASId": "server"` | `serverASId must be a UUID` | `400` | `serverASId` |
| FN15 | `permissions` ausente/vazio | `"permissions": []` | `The field permissions is required and cannot be empty` | `400` | `permissions` |
| FN16 | Item de `permissions` vazio | `"permissions": ["READ", ""]` | `The field permissions is required and cannot contain empty items` | `400` | `permissions[1]` |
| FN17 | Propriedade desconhecida na raiz | `"foo": "bar"` | `Unknown property 'foo' is not allowed` | `ADDITIONAL_PROPERTIES` | `foo` |
| FN18 | Propriedade desconhecida em `additionalInfo` | `"additionalInfo": {"qualquer": "x"}` | `Unknown property 'qualquer' is not allowed` | `ADDITIONAL_PROPERTIES` | `qualquer` |
| FN19 | JSON malformado | `{"consentId":` | `Invalid or unreadable JSON payload` | `400` | `body` |
| FN20 | Vários erros ao mesmo tempo | corpo `{}` | uma pendência por campo obrigatório (FN01, FN04, FN05, FN07, FN09, FN11, FN13, FN15) | `400` | campo |

Chaves aceitas em `additionalInfo` (todas opcionais): `consent-user`, `authentication-failure-reason`, `user-redirected-back-status`, `token-kind`, `rejected-by`, `revoked-by`, `expired-by`.

Valores de `step` do contrato: `consent-created`, `user-redirected`, `user-authentication-failed`, `user-authenticated`, `consent-authorized`, `consent-rejected`, `authorization-code-created`, `user-redirected-back`, `consent-token-generated`, `consent-token-received`, `refresh-token-used`, `resource-accessed`, `consent-revoked`, `consent-expired`.

> O gateway exige `step` apenas **não vazio**. Ele **não** rejeita um `step` fora da lista acima, nem cobra as chaves de `additionalInfo` que cada `step` esperaria (ex.: `consent-user` em `consent-created`). Essa regra existe no código (`ConsentFunnelStepRulesValidator`), mas não está ligada ao fluxo. Se a PCM rejeitar, o erro volta como 502 (6.4).

### 6.4 Falha na entrega ao PCM — HTTP 502

```json
{ "error": "Metrics delivery failed", "details": "The consent funnel event could not be delivered.", "timestamp": "2026-12-21T12:30:00.123Z" }
```

---

## 7. Camada 5 — Erros de infraestrutura (202 / 500 / 502)

Não são erros de validação do payload, mas aparecem nos mesmos fluxos de teste.

| Situação | HTTP | Resposta |
|---|---|---|
| MOP indisponível (config de anonimização, circuit breaker aberto ou falha no `/process`) | **202** | `message`: `Request accepted and queued for later delivery to the server (MOP unavailable).` O corpo original vai para a fila de retry e é reenviado depois. Não é erro do cliente. |
| Erro inesperado no processamento | **500** | `{"error":"Unexpected error","details":"An unexpected error occurred while processing the request","timestamp":"..."}` |
| Falha de conversão JSON | **400** | `{"error":"JSON conversion error","details":"Failed to process JSON payload.","timestamp":"..."}` |
| Exceção não tratada fora do controller | **500** | `["An unexpected error occurred."]` |
| Falha de entrega ao PCM (funil) | **502** | ver 6.4 |

Nenhuma resposta expõe stack trace, URLs internas nem `Throwable#getMessage()`.

---

## 8. Matriz por fase

| Regra | Fase 1 | Fase 2 | Fase 3 | Consents / Resources (2 e 3) |
|---|---|---|---|---|
| `X-Correlation-Id`, `origin`, `path`, `operation`, `httpType` | Obrigatórios | Obrigatórios | Obrigatórios | Obrigatórios |
| `statusCode` | Obrigatório em Response | idem | idem | idem |
| `x-fapi-interaction-id` | Obrigatório | Obrigatório | Obrigatório | Obrigatório |
| `eventTimestamp` | Obrigatório | Obrigatório | Obrigatório | Obrigatório |
| `clientSSId` / `serverASId` | **Opcionais** | **Obrigatórios** (400) | **Obrigatórios** (400) | **Obrigatórios** (400) |
| `consentId` em Response 2xx | **Opcional** | **Obrigatório** (400) | **Obrigatório** (400) | **Obrigatório** (400) |
| `consentId` em Request / 3xx-5xx | Opcional | Opcional | Opcional | Opcional |
| Formato URN do `consentId`, se enviado | Validado | Validado | Validado | Validado |
| `endpointUriPrefix` | Opcional, validado se vier | idem | idem | idem |
| Corpo contra a spec OpenAPI | v1 / v2 / v3 | v1 / v2 / v3 | v1 / v2 / v3 | v1 / v2 / v3 |

Exceções de `consentId` (nenhuma fase o exige): webhooks `products-services` / `dynamic-fields` terminando em `/capitalization-title` ou `/damage-and-person`, e a API `/open-insurance/dynamic-fields/vN/...`.

Versão do path escolhe a spec: `/v1/` → `swagger/v1/`, `/v2/` → `swagger/v2/`, `/v3/` → `swagger/v3/`. Um path `/v3/` nunca é validado contra a spec v2 (e vice-versa).

---

## 9. Observações

- **Documentos antigos citam `NOT_FOUND` para `path: /consents`.** Hoje esse caso é barrado antes, na camada 1, com HTTP 400 (H10). `NOT_FOUND` só ocorre quando o path **começa** com `/open-insurance/` mas não existe nas specs (C01–C04).
- **Postman:** a coleção [`05-erros-de-validacao-campos`](collections-apresentacao/05-erros-de-validacao-campos.postman_collection.json) tem exemplos prontos dos erros de schema (P2-01 a P2-04). A coleção `06` cobre o funil.
- **Headers da aplicação** (`Authorization`, `x-idempotency-key` etc.) não substituem os headers MOP. O gateway os repassa ao validador e a spec pode apontar `Parameter '...' is required.` (P2-08).
- Para confirmar o comportamento no seu ambiente, consulte o log do gateway: cada falha de header registra `Header validation failed: <mensagem>` e as de contrato registram `Validation failed | mopPath=... | reason=...`.

Referências: [`CENARIOS_TESTE_QA.md`](CENARIOS_TESTE_QA.md) · [`PATH_MOP_HEADER.md`](PATH_MOP_HEADER.md) · [`ALERTA_HEADERS_README.md`](ALERTA_HEADERS_README.md) · [`SWAGGER_FASES.md`](SWAGGER_FASES.md) · [`ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt`](ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt)
