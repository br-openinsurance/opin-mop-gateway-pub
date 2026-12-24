# Eclipse Temurin JRE 17.0.21+9 + Alpine 3.24 (runtime OS).
# Pin da CPU de outubro/2026: sai de 17.0.20 (CVE-2026-94103 e demais do ciclo 17.0.20).
# Alpine NÃO inclui systemd/udev, eliminando por construção:
#   CVE-2026-40224 / CVE-2026-40225 / CVE-2026-40226 (libsystemd0, libudev1).
# Alpine 3.24 traz sqlite-libs 3.53.2+ e libgcrypt 1.11.3+ (CVE-2026-11822/11824, CVE-2026-41989).
FROM eclipse-temurin:17.0.21_9-jre-alpine-3.24 AS temurin

FROM alpine:3.24

# Dependências de runtime do Temurin (HTTPS, timezone, locale) — não vêm só com COPY do JRE.
# Wiz (2026-12) na imagem 2.0.0: HIGH em libcrypto3/libssl3 3.5.9-r1 e busybox 1.37.0-r31.
# Novo scan Wiz (2026-12): busybox/busybox-binsh/ssl_client 1.37.0-r32 (CVE-2026-124747)
# e krb5-libs 1.22.3-r0 (CVE-2026-155441 CRITICAL com exploit público, CVE-2026-144713,
# CVE-2026-144714, CVE-2026-137717).
# O rebuild só passa se o índice Alpine 3.24 já tiver os pacotes corrigidos.
RUN apk update && \
    apk upgrade --no-cache --available && \
    apk add --no-cache \
        ca-certificates tzdata musl-locales musl-locales-lang bind-tools \
        'libcrypto3>=3.5.9-r2' \
        'libssl3>=3.5.9-r2' \
        'busybox>=1.37.0-r35' \
        'busybox-binsh>=1.37.0-r35' \
        'ssl_client>=1.37.0-r35' \
        'krb5-libs>=1.22.5-r0' && \
    rm -rf /var/cache/apk/*

ENV JAVA_HOME=/opt/java/openjdk
ENV PATH="${JAVA_HOME}/bin:${PATH}"

COPY --from=temurin ${JAVA_HOME} ${JAVA_HOME}

WORKDIR /app

# O nome do arquivo é definido pelo finalName no pom.xml (gateway.jar).
COPY target/gateway.jar /app/mop-client-gateway.jar

EXPOSE 8081

CMD ["java", "-jar", "/app/mop-client-gateway.jar"]
