# Release Notes

Notas de versão do **MOP Client**, no estilo do ecossistema MOP (New features, Enhancements, Bug fixes).

**Última atualização do documento: 8 de dezembro de 2026.**

> [!NOTE]
> **Versão estável de produção:** a branch **`main`** publica releases versionadas no GHCR — linha oficial para ambientes produtivos. **A versão mais recente em produção é sempre identificada por tag semver** (ex.: **`v2.1.0`**), e não pelo nome da branch. A branch **`develop`** permanece agora somente dedicada a homologação/sandbox (tag `develop`).
>
> ```bash
> docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v2.1.0
> ```

```mermaid
flowchart LR
    A([Sua aplicação]) --> G[MOP Client]
    G -->|MOP no ar| M[(MOP Server)]
    G -.->|MOP fora| Q[(Fila de retry)]
    Q -.->|replay| M
    Q -.->|limite de tentativas| D[(DLQ)]
```

---

## Versões da release note
- [2.1.0 (2026-12-14)](#v2-1-0)
- [2.0.0 (2026-11-27)](#v2-0-0)
- [1.0.9 (2026-10-29)](#v1-0-9)
- [1.0.8 (2026-10-15)](#v1-0-8)
- [1.0.7 (2026-09-24)](#v1-0-7)
- [1.0.6 (2026-07-10)](#v1-0-6)
- [1.0.5 (2026-07-03)](#v1-0-5)
- [1.0.4 (2026-06-02)](#v1-0-4)
- [1.0.3 (2026-06-02)](#v1-0-3)
- [1.0.2 (2026-05-19)](#v1-0-2)
- [1.0.1 (2026-05-07)](#v1-0-1)
- [1.0.0 (2026-04-29)](#v1-0-0)

---
---

<a id="v2-1-0"></a>

## 2.1.0

Imagem: **`v2.1.0`**. Continua o contrato da **2.0.0** no `POST /v1/anonymize/data`. Esta versão corrige o header de consentimento, o `timestamp` enviado à PCM e o JSON de `trace`.

### Bug fixes

- **Header `consentId` (sem underscore):** o nome HTTP do identificador no rastreio passa de `consent_id` para **`consentId`**. Proxies (Nginx com `underscores_in_headers` desligado) descartam o nome com `_`: a URN ia preenchida no cliente e o gateway respondia HTTP **400** (`Header 'consentId' is required and cannot be empty`). **`consent_id` não é aceito.** A obrigatoriedade por fase da 2.0.0 permanece.
- **`timestamp` com milissegundos (RN02):** o `timestamp` gerado pelo gateway no recebimento do evento sai em ISO 8601, UTC, com precisão de milissegundos: `yyyy-MM-dd'T'HH:mm:ss.SSS'Z'` (ex.: `2026-09-24T21:26:35.123Z`). O valor anterior `2026-12-08T18:54:49Z` (sem fração) não atendia a PCM. O campo é criado pelo MOP e **não** usa o `eventTimestamp` informado pela participante. Vale para `metadata.timestamp` do payload de rastreio e para o `timestamp` das respostas HTTP do gateway.
- **Alpine HIGH na imagem 2.0.0 (Wiz):** a tag `2.0.0` leva `libcrypto3`/`libssl3` **3.5.9-r1** (CVE-2026-124709, CVE-2026-107494, CVE-2026-107493, CVE-2026-121482, CVE-2026-84786) e `busybox`/`busybox-binsh`/`ssl_client` **1.37.0-r31** (CVE-2026-140044). O runtime continua **`alpine:3.24`**, com `apk upgrade` e piso explícito: OpenSSL ≥ **3.5.9-r2**, BusyBox ≥ **1.37.0-r35** (CVE-2026-124747) e `krb5-libs` ≥ **1.22.5-r0** (CVE-2026-155441 **Critical** com exploit público, CVE-2026-144713, CVE-2026-144714, CVE-2026-137717). Sem esses pacotes no índice, o build falha. Detalhes: [`docs/vulnerabilities/ALPINE-2026.md`](vulnerabilities/ALPINE-2026.md).
- **`eventTimestamp` em ISO 8601 / RFC 3339:** o header deixa o formato `YYYY-MM-DDTHHhmm:ss` (`2026-12-08T15h43:37`). O valor aceito traz offset, por exemplo `2026-11-03T15:42:33Z`, `2026-11-03T15:42:33.123Z` ou `2026-12-08T18:42:33-03:00`. Sem offset, com o separador `h`, ou data impossível → HTTP **400**. O texto informado pela participante segue ecoado em `trace.eventTimestamp`, sem virar o `timestamp` do MOP.

### New features

- **Header `x-fapi-interaction-id` obrigatório (Fases 1, 2 e 3):** o `POST /v1/anonymize/data` exige o header em todo evento, Request e Response, em qualquer `statusCode`. Ausência ou valor vazio → HTTP **400** (`Header 'x-fapi-interaction-id' is required and cannot be empty`); o evento **não** segue ao MOP. O nome usa hífen: a forma com underscore (`fapi_interaction_id`) é descartada por proxies. O funil PCM não usa esse header.
- **`request.url` com o endpoint do contrato:** no JSON enviado ao `/process`, `request.url` traz o path da operação na spec OpenAPI, com o nome dos parâmetros. Exemplo: header `path` `/open-insurance/consents/v2/consents/urn:seguradora:ABC123` → `request.url` `/open-insurance/consents/v2/consents/{consentId}`; `/open-insurance/channels/v1/referenced-network/country_12345/service_123` → `/open-insurance/channels/v1/referenced-network/{countrySubDivision}/{serviceType}`. `trace.path` segue com o valor concreto. Vale para as 474 operações das specs v1, v2 e v3. `path` sem operação na spec: `request.url` repete o path concreto. Antes saía `/` (ou o header `url` / `X-Forwarded-Uri`). Ver [`PATH_MOP_HEADER.md`](PATH_MOP_HEADER.md#request-url-no-payload-enviado-ao-mop).
- **API Dynamic Fields sem `consentId`:** Response 200–299 de `/open-insurance/dynamic-fields/` (ex.: `/open-insurance/dynamic-fields/v2/damage-and-person`) **não** exige o header. Essa API não tem consentimento. A exceção dos webhooks `products-services` / `dynamic-fields` continua.
- **`trace` sem campos vazios:** no JSON enviado ao MOP, campo de `trace` ausente, nulo ou em branco é omitido. Entram nessa regra `clientSSId`, `serverASId`, `consentId`, `statusCode`, `httpType`, `traceOrigin`, `eventTimestamp` e `orgId`. Valor preenchido permanece. `clientSSId` não é mais preenchido com `origin` quando o header não veio.

### Enhancements

- **Fase 1 v3 (Certifying 3.0.0):** os 32 specs `swagger/v3/*_v3.yaml` de Fase 1 (APIs Open Data) foram substituídos pelos arquivos oficiais v3. Um `path` `/open-insurance/<api>/v3/...` é validado contra esses specs (fase 1). `/v1/` e `/v2/` seguem validados contra `swagger/v1/` e `swagger/v2/`, sem alteração. Ver [`swagger/v3/README.md`](../src/main/resources/swagger/v3/README.md).
- **Documentação do header `consentId`:** README, wiki, [`PATH_MOP_HEADER.md`](PATH_MOP_HEADER.md), [`CENARIOS_TESTE_QA.md`](CENARIOS_TESTE_QA.md), [`ALERTA_HEADERS_README.md`](ALERTA_HEADERS_README.md) e a spec OpenAPI do gateway descrevem o nome `consentId`, a rejeição de `consent_id` e a exceção de `/open-insurance/dynamic-fields/`. O funil PCM não usa esse header.

```bash
docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v2.1.0
```

---
<a id="v2-0-0"></a>

## 2.0.0

Imagem oficial: **`v2.0.0`**. Metadados do JAR: `mop.gateway.metadata.version=2.0.0` (`pom.xml` / `gateway-version.properties`). A tag **1.0.10** em mirrors (JFrog etc.) **não é release oficial** — não usar em produção.

### Bug fixes

- **`consentId` na imagem 1.0.9:** a tag `1.0.9` publicada exigia o identificador em **todo** `POST /anonymize/data` e respondia HTTP **400** (`Header 'consentId' is required…`), inclusive em Fase 1, Request e 4xx/5xx. A **2.0.0** aplica a tabela abaixo: header HTTP **`consentId`** (sem underscore; **`consent_id` não é aceito** — proxies descartam o `_` e o gateway responde 400 como header vazio); ausência só bloqueia quando a regra da fase exige.

### New features

- **Headers de rastreio `consentId` e `eventTimestamp`:** o `POST /v1/anonymize/data` documenta e valida, de forma explícita por fase, os headers `consentId` e `eventTimestamp`. `consentId` é header só deste rastreio.

#### Obrigatoriedade por fase (`POST /v1/anonymize/data`)

| Header | Fase 1 — Dados Abertos (`channels`, `products-services`, …) | Fases 2 e 3 — transacional (`consents`, `customers`, `insurance-*`, `quote-*`, …) |
|--------|--------------------------------------------------------------|-----------------------------------------------------------------------------------|
| **`eventTimestamp`** | **Obrigatório em todo evento** (Request e Response, qualquer `statusCode`). Formato `YYYY-MM-DDTHHhmm:ss` (ex.: `2026-11-03T15h42:33`). Ecoado em `request.header.eventTimestamp` e `trace.eventTimestamp` e enviado à PCM **sem** substituir pela hora de recebimento. Ausência ou formato inválido → **HTTP 400**; o evento **não** segue ao MOP. | **Obrigatório em todo evento** (mesma regra da Fase 1). |
| **`consentId`** | **Opcional.** Não há consentimento nessas APIs: **omitir** o header. Não existe URN padrão/sentinela. Se for enviado, deve ser URN RFC8141 (max. 256); formato inválido → **HTTP 400**. | **Obrigatório** em `httpType=Response` com `statusCode` **200–299** (exceto a API `/open-insurance/dynamic-fields/` e os webhooks `products-services` / `dynamic-fields`). Ausência → **HTTP 400**. **Opcional** em `httpType=Request` (ex.: POST de criação de consentimento, quando o URN ainda não existe) e em Response **4xx/5xx**. Se enviado, URN RFC8141; formato inválido → **HTTP 400**. |
| **`clientSSId`** | **Opcional.** | **Obrigatório** em todo evento (Request e Response). Ausência → **HTTP 400**. Vai para `trace.clientSSId`. |
| **`serverASId`** | **Opcional.** | **Obrigatório** em todo evento (Request e Response). Ausência → **HTTP 400**. Vai para `trace.serverASId`. Sem este header o MOP Server rejeita APIs como `insurance-auto`. |

### Enhancements

- **ReDoc:** `GET {context-path}/docs` renderiza as specs YAML do rastreio e do funil (`?spec=funil`). Spec do gateway em `info.version: 2.0.0`. Guia: [`REDOC.md`](REDOC.md).
- **Funil — variável de destino:** `MOP_CONSENT_FUNNEL_METRICS_URL` é **obrigatória** para o `POST /data-funil-consents`. Sem ela o health pode subir e o POST do funil retorna **HTTP 500**. Sandbox: `https://mop-server-entrypoint-sandbox.opinbrasil.com.br/metrics`.
- **Documentação alinhada à regra vigente:** README, wiki, [`PATH_MOP_HEADER.md`](PATH_MOP_HEADER.md), [`CENARIOS_TESTE_QA.md`](CENARIOS_TESTE_QA.md), [`ALERTA_HEADERS_README.md`](ALERTA_HEADERS_README.md) e [`DOCUMENTACAO.md`](DOCUMENTACAO.md) descrevem a mesma obrigatoriedade por fase (incluindo o exemplo de Fase 1 sem `consentId` e com `eventTimestamp`). Header de rastreio padronizado em **`consentId`**.
- **Inventário de endpoints Open Insurance:** [`ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt`](ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt) lista as operações das Fases 1, 2 e 3 nas versões **v1 / v2 / v3** do path, para cobertura de testes e do header `path`.

```bash
docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v2.0.0
```

Evidências: [`docs/PATH_MOP_HEADER.md`](PATH_MOP_HEADER.md) · [`docs/CENARIOS_TESTE_QA.md`](CENARIOS_TESTE_QA.md) · [`docs/ALERTA_HEADERS_README.md`](ALERTA_HEADERS_README.md) · [`docs/ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt`](ENDPOINTS_OPEN_INSURANCE_FASES_1_2_3.txt).

---
<a id="v1-0-9"></a>

## 1.0.9

### Bug fixes

- **CVE-2026-94103 (JDK 17.0.20):** a imagem Docker e a CI deixam de usar o Java **17.0.20** (impactado). Runtime passa a **Eclipse Temurin 17.0.21+9** (`eclipse-temurin:17.0.21_9-jre-alpine-3.24`); o workflow de build usa Temurin **17.0.21**. Participantes devem atualizar a imagem **1.0.9** (ou o JDK 17.0.21+ no host, se não usarem o container). Detalhes: [`docs/vulnerabilities/CVE-2026-94103.md`](vulnerabilities/CVE-2026-94103.md).
- **Funil — Cotação e Contratação (`additionalInfo`):** o `POST /v1/data-funil-consents` aceita as chaves PCM `quoteID` e `status` (`ACPT`/`RJCT`) em `additionalInfo`.

### New features

- **`eventTimestamp` (rastreio MOP Client):** no `POST /v1/anonymize/data`, o header `eventTimestamp` é **obrigatório em todo evento** (todas as fases), formato `YYYY-MM-DDTHHhmm:ss` (exemplo `2026-11-03T15h42:33`). O valor original é preservado em `request.header.eventTimestamp` e `trace.eventTimestamp` e encaminhado à PCM, sem substituição pela hora de recebimento. Ausência ou formato inválido → **HTTP 400**; o evento **não** é enviado ao MOP.
- **`consentId` (rastreio MOP Client):** no `POST /v1/anonymize/data`, o header `consentId` é **obrigatório em Response 200–299 das Fases 2 e 3** (exceto a API `/open-insurance/dynamic-fields/` e os webhooks `products-services` / `dynamic-fields`). **Opcional** na Fase 1, em `httpType=Request` e em respostas 4xx/5xx. Quando obrigatório, ausência → **HTTP 400** e o evento **não** é enviado ao MOP. Se o header for enviado, deve ser URN RFC8141. Header só do rastreio.

### Enhancements

- **Organização das specs OpenAPI por versão de path:** as pastas `swagger/current/` e `swagger/version/` foram substituídas por:
  - **`swagger/v1/`** — specs cujo `servers.url` usa `/v1/`
  - **`swagger/v2/`** — specs cujo `servers.url` usa `/v2/`
  - **`swagger/v3/`** — specs cujo `servers.url` usa `/v3/` (ex.: `consents_v3`, `resources_v3`, `person_v3`)
- **Registry de validação:** o gateway indexa **`v3/` + `v2/`** primeiro e usa **`v1/`** como fallback, reduzindo `Operation path not found` quando a participante reporta path em versão diferente da “corrente” antiga.
- **Person (Fase 1):** inclusão das specs **v1**, **v2** e **v3** (`person_v1.yaml`, `person_v2.yaml`, `person_v3.yaml`), cobrindo paths como `/open-insurance/products-services/v2/person`.

```bash
docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v1.0.9
```

Evidências: [`src/main/resources/swagger/v1/`](../src/main/resources/swagger/v1/) · [`swagger/v2/`](../src/main/resources/swagger/v2/) · [`swagger/v3/`](../src/main/resources/swagger/v3/) · [`docs/PATH_MOP_HEADER.md`](PATH_MOP_HEADER.md) · [`docs/DOCUMENTACAO.md`](DOCUMENTACAO.md).

---
<a id="v1-0-8"></a>

## 1.0.8

### New features

- **Funil de consentimentos — sandbox OPIN:** o destino das métricas PCM em homologação está publicado. Configure a variável do canal (não é o `POST /process`):

  ```bash
  export MOP_CONSENT_FUNNEL_METRICS_URL=https://mop-server-entrypoint-sandbox.opinbrasil.com.br/metrics
  ```

  Host sandbox: `https://mop-server-entrypoint-sandbox.opinbrasil.com.br/`. Contrato JSON: [`swagger/consent-funnel/consent-funnel.yml`](../src/main/resources/swagger/consent-funnel/consent-funnel.yml). Guia: [`docs/DOCUMENTACAO.md`](DOCUMENTACAO.md).

### Enhancements

- **Funil — contrato fechado:** o `POST /v1/data-funil-consents` aceita só os campos do schema `ConsentCreated`. `additionalInfo` é opcional. Campos obrigatórios vazios devolvem **HTTP 400** (*The field {name} is required and cannot be empty*). `timestamp` e `receivedAt` no formato `yyyy-MM-dd'T'HH:mm:ss` (sem fração e sem `Z`). O JWT do funil **não** inclui `iat` nem `exp`.

### Bug fixes

- **Vulnerabilidades (Dependabot):** os quatro alertas em `pom.xml` ficam tratados nesta versão, sem alteração funcional no contrato da API:

  | Alerta | Severidade | Pacote | Remediação |
  |---|---|---|---|
  | **#38** Spring Framework Improper Path Limitation in XsltView (**CVE-2026-47884**) | Critical | `org.springframework:spring-webmvc` | Spring Framework **7.0.9** + Spring Boot **4.1.1** |
  | **#40** RabbitMQ: Malformed UTF-8 in shortstr properties permanently disables RPC consumers | Moderate | `com.rabbitmq:amqp-client` | `amqp-client` **5.37.0** |
  | **#39** RabbitMQ Java client: plaintext broker credentials leaked in exception message from ConnectionFactoryConfigurator.load() | Moderate | `com.rabbitmq:amqp-client` | `amqp-client` **5.37.0** |
  | **#41** RabbitMQ: JSONReader in the default JSON-RPC mapper never terminates on truncated input, causing DoS | Moderate | `com.rabbitmq:amqp-client` | `amqp-client` **5.37.0** |

```bash
docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v1.0.8
```

Evidências: [`docs/vulnerabilities/`](vulnerabilities/) · [`docs/DOCUMENTACAO.md`](DOCUMENTACAO.md) · [`docs/VARIAVEIS_DE_AMBIENTE.md`](VARIAVEIS_DE_AMBIENTE.md).

---
<a id="v1-0-7"></a>

## 1.0.7

### New features

- **Funil de consentimentos (PCM):** o participante passa a reportar as etapas do consentimento (criação, autenticação, autorização, uso do recurso, revogação etc.) em um canal próprio, separado do rastreio das APIs Open Insurance.
  - Endpoint: **`POST /v1/data-funil-consents`**. Não usa `/anonymize` nem os headers de trace do MOP.
  - O gateway confere se o evento está completo e coerente com a etapa informada, aceita o envio e encaminha a métrica ao ambiente central.
  - **HTTP 202** quando o evento é aceito; **400** quando o conteúdo está inválido; **502** quando não foi possível entregar a métrica.
- **Health no context-path `/v1`:** `GET /v1/actuator/health` (não usar `/v1/anonymize/actuator/health` neste contrato de deploy).
- **Norma de `origin` e `httpType`:** a mesma transação Open Insurance é reportada em até **quatro eventos**. `origin` identifica quem reporta (`client` = receptora, `server` = transmissora). `httpType` identifica se o JSON é o pedido ou a resposta. Os quatro eventos usam o **mesmo** `X-Correlation-Id`, `path` e `operation`. A validação do JSON segue **somente** o `httpType` — o gateway não altera esses headers.

  | `origin` | `httpType` | `statusCode` | Schema validado | Quem reporta |
  |---|---|---|---|---|
  | `client` | `Request` | opcional | pedido (`requestBody`) | Receptora **enviou** |
  | `server` | `Request` | opcional | pedido (`requestBody`) | Transmissora **recebeu** |
  | `server` | `Response` | **obrigatório** | resposta do status | Transmissora **enviou** |
  | `client` | `Response` | **obrigatório** | resposta do status | Receptora **recebeu** |

  - `httpType=Response` sem `statusCode` → **HTTP 400**.
  - Exemplo normativo: `POST /open-insurance/consents/v3/consents` — pedido `CreateConsent`; resposta **201** `ResponseConsent`.
  - Collection: [`docs/collections-apresentacao/07-origin-httptype-quatro-combinacoes.postman_collection.json`](collections-apresentacao/07-origin-httptype-quatro-combinacoes.postman_collection.json).

### Enhancements

- **Imagem Docker:** Alpine **3.24** (JRE Temurin 17), com camada OS sem achados Critical/High no Trivy.

### Bug fixes

- **Validação x mensagem de sucesso:** o gateway podia devolver HTTP 200 com *"Request processed successfully. Your data has been received and forwarded to the server."* mesmo quando a validação apontava `Operation path not found`. A mensagem de sucesso refere-se ao **encaminhamento do evento ao MOP**; o erro de rota aparece em `validations` e **não impede** o envio.
- **Compartilhamento de rotas:** o gateway passa a reconhecer a versão da rota (v1, v2 e v3, quando existir) e mantém a compatibilidade com **todas** as APIs — não só as atuais — que antes geravam *Operation path not found*.

```bash
docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v1.0.7
```

Evidências: [`docs/vulnerabilities/`](docs/vulnerabilities/) · [Wiki — Varreduras de vulnerabilidade](https://github.com/br-openinsurance/opin-mop-gateway-pub/wiki/Wiki#varreduras-de-vulnerabilidade) · funil: [`docs/DOCUMENTACAO.md`](DOCUMENTACAO.md) · [`docs/ALERTA_HEADERS_README.md`](ALERTA_HEADERS_README.md).

---
<a id="v1-0-6"></a>

## 1.0.6

### New features

- Não reportadas nesta versão.

### Enhancements

- **Imagem Docker (Alpine 3.24):** runtime atualizado para **Alpine 3.24** (build multi-stage com JRE Temurin 17), com pacotes OS corrigidos na camada base publicada no GHCR.

### Bug fixes

- **Vulnerabilidades (dependências Maven — Dependabot):** atualização de bibliotecas transitivas para versões com correções de segurança, sem alteração funcional no contrato da API:
  - **Jackson Databind** → `2.21.5` (CVE-2026-54515).
  - **Apache Tomcat Embed** → `10.1.55`.
  - **Netty Handler** → `4.1.133.Final`.
  - **Spring Framework** → `6.2.18`.
  - **Logback** → `1.5.32` (CVE-2025-11228, CVE-2026-1225).

- **Vulnerabilidades (imagem Docker — Alpine 3.24):** remediação de achados **Critical** e **High** na camada OS da imagem publicada no GHCR:
  - **sqlite-libs** → `3.53.2-r0` (CVE-2026-11822, CVE-2026-11824).
  - **libgcrypt** → versão corrigida via Alpine 3.24 (CVE-2026-41989).

- **Ressalva:** a atualização para a versão **1.0.6** é **altamente recomendada** para participantes em produção. **Não há alteração funcional** no contrato da API.

```bash
docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v1.0.6
```

Evidências: [`docs/vulnerabilities/`](docs/vulnerabilities/) · [Wiki — Varreduras de vulnerabilidade](https://github.com/br-openinsurance/opin-mop-gateway-pub/wiki/Wiki#varreduras-de-vulnerabilidade).

---
<a id="v1-0-5"></a>

## 1.0.5

### New features

- **Promoção da branch (`main`)**: a release **1.0.5** consiste, essencialmente, na organização do código para a tag adequada. **Não há alteração funcional no gateway**: o que já estava validado na branch **`main`** — linha oficial de produção do repositório, distinta da **`develop`** (homologação/sandbox) — passa a ser publicado com o versionamento correto. O pipeline publica a imagem Docker no **GHCR** com a tag **`main`** (e `main-<sha>`), devidamente identificada e pronta para deploy nos ambientes produtivos dos participantes.
- **Imagem Docker de produção (GHCR):**

```bash
docker pull ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:v1.0.5
```

- **Ressalva**: a atualização para a versão **1.0.5** é altamente recomendada, pois garante o alinhamento com a linha oficial de produção do repositório (**`main`**), assegurando compatibilidade com os artefatos atualmente disponibilizados pelo pipeline e reduzindo riscos de divergências entre ambientes, problemas de suporte e inconsistências em futuras evoluções da solução.

### Enhancements

- **Scan Trivy (Aqua Security / `tenable/trivy`)**: imagens de container republicadas após varredura de vulnerabilidades (**Critical** e **High**) sem achados pendentes na imagem de release. Escopo de severidade, relatórios e evidências: [Wiki técnico — Varreduras de vulnerabilidade](https://github.com/br-openinsurance/opin-mop-gateway-pub/wiki/Wiki#varreduras-de-vulnerabilidade).
- **Guia `validations` na resposta HTTP**: documentação do objeto **`validations`** (`status`, `total`, `pending`) devolvido em **`200`**/`202`, para a participante analisar aderência à spec Open Insurance na própria resposta — **`validations.status: ERROR` não bloqueia** o envio ao MOP quando a requisição foi aceita.
- **Guia dos headers `origin`, `httpType` e `statusCode`**: documentação das combinações aceitas — `client`+`Request` (valida **requestBody**) e `server`+`Response`+`statusCode` (valida **response body**; ex.: POST consents v3 sucesso = **`201`**). Combinações inconsistentes → HTTP **400**. Detalhes: [`PATH_MOP_HEADER.md`](https://github.com/br-openinsurance/opin-mop-gateway-pub/blob/main/docs/PATH_MOP_HEADER.md) · cenários de teste: [`CENARIOS_TESTE_QA.md`](https://github.com/br-openinsurance/opin-mop-gateway-pub/blob/main/docs/CENARIOS_TESTE_QA.md).

### Bug fixes

- Não reportados nesta versão.

---
<a id="v1-0-4"></a>

## 1.0.4

### New features

- **Validações reportadas às participantes (MOP Client)**: o gateway passa a devolver, na resposta HTTP de sucesso (`200` ou `202`), o objeto **`validations`** com `status`, `total` e `pending`, resultado das checagens OpenAPI (e demais validações do fluxo), permitindo que a aplicação participante **analise advertências e inconsistências** sem depender apenas de logs internos.
- **Fila de DLQ (Dead-Letter Queue)**: quando um evento na fila de retry (`mop.client.retry.queue`) **excede o número máximo de tentativas** configurado (`mop.client.retry.dlq.max-attempts`, padrão **5**), o MOP Client **encaminha automaticamente** o payload para a fila **`mop.client.retry.dlq`**, com metadados de rastreio (`correlationId`, `dlqReason`, `lastFailureDetail`, contador de tentativas). O **consumo e reenvio** a partir da DLQ ficam sob responsabilidade do **participante**.

### Enhancements

- **`clientSSId` opcional**: o header `clientSSId` deixa de ser obrigatório no contrato do gateway. Esse identificador **só se aplica às fases 2 e 3** do Open Insurance; integrações que não operam nessas fases podem omitir o header. Quando ausente, a resposta HTTP utiliza `origin` como fallback e o trace interno segue o processamento normalmente.
- **Acoplamento `origin` / `httpType` / `statusCode`**: apenas `client`+`Request` (valida requestBody) ou `server`+`Response`+`statusCode` (valida response body da spec). Combinações inconsistentes retornam HTTP 400.
- **`request.header` na resposta**: eco dos headers HTTP recebidos no objeto `request` das respostas 200/202.
- **Pré-carga de specs OpenAPI no startup**: log `[OPENAPI]` e verificação da rota consents v3 no boot.
- **Documentação**: README, [`PATH_MOP_HEADER.md`](https://github.com/br-openinsurance/opin-mop-gateway-pub/blob/main/docs/PATH_MOP_HEADER.md), [`CENARIOS_TESTE_QA.md`](https://github.com/br-openinsurance/opin-mop-gateway-pub/blob/main/docs/CENARIOS_TESTE_QA.md) e especificação do gateway alinhados ao contrato `origin`/`httpType`/`statusCode` e ao path MOP completo.

### Bug fixes

- **Validação OpenAPI com path relativo**: corrigida falha em que o validador openapi4j recebia apenas o segmento da operação (ex.: `/consents`) em vez do path MOP completo (`/open-insurance/consents/v3/consents`), gerando `Operation path not found` com headers corretos.
- **Header `path` incompleto**: rejeição explícita (HTTP 400) quando o path não normaliza para `/open-insurance/...`.

---
<a id="v1-0-3"></a>

## 1.0.3

### New features

- **Nova versão disponibilizada para deploy**: esta release marca a disponibilização de uma nova versão do MOP Client para implantação nos ambientes dos participantes.
- **Versão promovida para produção**: a versão foi incluída no ambiente de produção, ficando disponível para utilização operacional conforme o cronograma de implantação de cada participante.
- **URL de produção:** https://mop-server-entrypoint.opinbrasil.com.br/

### Enhancements

- **Atualização de versão**: consolidação das melhorias e correções entregues nas versões anteriores, mantendo alinhamento entre os ambientes homologados e o ambiente produtivo.
- **Comunicação de disponibilidade**: documentação atualizada para refletir a nova versão disponibilizada e sua respectiva entrada em produção.

### Bug fixes

- Não reportados nesta versão.

---
<a id="v1-0-2"></a>

## 1.0.2

### New features

- **Header opcional `traceOrigin`**: novo header HTTP para indicar a origem do evento de trace (ex.: `CLIENT`, `SERVER`). Quando informado, o valor é enviado ao servidor MOP no rastreio do evento e mantido nas tentativas de reenvio quando o MOP estiver indisponível.

### Enhancements

- **Headers opcionais de trace**: `traceOrigin` e `X-Mop-Reportid` permanecem **não obrigatórios** — a requisição segue normalmente se forem omitidos; o gateway preenche valores padrão quando necessário (etapa do fluxo e data do passo derivados internamente no `MessageDTO`, identificador de relatório MOP).
- **Documentação do contrato da API**: especificação OpenAPI, README e guia de cenários de QA atualizados com a lista de headers **obrigatórios** e **opcionais**, incluindo exemplos de requisição mínima e completa.

### Bug fixes

- Não reportados nesta versão.

---

<a id="v1-0-1"></a>

## 1.0.1

### New features

- **Bloqueio de múltiplos body**: uma única request deve conter **um único payload**; requisições com múltiplos body **não são aceitas**.

### Enhancements

- A funcionalidade de **múltiplos body** **não está mais disponível**.

### Bug fixes

- fix(chamado 19650) (2026-05-07): avoid PayloadSigner init when signing disabled
  - Data da correção: 2026-05-07
  - When `MOP_PAYLOAD_SIGNING_ENABLED=false` and JWS variables are missing or blank (*variáveis ausentes/em branco*), prevent Spring startup failures (*falha na inicialização do Spring*) by skipping `JwtPayloadSigner` instantiation (PEM/Base64 decode) and enforcing signing prerequisites (*pré-requisitos de assinatura*) only when signing is enabled.

---

<a id="v1-0-0"></a>

## 1.0.0

Esta é a **primeira entrega unificada** da solução que os participantes do Open Insurance utilizam para conferir, preparar e enviar ao **MOP** os eventos de rastreio exigidos pela regulação. Antes era necessário instalar e cuidar de **dois serviços distintos** (validação por um lado, anonimização por outro); agora tudo se concentra em **uma única aplicação**, com um fluxo contínuo do pedido recebido até a entrega ao ambiente central.

A versão **1.0.0** agrupa num só pacote o que, em outra abordagem, poderia ter sido lançado em fases separadas. **Se o MOP ou a rede falharem no momento do envio**, o pedido **não se descarta**: fica guardado para **tentativa posterior**, sem obrigar o cliente que chamou a API a resolver o reenvio manualmente. A **forma de configurar o ambiente** foi simplificada e padronizada, e a **documentação foi alinhada ao comportamento real da aplicação**, para quem implanta e opera saber exatamente o que definir em cada ambiente — com menos ambiguidade entre o que está escrito e o que acontece em produção.

As secções seguintes detalham, por categoria, as capacidades incluídas neste lançamento.

### New features

#### API HTTP unificada

- Endpoint **`POST /data`** (com `server.servlet.context-path` padrão **`/v1/anonymize`** → URL completa `POST /v1/anonymize/data`).
- Fluxo único: validação de headers → parse JSON opcional → validação OpenAPI → busca de regras de anonimização no MOP → anonimização → assinatura JWS (quando habilitada) → envio ao **`/process`** do MOP.

#### Resiliência

- **Resilience4j**: circuit breakers `mopAnonymizationConfig` (GET das regras) e `mopProcessEndpoint` (POST ao MOP).
- **Semântica HTTP explícita**: **`200 OK`** quando o payload é entregue ao MOP de forma síncrona; **`202 Accepted`** com `status: ACCEPTED` quando o MOP está indisponível e o pedido é **persistido na fila de retry** (`mop.client.retry.queue`).
- **Sonda de disponibilidade** do MOP (configurável em `mop.server.availability.*`) com métricas para observabilidade, sem depender do circuit breaker da config de anonimização.

#### Reprocessamento

- Fila **RabbitMQ** dedicada ao retry do cliente (`mop.client.retry.queue` e propriedades `mop.client.retry.*`).
- **Replay agendado** que drena a fila quando o broker e o MOP voltam ao normal (`replay.enabled`, intervalos e lotes configuráveis por profile).

### Enhancements

#### Melhorias no YAML e unificação de configuração

- **Namespace `mop.*`** centralizado: endpoints (`mop.endpoints.process`, `mop.endpoints.anonymization-config`), assinatura (`mop.payload-signing.*`), cliente retry (`mop.client.retry.*`) e disponibilidade (`mop.server.availability.*`).
- **URLs do MOP** apenas como URL completa, via **`MOP_PROCESS_URL`**, **`MOP_ANONYMIZATION_CONFIG_URL`** e **`MOP_PROCESS_METHOD`**, alinhadas a `mop.endpoints` — eliminação do modelo legado com composição host/path e prefixo `EXTERNAL_*` fragmentado.
- **Variáveis de ambiente** e **README** / **`docs/VARIAVEIS_DE_AMBIENTE.md`** harmonizados com o `application.yml`, evitando divergência entre documentação e o que o Boot resolve no boot.

#### Contrato e documentação (OpenAPI)

- Especificação **`mop-gateway-api-specification.yml`** atualizada com respostas **`200`** (entrega síncrona) e **`202`** (aceite para entrega assíncrona), incluindo o schema **`AcceptedResponse`**.
- **README** descreve o contrato 200 vs 202 e as variáveis obrigatórias / opcionais em linha com o projeto.
 
### Bug fixes

- Não reportados.

---

**Projeto:** [github.com/br-openinsurance-infra/opin-mop-gateway](https://github.com/br-openinsurance-infra/opin-mop-gateway)
