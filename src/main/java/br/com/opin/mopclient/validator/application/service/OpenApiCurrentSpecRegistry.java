package br.com.opin.mopclient.validator.application.service;

import br.com.opin.mopclient.validator.shared.util.FileUtils;
import br.com.opin.mopclient.validator.shared.util.OpenApiPathMatcher;
import org.openapi4j.parser.OpenApi3Parser;
import org.openapi4j.parser.model.v3.OpenApi3;
import org.openapi4j.parser.model.v3.Server;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Resolves modular Open Insurance specs from {@code swagger/v3/}, {@code swagger/v2/} and {@code swagger/v1/}.
 * <p>
 * Paths {@code /open-insurance/.../vN/...} are resolved only against {@code swagger/vN/}, so a v1
 * request keeps the original spec and is not validated with a v2/v3 copy. Paths outside Open Insurance
 * (PCM ingestion, etc.) keep the previous order: v3, then v2, then v1.
 */
@Component
public class OpenApiCurrentSpecRegistry {

    private static final Logger logger = LoggerFactory.getLogger(OpenApiCurrentSpecRegistry.class);
    /**
     * {@code classpath*:} scans every classpath root (required for Spring Boot fat JARs).
     */
    private static final String V3_SPECS_PATTERN = "classpath*:swagger/v3/*.yaml";
    private static final String V2_SPECS_PATTERN = "classpath*:swagger/v2/*.yaml";
    private static final String V1_SPECS_PATTERN = "classpath*:swagger/v1/*.yaml";
    private static final String V3_LOAD_PREFIX = "v3:";
    private static final String V2_LOAD_PREFIX = "v2:";
    private static final String V1_LOAD_PREFIX = "v1:";

    private final Object loadLock = new Object();
    private final List<RegisteredRoute> routes = new ArrayList<>();
    private final List<String> failedSpecFiles = new ArrayList<>();
    private final Set<String> loadedSpecKeys = new HashSet<>();
    private final Set<String> failedSpecKeys = new HashSet<>();

    private Resource[] v3SpecResources;
    private Resource[] v2SpecResources;
    private Resource[] v1SpecResources;
    private OpenApiSpecPathIndex v3PathIndex;
    private OpenApiSpecPathIndex v2PathIndex;
    private OpenApiSpecPathIndex v1PathIndex;
    private volatile boolean pathIndexBuilt;

    /**
     * OpenAPI contract path for a concrete MOP path.
     * {@code /open-insurance/consents/v2/consents/urn:seguradora:ABC123}
     * becomes {@code /open-insurance/consents/v2/consents/{consentId}}.
     */
    public Optional<String> contractEndpoint(String mopPath) {
        return resolve(mopPath).map(resolution ->
                OpenApiPathMatcher.buildMopPath(resolution.basePath(), resolution.pathTemplate(), Map.of()));
    }

    /**
     * Resolves a full MOP path to the best matching spec and relative operation path.
     * Uses the lightweight index to locate the spec file, then parses only that file if needed.
     */
    public Optional<OpenApiSpecResolution> resolve(String mopPath) {
        String normalizedMopPath = OpenApiPathMatcher.normalizePath(mopPath);
        ensurePathIndexBuilt();

        Optional<Integer> apiVersion = OpenApiPathMatcher.openInsuranceApiVersion(normalizedMopPath);
        Optional<OpenApiSpecResolution> match = findMatch(normalizedMopPath, apiVersion);
        if (match.isPresent()) {
            return match;
        }

        synchronized (loadLock) {
            match = findMatch(normalizedMopPath, apiVersion);
            if (match.isPresent()) {
                return match;
            }
            if (apiVersion.isPresent()) {
                return resolveFromVersionIndex(normalizedMopPath, apiVersion.get());
            }
            match = loadAndMatch(normalizedMopPath, v3PathIndex, V3_LOAD_PREFIX, apiVersion);
            if (match.isPresent()) {
                return match;
            }
            match = loadAndMatch(normalizedMopPath, v2PathIndex, V2_LOAD_PREFIX, apiVersion);
            if (match.isPresent()) {
                return match;
            }
            return loadAndMatch(normalizedMopPath, v1PathIndex, V1_LOAD_PREFIX, apiVersion);
        }
    }

