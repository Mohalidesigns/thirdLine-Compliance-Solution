package com.atheris.compliance.tenant.backend.shared.platform.client;

import com.atheris.compliance.tenant.backend.modules.onboarding.dto.RegulatorSummary;
import com.atheris.compliance.tenant.backend.modules.onboarding.entity.TenantProfile;
import com.atheris.compliance.tenant.backend.modules.onboarding.repository.TenantProfileRepository;
import com.atheris.compliance.tenant.backend.shared.platform.dto.*;
import com.atheris.compliance.tenant.backend.shared.util.CryptoUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Pageable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component @Slf4j
public class PlatformApiClient {

    private static final long DETAIL_CACHE_TTL_MS = 300_000; // 5 minutes

    private final RestTemplate rest;
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final TenantProfileRepository profiles;
    private final CryptoUtil crypto;
    private volatile String cachedApiKey;
    private final ConcurrentHashMap<Long, CacheEntry<PlatformInstrumentDetail>> detailCache = new ConcurrentHashMap<>();

    private record CacheEntry<T>(T value, long timestamp) {}

    public PlatformApiClient(
            @Value("${atheris.platform.base-url:http://localhost:9090}") String baseUrl,
            TenantProfileRepository profiles,
            CryptoUtil crypto,
            RestTemplateBuilder builder) {
        this.baseUrl = baseUrl;
        this.profiles = profiles;
        this.crypto = crypto;
        this.rest = builder.build();
        this.mapper = new ObjectMapper();
    }

