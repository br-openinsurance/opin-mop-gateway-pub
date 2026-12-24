# swagger/v3

Specs cujo path na URL e `/v3/` — **Certifying** da Fase 1 (wiki 3.0.0 / 3.0.0-rc).

Tambem: `consents_v3.yaml`, `resources_v3.yaml` (Fases 2 e 3).

## Fase 1 v3 (APIs Open Data)

Os 32 specs de Fase 1 abaixo sao os arquivos oficiais Certifying 3.0.0 (`info.version: 3.0.0`),
com `servers.url` em `/open-insurance/products-services/v3` ou `/open-insurance/channels/v3`.
Um `path` `/open-insurance/<api>/v3/...` e validado **somente** contra esta pasta (fase `FASE_1`);
`/v1/` e `/v2/` continuam validados contra `swagger/v1/` e `swagger/v2/`.

| Arquivo | Origem (arquivo oficial recebido) |
|---|---|
| `data_channels_v3.yaml` | `data_channels-rc3.yaml` (RC3) |
| `person_v3.yaml` | `person-rc2.yaml` (RC2) |
| `pension-plan_v3.yaml` | `pension-plan-rc2.yaml` (RC2) |
| `life-pension_v3.yaml` | `life-pension-rc2.yaml` (RC2) |
| demais `<nome>_v3.yaml` | `<nome>.yaml` |

Lista completa: `assistance-general-assets`, `auto-extended-warranty`, `auto-insurance`, `business`,
`capitalization-title`, `condominium`, `cyber-risk`, `data_channels`, `directors-officers-liability`,
`domestic-credit`, `engineering`, `environmental-liability`, `equipment-breakdown`,
`errors-omissions-liability`, `export-credit`, `extended-warranty`, `financial-risk`, `general-liability`,
`home-insurance`, `housing`, `intermediary`, `life-pension`, `lost-profit`, `pension-plan`, `person`,
`private-guarantee`, `public-guarantee`, `referenced-network`, `rent-guarantee`, `rural`, `stop-loss`, `transport`.

Para atualizar um spec de Fase 1 v3, substitua o `<nome>_v3.yaml` correspondente (sem o sufixo `-rcN`).
O teste `Fase1OpenDataWikiAlignmentTest` cobre todos os paths.