    private Optional<OpenApiSpecResolution> resolveFromVersionIndex(String normalizedMopPath, int apiVersion) {
        OpenApiSpecPathIndex index = pathIndexFor(apiVersion);
        String loadPrefix = loadPrefixFor(apiVersion);
        if (index == null || loadPrefix == null) {
            return Optional.empty();
        }
        Optional<OpenApiSpecPathIndex.IndexedRoute> indexed = index.findBestMatch(normalizedMopPath);
        if (indexed.isEmpty()) {
            return Optional.empty();
        }
        if (apiVersion == 1) {
            logger.info(
                    "OpenAPI path resolved from swagger/v1/ | mopPath={} | spec={}",
                    normalizedMopPath,
                    indexed.get().sourceFile());
        }
        index.resourceFor(indexed.get().sourceFile())
                .ifPresent(resource -> loadSpecFileIfNeeded(resource, loadPrefix));
        return findMatch(normalizedMopPath, Optional.of(apiVersion));
    }

    private Optional<OpenApiSpecResolution> loadAndMatch(
            String normalizedMopPath,
            OpenApiSpecPathIndex index,
            String loadPrefix,
            Optional<Integer> apiVersion) {
        Optional<OpenApiSpecPathIndex.IndexedRoute> indexed = index.findBestMatch(normalizedMopPath);
        if (indexed.isEmpty()) {
            return Optional.empty();
        }
        index.resourceFor(indexed.get().sourceFile())
                .ifPresent(resource -> loadSpecFileIfNeeded(resource, loadPrefix));
        return findMatch(normalizedMopPath, apiVersion);
    }

    /**
     * Loads every spec file under {@code swagger/v3/}, {@code swagger/v2/} and {@code swagger/v1/}.
     * Intended for tests and diagnostics only; production code should rely on {@link #resolve(String)}.
     */
    public void loadAllSpecs() {
        synchronized (loadLock) {
            ensurePathIndexBuilt();
            for (Resource resource : v3SpecResources) {
                loadSpecFileIfNeeded(resource, V3_LOAD_PREFIX);
            }
            for (Resource resource : v2SpecResources) {
                loadSpecFileIfNeeded(resource, V2_LOAD_PREFIX);
            }
            for (Resource resource : v1SpecResources) {
                loadSpecFileIfNeeded(resource, V1_LOAD_PREFIX);
            }
            logger.info(
                    "Modular OpenAPI registry fully loaded: {} spec file(s), {} route(s), {} failure(s)",
                    loadedSpecFileCount(),
                    routeCount(),
                    failedSpecFiles.size());
        }
    }

    public int routeCount() {
        synchronized (routes) {
            return routes.size();
        }
    }

    public int loadedSpecFileCount() {
        synchronized (loadLock) {
            return loadedSpecKeys.size();
        }
    }

    public int discoveredSpecFileCount() {
        synchronized (loadLock) {
            ensureResourcesDiscovered();
            return v3SpecResources.length + v2SpecResources.length + v1SpecResources.length;
        }
    }

    /**
     * Routes indexed in the lightweight metadata index (all specs, no openapi4j parse).
     */
    public int indexedRouteCount() {
        synchronized (loadLock) {
            ensurePathIndexBuilt();
            return v3PathIndex.routeCount() + v2PathIndex.routeCount() + v1PathIndex.routeCount();
        }
    }

    public List<String> failedSpecFiles() {
        synchronized (loadLock) {
            return Collections.unmodifiableList(failedSpecFiles);
        }
    }