    /**
     * Self-provision a tenant on the platform from its license key. Returns the platform-assigned
     * tenant id (and webhook secret). This is how the tenant learns its own numeric id at the
     * very first interaction (license activation) instead of reading it from config.
     */
    public ProvisionTenantResponse provisionTenant(String licenseKey) {
        try {
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<ProvisionTenantResponse> resp = rest.exchange(
                baseUrl + "/api/v1/internal/tenants/provision",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("licenseKey", licenseKey), h),
                ProvisionTenantResponse.class);
            return resp.getBody();
        } catch (org.springframework.web.client.HttpStatusCodeException e) {
            log.error("Platform provision failed ({}): {}", e.getStatusCode(), e.getResponseBodyAsString());
        } catch (Exception e) {
            log.error("Failed to provision tenant on platform: {}", e.getMessage());
        }
        return null;
    }

    public void clearCache() {
        cachedApiKey = null;
        detailCache.clear();
        log.info("PlatformApiClient cache cleared (apiKey + detailCache)");
    }

    public void invalidateApiKeyCache() {
        cachedApiKey = null;
    }

    private HttpHeaders headers() {
        HttpHeaders h = new HttpHeaders();
        if (cachedApiKey == null) {
            Optional<TenantProfile> opt = profiles.findAll().stream().findFirst();
            if (opt.isPresent() && opt.get().getEncryptedApiKey() != null) {
                try {
                    cachedApiKey = crypto.decrypt(opt.get().getEncryptedApiKey());
                } catch (Exception e) {
                    log.warn("Failed to decrypt API key: {}", e.getMessage());
                }
            }
        }
        if (cachedApiKey != null) {
            h.set("X-Api-Key", cachedApiKey);
        } else {
            log.warn("No API key available for platform calls");
        }
        return h;
    }

    public void onboardTenant(Map<String, Object> tenantData) {
        try {
            HttpHeaders h = headers();
            h.setContentType(MediaType.APPLICATION_JSON);
            rest.postForEntity(
                baseUrl + "/api/v1/internal/tenants/onboard",
                new HttpEntity<>(tenantData, h), Map.class);
        } catch (Exception e) {
            log.error("Failed to onboard tenant on platform: {}", e.getMessage());
        }
    }

    public IngestResponseDto ingestDocument(MultipartFile file, Long tenantRegulatorId,
                                             Long tenantId, Integer platformRegulatorId,
                                             String title, String dateIssued) {
        try {
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new ByteArrayResource(file.getBytes()) {
                @Override public String getFilename() { return file.getOriginalFilename(); }
            });
            if (platformRegulatorId != null)
                body.add("regulatorId", String.valueOf(platformRegulatorId));
            if (tenantId != null)
                body.add("tenantId", String.valueOf(tenantId));
            if (title != null) body.add("title", title);

            HttpHeaders h = headers();
            h.setContentType(MediaType.MULTIPART_FORM_DATA);

            log.debug("Ingest POST to {} with {} parts (API key set: {})",
                baseUrl + "/api/v1/internal/uploads", body.size(), h.containsKey("X-Api-Key"));

            ResponseEntity<Map> resp = rest.exchange(
                baseUrl + "/api/v1/internal/uploads",
                HttpMethod.POST, new HttpEntity<>(body, h), Map.class);

            Map<String, Object> map = resp.getBody();
            if (map == null) return IngestResponseDto.builder().error("Empty response from platform").build();

            String err = (String) map.get("errorMessage");
            if (err != null && !err.isBlank()) {
                return IngestResponseDto.builder().error(err).build();
            }
            Number idNum = (Number) map.get("id");
            Number instNum = (Number) map.get("instrumentId");
            return IngestResponseDto.builder()
                .uploadId(idNum != null ? idNum.longValue() : null)
                .instrumentId(instNum != null ? instNum.longValue() : null)
                .status((String) map.get("status"))
                .build();
        } catch (org.springframework.web.client.HttpStatusCodeException e) {
            String respBody = e.getResponseBodyAsString();
            log.error("Platform ingest HTTP {} {}: responseHeaders={}, body='{}'",
                e.getStatusCode(), e.getStatusText(), e.getResponseHeaders(), respBody);
            return IngestResponseDto.builder().error(respBody != null && !respBody.isEmpty() ? respBody : e.getStatusText()).build();
        } catch (Exception e) {
            log.error("Failed to call platform ingest: {}", e.getMessage(), e);
            return IngestResponseDto.builder().error(e.getMessage()).build();
        }
    }

    public IngestResponseDto getUploadStatus(Long uploadRecordId) {
        try {
            HttpHeaders h = headers();
            ResponseEntity<Map> resp = rest.exchange(
                baseUrl + "/api/v1/internal/uploads/record/" + uploadRecordId,
                HttpMethod.GET, new HttpEntity<>(h), Map.class);
            Map<String, Object> map = resp.getBody();
            if (map == null) return IngestResponseDto.builder().error("Empty response").build();

            String err = (String) map.get("errorMessage");
            if (err != null && !err.isBlank()) {
                return IngestResponseDto.builder().error(err).build();
            }
            Number idNum = (Number) map.get("id");
            Number instNum = (Number) map.get("instrumentId");
            return IngestResponseDto.builder()
                .uploadId(idNum != null ? idNum.longValue() : null)
                .instrumentId(instNum != null ? instNum.longValue() : null)
                .status((String) map.get("status"))
                .build();
        } catch (Exception e) {
            log.error("Failed to fetch upload status: {}", e.getMessage());
            return IngestResponseDto.builder().error(e.getMessage()).build();
        }
    }

    public PlatformInstrumentDetail getInstrumentDetail(Long instrumentId) {
        try {
            HttpHeaders h = headers();
            ResponseEntity<PlatformInstrumentDetail> resp = rest.exchange(
                baseUrl + "/api/v1/internal/instruments/" + instrumentId + "/detail",
                HttpMethod.GET, new HttpEntity<>(h), PlatformInstrumentDetail.class);
            return resp.getBody();
        } catch (Exception e) {
            log.error("Failed to fetch instrument detail: {}", e.getMessage());
            return null;
        }
    }

    public Map<Long, PlatformInstrumentDetail> getInstrumentDetailsBulk(List<Long> instrumentIds) {
        if (instrumentIds == null || instrumentIds.isEmpty()) return Map.of();

        long now = System.currentTimeMillis();
        List<Long> uncached = new java.util.ArrayList<>();
        Map<Long, PlatformInstrumentDetail> result = new ConcurrentHashMap<>();
        for (Long id : instrumentIds) {
            CacheEntry<PlatformInstrumentDetail> entry = detailCache.get(id);
            if (entry != null && (now - entry.timestamp()) < DETAIL_CACHE_TTL_MS) {
                result.put(id, entry.value());
            } else {
                uncached.add(id);
            }
        }

        if (!uncached.isEmpty()) {
            try {
                HttpHeaders h = headers();
                h.setContentType(MediaType.APPLICATION_JSON);
                ResponseEntity<Map<Long, PlatformInstrumentDetail>> resp = rest.exchange(
                    baseUrl + "/api/v1/internal/instruments/batch",
                    HttpMethod.POST,
                    new HttpEntity<>(uncached, h),
                    new ParameterizedTypeReference<Map<Long, PlatformInstrumentDetail>>() {});
                Map<Long, PlatformInstrumentDetail> fetched = resp.getBody();
                if (fetched != null) {
                    result.putAll(fetched);
                    fetched.forEach((id, d) -> detailCache.put(id, new CacheEntry<>(d, now)));
                }
            } catch (Exception e) {
                log.error("Batch instrument detail failed, falling back to individual: {}", e.getMessage());
                for (Long id : uncached) {
                    PlatformInstrumentDetail d = getInstrumentDetailSingle(id);
                    if (d != null) {
                        result.put(id, d);
                        detailCache.put(id, new CacheEntry<>(d, now));
                    }
                }
            }
        }
        return result;
    }

    private PlatformInstrumentDetail getInstrumentDetailSingle(Long instrumentId) {
        try {
            HttpHeaders h = headers();
            ResponseEntity<PlatformInstrumentDetail> resp = rest.exchange(
                baseUrl + "/api/v1/internal/instruments/" + instrumentId + "/detail",
                HttpMethod.GET, new HttpEntity<>(h), PlatformInstrumentDetail.class);
            return resp.getBody();
        } catch (Exception e) {
            log.error("Failed to fetch instrument detail: {}", e.getMessage());
            return null;
        }
    }

    public byte[] getInstrumentPdf(Long instrumentId) {
        try {
            HttpHeaders h = headers();
            ResponseEntity<byte[]> resp = rest.exchange(
                baseUrl + "/api/v1/internal/instruments/" + instrumentId + "/pdf",
                HttpMethod.GET, new HttpEntity<>(h), byte[].class);
            return resp.getBody();
        } catch (Exception e) {
            log.error("Failed to fetch instrument PDF: {}", e.getMessage());
            return null;
        }
    }

    public List<RegulatorSummary> fetchRegulators() {
        try {
            HttpHeaders h = headers();
            ResponseEntity<List<RegulatorSummary>> resp = rest.exchange(
                baseUrl + "/api/v1/internal/regulators",
                HttpMethod.GET, new HttpEntity<>(h),
                new ParameterizedTypeReference<List<RegulatorSummary>>() {});
            return resp.getBody() != null ? resp.getBody() : List.of();
        } catch (Exception e) {
            log.error("Failed to fetch regulators from platform: {}", e.getMessage());
            return List.of();
        }
    }

    public PagedResponse<PlatformInstrumentSummary> searchInstruments(String q, List<Integer> regulatorIds, Pageable pageable) {
        try {
            StringBuilder url = new StringBuilder(baseUrl + "/api/v1/internal/instruments/search")
                .append("?q=").append(java.net.URLEncoder.encode(q != null ? q : "", "UTF-8"))
                .append("&page=").append(pageable.getPageNumber())
                .append("&size=").append(pageable.getPageSize());
            if (regulatorIds != null) {
                for (Integer id : regulatorIds) {
                    url.append("&regulatorIds=").append(id);
                }
            }
            HttpHeaders h = headers();
            ResponseEntity<PagedResponse<PlatformInstrumentSummary>> resp = rest.exchange(
                url.toString(), HttpMethod.GET, new HttpEntity<>(h),
                new ParameterizedTypeReference<PagedResponse<PlatformInstrumentSummary>>() {});
            return resp.getBody() != null ? resp.getBody() : new PagedResponse<>(List.of(), 0, 0, pageable.getPageSize(), pageable.getPageNumber());
        } catch (Exception e) {
            log.error("Failed to search instruments: {}", e.getMessage());
            return new PagedResponse<>(List.of(), 0, 0, pageable.getPageSize(), pageable.getPageNumber());
        }
    }

    public List<PlatformInstrumentSummary> findRecentInstruments(Long tenantId, List<Integer> regulatorIds,
                                                                   String licenceType, LocalDate since) {
        try {
            List<PlatformInstrumentSummary> all = new ArrayList<>();
            int page = 0;
            int size = 50;

            while (true) {
                StringBuilder url = new StringBuilder(baseUrl + "/api/v1/internal/instruments/recent")
                    .append("?tenantId=").append(tenantId)
                    .append("&licenceType=").append(licenceType)
                    .append("&page=").append(page)
                    .append("&size=").append(size);
                if (since != null) url.append("&since=").append(since.toString());
                for (Integer id : regulatorIds) {
                    url.append("&regulatorIds=").append(id);
                }

                HttpHeaders h = headers();
                ResponseEntity<PagedResponse<PlatformInstrumentSummary>> resp = rest.exchange(
                    url.toString(), HttpMethod.GET, new HttpEntity<>(h),
                    new ParameterizedTypeReference<PagedResponse<PlatformInstrumentSummary>>() {});

                if (resp.getBody() == null || resp.getBody().getContent() == null || resp.getBody().getContent().isEmpty()) {
                    break;
                }

                all.addAll(resp.getBody().getContent());

                if (resp.getBody().getContent().size() < size) {
                    break;
                }
                page++;
            }

            return all;
        } catch (Exception e) {
            log.error("Failed to fetch recent instruments: {}", e.getMessage(), e);
            // Return null to signal error vs legitimate empty result - caller must NOT advance watermark on error
            return null;
        }
    }

    public List<PlatformRegulationSeed> fetchRegulationSeeds(List<Integer> regulatorIds) {
        if (regulatorIds == null || regulatorIds.isEmpty()) {
            log.info("[SeedDebug] fetchRegulationSeeds called with empty regulatorIds");
            return List.of();
        }
        try {
            StringBuilder url = new StringBuilder(baseUrl + "/api/v1/internal/acts/seed");
            boolean first = true;
            for (Integer id : regulatorIds) {
                url.append(first ? "?" : "&").append("regulatorIds=").append(id);
                first = false;
            }
            HttpHeaders h = headers();
            log.info("[SeedDebug] fetchRegulationSeeds GET {} (apiKeyPresent={})", url, h.containsKey("X-Api-Key"));
            ResponseEntity<List<PlatformRegulationSeed>> resp = rest.exchange(
                url.toString(), HttpMethod.GET, new HttpEntity<>(h),
                new ParameterizedTypeReference<List<PlatformRegulationSeed>>() {});
            log.info("[SeedDebug] fetchRegulationSeeds status={} bodySize={}", resp.getStatusCode(), resp.getBody() != null ? resp.getBody().size() : -1);
            return resp.getBody() != null ? resp.getBody() : List.of();
        } catch (Exception e) {
            log.error("[SeedDebug] fetchRegulationSeeds FAILED: {}", e.getMessage(), e);
            return List.of();
        }
    }

    /**
     * Runbook template summaries published by the platform. Returns {@code null} when the platform
     * cannot be reached, so callers can tell "unavailable" from "no templates".
     */
    public List<Map<String, Object>> fetchRunbookTemplates() {
        try {
            ResponseEntity<List<Map<String, Object>>> resp = rest.exchange(
                baseUrl + "/api/v1/internal/runbook-templates", HttpMethod.GET, new HttpEntity<>(headers()),
                new ParameterizedTypeReference<List<Map<String, Object>>>() {});
            return resp.getBody() != null ? resp.getBody() : List.of();
        } catch (Exception e) {
            log.error("Failed to fetch runbook templates from platform: {}", e.getMessage());
            return null;
        }
    }

    /** One runbook template including its portable {@code content}; {@code null} if missing or unreachable. */
    public Map<String, Object> fetchRunbookTemplate(String code) {
        try {
            ResponseEntity<Map<String, Object>> resp = rest.exchange(
                baseUrl + "/api/v1/internal/runbook-templates/" + java.net.URLEncoder.encode(code, "UTF-8"),
                HttpMethod.GET, new HttpEntity<>(headers()), new ParameterizedTypeReference<Map<String, Object>>() {});
            return resp.getBody();
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            return null;
        } catch (Exception e) {
            log.error("Failed to fetch runbook template {} from platform: {}", code, e.getMessage());
            return null;
        }
    }

    /** The sanctions datasets the platform distributes. {@code null} when the platform is unreachable. */
    public List<Map<String, Object>> fetchSanctionsDatasets() {
        try {
            ResponseEntity<List<Map<String, Object>>> resp = rest.exchange(
                baseUrl + "/api/v1/internal/sanctions/datasets", HttpMethod.GET, new HttpEntity<>(headers()),
                new ParameterizedTypeReference<List<Map<String, Object>>>() {});
            return resp.getBody() != null ? resp.getBody() : List.of();
        } catch (Exception e) {
            log.error("Failed to fetch sanctions datasets from platform: {}", e.getMessage());
            return null;
        }
    }

    /** Changes to a sanctions dataset since a known version. {@code null} when the platform is unreachable. */
    public PlatformSanctionsSync fetchSanctionsSync(String datasetCode, String sinceVersion) {
        try {
            String url = baseUrl + "/api/v1/internal/sanctions/" + java.net.URLEncoder.encode(datasetCode, "UTF-8") + "/sync";
            if (sinceVersion != null && !sinceVersion.isBlank()) {
                url += "?since=" + java.net.URLEncoder.encode(sinceVersion, "UTF-8");
            }
            return rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers()),
                PlatformSanctionsSync.class).getBody();
        } catch (Exception e) {
            log.error("Failed to fetch sanctions sync for {}: {}", datasetCode, e.getMessage());
            return null;
        }
    }

    /** A page of sanctions entries for a dataset (full pull). {@code null} when the platform is unreachable. */
    public Map<String, Object> fetchSanctionsEntries(String datasetCode, int page, int size) {
        try {
            String url = baseUrl + "/api/v1/internal/sanctions/" + java.net.URLEncoder.encode(datasetCode, "UTF-8")
                + "/entries?page=" + page + "&size=" + size;
            return rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers()),
                new ParameterizedTypeReference<Map<String, Object>>() {}).getBody();
        } catch (Exception e) {
            log.error("Failed to fetch sanctions entries for {}: {}", datasetCode, e.getMessage());
            return null;
        }
    }
}
