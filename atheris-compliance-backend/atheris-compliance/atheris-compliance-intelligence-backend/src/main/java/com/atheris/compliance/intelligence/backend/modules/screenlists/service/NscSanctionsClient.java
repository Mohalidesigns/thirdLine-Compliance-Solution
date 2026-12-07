package com.atheris.compliance.intelligence.backend.modules.screenlists.service;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.NormalizedEntry;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class NscSanctionsClient {

    private static final String UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
        + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Safari/537.36";

    private final String baseUrl;
    private final boolean enabled;
    private final HttpClient http;

    public NscSanctionsClient(
            @Value("${atheris.sanctions.nsc.base-url:https://nigsac.gov.ng}") String baseUrl,
            @Value("${atheris.sanctions.nsc.enabled:true}") boolean enabled) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.enabled = enabled;
        this.http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .proxy(proxySelector())
            .build();
    }

    public boolean isEnabled() {
        return enabled;
    }

    private ProxySelector proxySelector() {
        String proxy = firstNonBlank(System.getenv("HTTPS_PROXY"), System.getenv("https_proxy"),
            System.getenv("HTTP_PROXY"), System.getenv("http_proxy"));
        if (proxy == null) return ProxySelector.getDefault();
        try {
            URI u = URI.create(proxy.contains("://") ? proxy : "http://" + proxy);
            Integer port = u.getPort() > 0 ? u.getPort() : 8080;
            log.info("[Sanctions] NSC scrapes via proxy {}:{}", u.getHost(), port);
            return ProxySelector.of(new InetSocketAddress(u.getHost(), port));
        } catch (Exception e) {
            log.warn("[Sanctions] invalid proxy '{}': {}", proxy, e.getMessage());
            return ProxySelector.getDefault();
        }
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return null;
    }

    public List<NormalizedEntry> fetchAll() {
        String listing = get(baseUrl + "/IndSancList");
        Document doc = Jsoup.parse(listing);
        List<NormalizedEntry> out = new ArrayList<>();
        for (Element link : doc.select("a[href*=/IndSancDetails?id=]")) {
            String id = idOf(link.attr("href"));
            if (id == null) continue;
            String rowText = rowTextOf(link);
            out.add(parseIndividual(Jsoup.parse(get(baseUrl + "/IndSancDetails?id=" + id)), id, rowText));
        }
        for (Element link : doc.select("a[href*=/EntSancDetails?id=]")) {
            String id = idOf(link.attr("href"));
            if (id == null) continue;
            String rowText = rowTextOf(link);
            out.add(parseEntity(Jsoup.parse(get(baseUrl + "/EntSancDetails?id=" + id)), id, rowText));
        }
        return out;
    }

    private String idOf(String href) {
        Matcher m = Pattern.compile("id=(\\d+)").matcher(href);
        return m.find() ? m.group(1) : null;
    }

    private String rowTextOf(Element link) {
        Element tr = link.closest("tr");
        return tr == null ? null : tr.text();
    }

    private Map<String, String> fields(Document doc) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Element dt : doc.select("dt")) {
            String key = dt.text().trim();
            if (key.isEmpty()) continue;
            String value = null;
            Element dd = dt.nextElementSibling();
            if (dd != null && "dd".equalsIgnoreCase(dd.tagName())) {
                value = dd.text().trim();
            }
            out.putIfAbsent(key, value == null || value.isBlank() ? null : value);
        }
        return out;
    }

    private NormalizedEntry parseIndividual(Document doc, String detailId, String rowText) {
        Map<String, String> f = fields(doc);
        String firstName = value(f, "First Name");
        String middleName = value(f, "MiddleName");
        String surname = value(f, "Surname");
        String fullName = join(firstName, middleName, surname);
        return NormalizedEntry.builder()
            .externalId("nigsac-ind-" + detailId)
            .schemaType("Person")
            .caption(fullName)
            .name(fullName)
            .firstName(firstName).middleName(middleName).lastName(surname)
            .referenceNo(reference(value(f, "Reference Number"), rowText, firstName, surname))
            .reason(value(f, "Reason for Designation"))
            .comments(value(f, "Comments"))
            .pressRelease(value(f, "Press Release"))
            .narrativeSummary(value(f, "Narrative Summary"))
            .birthCountry(value(f, "Birth Country"))
            .birthCity(value(f, "Birth City"))
            .listingDate(date(value(f, "Record Date")))
            .sanctionDate(date(value(f, "Sanction Date")))
            .birthDates(single(isoDate(value(f, "Date of Birth"))))
            .birthPlaces(single(value(f, "Birth City")))
            .addresses(single(value(f, "Address")))
            .phoneNumbers(split(value(f, "Phone Number")))
            .nationality(single(value(f, "Nationality")))
            .countries(single(value(f, "Birth Country")))
            .aliases(split(value(f, "Aliases")))
            .topics(List.of("sanction"))
            .authority("Nigeria Sanctions Committee")
            .build();
    }

    private NormalizedEntry parseEntity(Document doc, String detailId, String rowText) {
        Map<String, String> f = fields(doc);
        String entityName = value(f, "Entity Name");
        return NormalizedEntry.builder()
            .externalId("nigsac-ent-" + detailId)
            .schemaType("LegalEntity")
            .caption(entityName)
            .name(entityName)
            .referenceNo(reference(value(f, "Referance Number"), rowText, entityName, null))
            .registrationNumber(value(f, "Incorporation Number"))
            .incorporationDate(date(value(f, "Incorporation Date")))
            .reason(value(f, "Reason for Designation"))
            .comments(value(f, "Comments"))
            .pressRelease(value(f, "Press Release"))
            .narrativeSummary(value(f, "Narrative Summary"))
            .listingDate(date(value(f, "Record Date")))
            .sanctionDate(date(value(f, "Sanction Date")))
            .addresses(single(value(f, "Address")))
            .phoneNumbers(split(value(f, "Phone Numbers")))
            .aliases(split(value(f, "Aliases")))
            .topics(List.of("sanction"))
            .authority("Nigeria Sanctions Committee")
            .build();
    }

    private String reference(String fromDetail, String rowText, String part1, String part2) {
        if (fromDetail != null) return fromDetail;
        if (rowText != null) {
            Matcher m = Pattern.compile("(NL[A-Za-z]{2,5}[a-z]?\\.?\\d*|NSC/\\S+)").matcher(rowText);
            if (m.find()) return m.group(1).trim();
        }
        return null;
    }

    private String value(Map<String, String> f, String key) {
        String v = f.get(key);
        if (v == null) return null;
        v = v.replaceFirst("^[-–—\\s]+", "").trim();
        return v.isEmpty() ? null : v;
    }

    private String get(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(90))
                .header("User-Agent", UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .GET()
                .build();
            HttpResponse<String> res = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                throw new IllegalStateException("NSC GET " + url + " -> HTTP " + res.statusCode());
            }
            return res.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted fetching " + url, e);
        } catch (Exception e) {
            throw new IllegalStateException("Failed fetching " + url + ": " + e.getMessage(), e);
        }
    }

    private String join(String... parts) {
        Set<String> out = new LinkedHashSet<>();
        for (String p : parts) {
            if (p != null && !p.isBlank()) out.add(p.trim());
        }
        return out.isEmpty() ? null : String.join(" ", out);
    }

    private Instant date(String text) {
        if (text == null) return null;
        Matcher m = Pattern.compile("(\\d{1,2})/\\s*(\\d{1,2})\\s+([A-Za-z]{3})/\\s*(\\d{4})").matcher(text);
        try {
            if (m.find()) {
                int day = Integer.parseInt(m.group(1));
                int month = monthOf(m.group(3));
                int year = Integer.parseInt(m.group(4));
                if (month > 0) return LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant();
            }
            Matcher d = Pattern.compile("(\\d{1,2})/(\\d{1,2})/(\\d{4})").matcher(text);
            if (d.find()) {
                return LocalDate.of(Integer.parseInt(d.group(3)), Integer.parseInt(d.group(2)),
                    Integer.parseInt(d.group(1))).atStartOfDay(ZoneOffset.UTC).toInstant();
            }
            Matcher iso = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})").matcher(text);
            if (iso.find()) {
                return LocalDate.parse(iso.group(0)).atStartOfDay(ZoneOffset.UTC).toInstant();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private int monthOf(String mon) {
        if (mon == null) return 0;
        switch (mon.substring(0, 3).toLowerCase()) {
            case "jan": return 1;
            case "feb": return 2;
            case "mar": return 3;
            case "apr": return 4;
            case "may": return 5;
            case "jun": return 6;
            case "jul": return 7;
            case "aug": return 8;
            case "sep": return 9;
            case "oct": return 10;
            case "nov": return 11;
            case "dec": return 12;
            default: return 0;
        }
    }

    private List<String> single(String v) {
        return v == null ? List.of() : List.of(v);
    }

    private String isoDate(String text) {
        Instant d = date(text);
        return d == null ? null : LocalDate.ofInstant(d, ZoneOffset.UTC).toString();
    }

    private List<String> split(String v) {
        if (v == null) return List.of();
        List<String> out = new ArrayList<>();
        for (String part : v.split("\\s*,\\s*|\\s+&\\s+|\\s+and\\s+")) {
            if (!part.isBlank()) out.add(part.trim());
        }
        return out;
    }
}