    /**
     * Resolves the Open Insurance phase for a MOP path (wiki-aligned catalog).
     */
    public OpenInsurancePhase phaseForPath(String mopPath) {
        ensurePathIndexBuilt();
        String normalized = OpenApiPathMatcher.normalizePath(mopPath);
        Optional<Integer> apiVersion = OpenApiPathMatcher.openInsuranceApiVersion(normalized);
        if (apiVersion.isPresent()) {
            OpenApiSpecPathIndex index = pathIndexFor(apiVersion.get());
            if (index != null) {
                return index.findBestMatch(normalized)
                        .map(OpenApiSpecPathIndex.IndexedRoute::phase)
                        .orElseGet(() -> OpenApiSpecPhaseCatalog.phaseForMopPath(mopPath));
            }
            return OpenApiSpecPhaseCatalog.phaseForMopPath(mopPath);
        }
        return v3PathIndex.findBestMatch(normalized)
                .or(() -> v2PathIndex.findBestMatch(normalized))
                .or(() -> v1PathIndex.findBestMatch(normalized))
                .map(OpenApiSpecPathIndex.IndexedRoute::phase)
                .orElseGet(() -> OpenApiSpecPhaseCatalog.phaseForMopPath(mopPath));
    }

    private void ensurePathIndexBuilt() {
        ensureResourcesDiscovered();
        if (pathIndexBuilt) {
            return;
        }
        synchronized (loadLock) {
            if (pathIndexBuilt) {
                return;
            }
            v3PathIndex = new OpenApiSpecPathIndex();
            v3PathIndex.build(v3SpecResources);
            v2PathIndex = new OpenApiSpecPathIndex();
            v2PathIndex.build(v2SpecResources);
            v1PathIndex = new OpenApiSpecPathIndex();
            v1PathIndex.build(v1SpecResources);
            pathIndexBuilt = true;
        }
    }

    private void ensureResourcesDiscovered() {
        if (v3SpecResources != null) {
            return;
        }
        synchronized (loadLock) {
            if (v3SpecResources != null) {
                return;
            }
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            try {
                v3SpecResources = safeGetResources(resolver, V3_SPECS_PATTERN);
                v2SpecResources = resolver.getResources(V2_SPECS_PATTERN);
                if (v2SpecResources.length == 0 && v3SpecResources.length == 0) {
                    throw new IllegalStateException(
                            "No OpenAPI specs found at " + V3_SPECS_PATTERN + " or " + V2_SPECS_PATTERN
                                    + " — check swagger/v3/ and swagger/v2/ on the classpath");
                }
                try {
                    v1SpecResources = resolver.getResources(V1_SPECS_PATTERN);
                } catch (Exception versionScan) {
                    logger.warn("Failed to scan swagger/v1/ — older-spec fallback disabled", versionScan);
                    v1SpecResources = new Resource[0];
                }
                logger.debug(
                        "Discovered OpenAPI specs | swagger/v3={} | swagger/v2={} | swagger/v1={}",
                        v3SpecResources.length,
                        v2SpecResources.length,
                        v1SpecResources.length);
            } catch (IllegalStateException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException("Failed to scan swagger/v3, swagger/v2 or swagger/v1 specs", e);
            }
        }
    }

    private static Resource[] safeGetResources(PathMatchingResourcePatternResolver resolver, String pattern) {
        try {
            return resolver.getResources(pattern);
        } catch (Exception e) {
            logger.warn("Failed to scan {} — skipping", pattern, e);
            return new Resource[0];
        }
    }

    private Optional<OpenApiSpecResolution> findMatch(String normalizedMopPath, Optional<Integer> requiredApiVersion) {
        RegisteredRoute bestMatch = null;
        int bestScore = -1;
        synchronized (routes) {
            for (RegisteredRoute route : routes) {
                if (requiredApiVersion.isPresent() && !routeMatchesApiVersion(route, requiredApiVersion.get())) {
                    continue;
                }
                String relativePath = OpenApiPathMatcher.toRelativePath(normalizedMopPath, route.basePath());
                if (relativePath == null) {
                    continue;
                }
                if (!OpenApiPathMatcher.pathTemplateMatches(route.pathTemplate(), relativePath)) {
                    continue;
                }
                int score = route.basePath().length() + route.pathTemplate().length();
                if (score > bestScore) {
                    bestScore = score;
                    bestMatch = route;
                }
            }
        }
        if (bestMatch == null) {
            return Optional.empty();
        }
        return Optional.of(new OpenApiSpecResolution(
                bestMatch.openApi(),
                bestMatch.basePath(),
                OpenApiPathMatcher.toRelativePath(normalizedMopPath, bestMatch.basePath()),
                bestMatch.pathTemplate(),
                bestMatch.sourceFile(),
                OpenApiSpecPhaseCatalog.phaseForFile(bestMatch.sourceFile())));
    }

