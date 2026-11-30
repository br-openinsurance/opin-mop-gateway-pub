# ReDoc — contrato OpenAPI do MOP Client

A documentação interativa **ReDoc** renderiza as specs YAML do próprio gateway (não as specs Open Insurance usadas na validação de payload).

## No gateway em execução

Com `server.servlet.context-path=/v1` (padrão):

| Página | URL |
|--------|-----|
| ReDoc (rastreio) | `GET http://localhost:8081/v1/docs` |
| ReDoc (funil) | `GET http://localhost:8081/v1/docs?spec=funil` |
| YAML do rastreio | `GET http://localhost:8081/v1/docs/specs/gateway.yml` |
| YAML do funil | `GET http://localhost:8081/v1/docs/specs/funil.yml` |

Perfil `local` (`context-path=/v1/anonymize`, porta 8080): use o prefixo `http://localhost:8080/v1/anonymize/docs`.

O HTML carrega o bundle ReDoc **2.5.0** (jsDelivr) e o YAML servido pelo próprio processo (`OpenApiRedocController`). Fonte:

- Rastreio: [`mop-gateway-api-specification.yml`](../src/main/resources/mop-gateway-api-specification.yml) — `POST /anonymize/data`
- Funil: [`swagger/consent-funnel/consent-funnel.yml`](../src/main/resources/swagger/consent-funnel/consent-funnel.yml) — `POST /data-funil-consents`

## O que o ReDoc não cobre

As specs em `swagger/v1|v2|v3/` são gabaritos **Open Insurance** usados pelo validador no `POST /data`. Não entram nesta UI. Para montar o header `path`, use [`PATH_MOP_HEADER.md`](PATH_MOP_HEADER.md) e [`SWAGGER_FASES.md`](SWAGGER_FASES.md).
