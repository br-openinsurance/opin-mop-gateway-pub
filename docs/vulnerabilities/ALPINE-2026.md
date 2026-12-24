# CVEs Alpine — imagem Docker (2026)

Achados **Critical** e **High** na camada OS da imagem `eclipse-temurin:17-jre-alpine` (policy **CS-ST009** maturity 4).

## Pacotes afetados

| Pacote | Versão vulnerável | CVEs | CVSS | Fix mínimo | Remediação |
|--------|-------------------|------|------|------------|------------|
| `sqlite-libs` | 3.51.2-r0 | CVE-2026-11822, CVE-2026-11824 | **9.8** | 3.53.2-r0 | Repositório Alpine **v3.24** (`apk upgrade`) |
| `libgcrypt` | 1.11.2-r0 | CVE-2026-41989 | **7.5** | 1.11.3-r0 | Repositório Alpine **v3.24** (`apk upgrade`) |

> O branch **v3.23** do Alpine ainda publica `sqlite-libs` 3.51.2-r0. A correção só aparece a partir do **v3.24** (`sqlite-libs` 3.53.2-r0, `libgcrypt` 1.12.2-r0).

## Remediação no Dockerfile

Build **multi-stage**: JRE Temurin **17.0.21+9** (CVE-2026-94103) copiado para runtime **`alpine:3.24`**:

```dockerfile
FROM eclipse-temurin:17.0.21_9-jre-alpine-3.24 AS temurin
FROM alpine:3.24
COPY --from=temurin /opt/java/openjdk /opt/java/openjdk
```

A tag `eclipse-temurin:17.0.21_9-jre-alpine-3.24` já está em uso no `Dockerfile`.

## Verificação

Após rebuild, confirmar versões na imagem:

```bash
docker run --rm <imagem> sh -c "apk info sqlite-libs libgcrypt"
```

Esperado: `sqlite-libs-3.53.2-r0` (ou superior) e `libgcrypt` ≥ 1.11.3-r0.

## Wiz — imagem 2.0.0 (2026-12)

A tag publicada `ghcr.io/br-openinsurance/opin-mop-gateway-pub/open-insurance-mop-gateway:2.0.0` foi reprovada no image scan (Wiz), severidade **HIGH**, pacotes do Alpine **3.24** congelados no build da 2.0.0. Não há waiver na esteira do consumidor. Os fixes já estão no repositório Alpine; um rebuild com `apk upgrade` sobre `alpine:3.24` atual puxa as revisões corrigidas. O `Dockerfile` recusa o build se o índice ainda servir a revisão vulnerável.

| Pacote | Versão na 2.0.0 | CVEs | Fix mínimo |
|--------|-----------------|------|------------|
| `libcrypto3` | 3.5.9-r1 | CVE-2026-124709, CVE-2026-107494, CVE-2026-107493, CVE-2026-121482 | 3.5.9-r2 ou 3.5.10-r0 |
| `libssl3` | 3.5.9-r1 | CVE-2026-84786, CVE-2026-107494, CVE-2026-124709, CVE-2026-107493, CVE-2026-121482 | 3.5.9-r2 ou 3.5.10-r0 |
| `busybox`, `busybox-binsh`, `ssl_client` | 1.37.0-r31 | CVE-2026-140044 | 1.37.0-r32 |

Novo scan Wiz (2026-12), policy **Maturity4**, sobre a imagem reconstruída (busybox 1.37.0-r32 e `krb5-libs` 1.22.3-r0):

| Pacote | Versão encontrada | CVEs | Severidade | Exploit público | Fix mínimo |
|--------|-------------------|------|------------|-----------------|------------|
| `busybox`, `busybox-binsh`, `ssl_client` | 1.37.0-r32 | CVE-2026-124747 | HIGH | Não | 1.37.0-r35 |
| `krb5-libs` | 1.22.3-r0 | CVE-2026-155441 | **CRITICAL** | **Sim** | 1.22.5-r0 |
| `krb5-libs` | 1.22.3-r0 | CVE-2026-144713, CVE-2026-144714, CVE-2026-137717 | HIGH | Não | 1.22.4-r0 (coberto pelo 1.22.5-r0) |

O `Dockerfile` passa a exigir `busybox`, `busybox-binsh` e `ssl_client` ≥ **1.37.0-r35** e `krb5-libs` ≥ **1.22.5-r0**; sem esses pacotes no índice Alpine 3.24, o build falha.

Publicação da imagem reconstruída: **2.1.0**.

Após o rebuild:

```bash
docker run --rm <imagem> sh -c "apk info -e libcrypto3 libssl3 busybox busybox-binsh ssl_client"
```

Esperado: `libcrypto3` e `libssl3` ≥ 3.5.9-r2; `busybox`, `busybox-binsh` e `ssl_client` ≥ 1.37.0-r35; `krb5-libs` ≥ 1.22.5-r0 (`apk info -e krb5-libs`).

## Último scan

**2026-10-06** — Trivy na CI (`develop`): Alpine **3.24.2** com **0** vulnerabilidades. Screenshot: [`image-20261006-152900.png`](image-20261006-152900.png). O scan Wiz de dezembro/2026 é posterior a esse Trivy e achou os pacotes acima na tag **2.0.0** já publicada.