    private static boolean routeMatchesApiVersion(RegisteredRoute route, int apiVersion) {
        Optional<Integer> fromFile = OpenApiSpecFileVersion.versionFromFileName(route.sourceFile());
        if (fromFile.isPresent()) {
            return fromFile.get() == apiVersion;
        }
        Optional<Integer> fromBasePath = OpenApiPathMatcher.openInsuranceApiVersion(route.basePath() + "/");
        return fromBasePath.isEmpty() || fromBasePath.get() == apiVersion;
    }

    private OpenApiSpecPathIndex pathIndexFor(int apiVersion) {
        return switch (apiVersion) {
            case 3 -> v3PathIndex;
            case 2 -> v2PathIndex;
            case 1 -> v1PathIndex;
            default -> null;
        };
    }

    private static String loadPrefixFor(int apiVersion) {
        return switch (apiVersion) {
            case 3 -> V3_LOAD_PREFIX;
            case 2 -> V2_LOAD_PREFIX;
            case 1 -> V1_LOAD_PREFIX;
            default -> null;
        };
    }

    private void loadSpecFileIfNeeded(Resource resource, String loadPrefix) {
        String fileName = resource.getFilename();
        if (fileName == null) {
            return;
        }
        String loadKey = loadPrefix + fileName;
        if (OpenApiSpecPhaseCatalog.excludedFromOpenInsuranceValidation(fileName)
                || loadedSpecKeys.contains(loadKey)
                || failedSpecKeys.contains(loadKey)) {
            return;
        }
        loadSpecFile(resource, loadKey);
    }

    private void loadSpecFile(Resource resource, String loadKey) {
        String fileName = resource.getFilename() != null ? resource.getFilename() : "unknown.yaml";
        try (InputStream inputStream = resource.getInputStream()) {
            OpenApi3 openApi = new OpenApi3Parser().parse(FileUtils.inputStreamToFile(inputStream, fileName), false);
            OpenApiSpecCompatibilityPatcher.patch(openApi);
            OpenApiSpecFileVersion.applyToParsedSpec(openApi, fileName);
            String basePath = OpenApiSpecFileVersion.applyToBasePath(fileName, extractBasePathFromSpec(openApi));
            var paths = openApi.getPaths();
            if (paths == null || paths.isEmpty()) {
                failedSpecKeys.add(loadKey);
                failedSpecFiles.add(fileName + " (no paths)");
                logger.warn("OpenAPI spec {} has no paths section", fileName);
                return;
            }
            synchronized (routes) {
                for (String pathTemplate : paths.keySet()) {
                    routes.add(new RegisteredRoute(basePath, pathTemplate, fileName, openApi));
                }
            }
            loadedSpecKeys.add(loadKey);
            logger.debug("Loaded spec {} with basePath={} and {} path(s)", fileName, basePath, paths.size());
        } catch (Exception e) {
            failedSpecKeys.add(loadKey);
            failedSpecFiles.add(fileName + " (" + e.getMessage() + ")");
            logger.warn("Failed to load OpenAPI spec {} — skipping", fileName, e);
        }
    }

    private static String extractBasePathFromSpec(OpenApi3 openApi) {
        List<Server> servers = openApi.getServers();
        if (servers == null || servers.isEmpty() || servers.get(0).getUrl() == null) {
            return "/";
        }
        return OpenApiPathMatcher.extractBasePath(servers.get(0).getUrl());
    }

    private record RegisteredRoute(
            String basePath,
            String pathTemplate,
            String sourceFile,
            OpenApi3 openApi) {
    }
}
