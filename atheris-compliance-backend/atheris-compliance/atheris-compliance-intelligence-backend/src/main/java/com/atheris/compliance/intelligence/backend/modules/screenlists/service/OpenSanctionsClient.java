package com.atheris.compliance.intelligence.backend.modules.screenlists.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
public class OpenSanctionsClient {

    private final HttpClient http = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(30))
        .build();

    private final String baseUrl;
    private final String token;

    public OpenSanctionsClient(
            @Value("${atheris.sanctions.base-url:https://data.opensanctions.org}") String baseUrl,
            @Value("${atheris.sanctions.token:}") String token) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.token = token == null ? "" : token.trim();
    }

    public boolean hasToken() {
        return !token.isBlank();
    }

    public String indexJson(String dataset) {
        return get(baseUrl + "/datasets/latest/" + dataset + "/index.json");
    }

    public List<String> deltaIndex(String deltaUrl) {
        String json = get(deltaUrl);
        List<String> versions = new ArrayList<>();
        int i = 0;
        while ((i = json.indexOf("\"versions\"", i)) >= 0) break;
        int start = json.indexOf('{', i);
        int end = json.lastIndexOf('}');
        String body = start >= 0 && end > start ? json.substring(start + 1, end) : json;
        for (String part : body.split(",")) {
            int k = part.indexOf(':');
            if (k < 0) continue;
            String key = part.substring(0, k).trim().replace("\"", "");
            if (!key.isBlank() && (key.matches("\\d{14}-[a-z0-9]{3}") || key.matches("[0-9]+"))) {
                versions.add(key);
            }
        }
        return versions;
    }

    public String deltaFile(String dataset, String version) {
        return get(baseUrl + "/artifacts/" + dataset + "/" + version + "/entities.delta.json");
    }

    public String entitiesFile(String dataset, String version) {
        return get(baseUrl + "/artifacts/" + dataset + "/" + version + "/entities.ftm.json");
    }

    private String get(String url) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(120))
                .header("User-Agent", "Atheris-SanctionsSync/1.0 (compliance@atheris.com)")
                .GET();
            if (hasToken() && url.contains("delivery.opensanctions.com")) {
                b.header("Authorization", "Token " + token);
            }
            HttpResponse<String> res = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                throw new IllegalStateException("OpenSanctions GET " + url + " -> HTTP " + res.statusCode());
            }
            return res.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted fetching " + url, e);
        } catch (Exception e) {
            throw new IllegalStateException("Failed fetching " + url + ": " + e.getMessage(), e);
        }
    }
}
