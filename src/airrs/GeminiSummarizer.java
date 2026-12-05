package airrs;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Optional advisory summarizer backed by the Gemini REST API,
 * always falling back to TemplateSummarizer when GEMINI_API_KEY is unset or unavailable.
 */
public class GeminiSummarizer implements Summarizer {
    private final TemplateSummarizer fallback = new TemplateSummarizer();
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    @Override
    public AirrsModels.SummaryResult summarize(AirrsModels.ClusterSummaryInput cluster) {
        String apiKey = System.getenv("GEMINI_API_KEY");
        if (apiKey == null || apiKey.isBlank() || "MY_GEMINI_API_KEY".equals(apiKey)) {
            return fallback.summarize(cluster);
        }

        String model = System.getenv("GEMINI_MODEL");
        if (model == null || model.isBlank()) {
            model = "gemini-3.5-flash-lite";
        }

        try {
            List<String> recentTitles = cluster.titles.size() > 5
                ? cluster.titles.subList(0, 5)
                : cluster.titles;

            String prompt = String.join("\n",
                "Write a concise, objective 2-sentence plain-language safety advisory summary for campus/barangay authorities.",
                "Do not invent facts or assign blame. Keep it supportive, clear, and actionable.",
                "Location: " + cluster.location,
                "Category: " + cluster.category,
                "Count in last " + cluster.windowDays + " days: " + cluster.reportCount,
                "Highest Threat Level: " + cluster.highestThreatLevel.getValue(),
                "Recent report titles: " + String.join("; ", recentTitles)
            );

            Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                    Map.of(
                        "parts", List.of(
                            Map.of("text", prompt)
                        )
                    )
                )
            );

            String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + URLEncoder.encode(model, StandardCharsets.UTF_8)
                + ":generateContent";

            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey.trim())
                .header("User-Agent", "airrs-java-webapp")
                .POST(HttpRequest.BodyPublishers.ofString(JsonUtil.stringify(requestBody), StandardCharsets.UTF_8))
                .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                System.out.println("Gemini HTTP " + resp.statusCode() + ": " + resp.body());
                return fallback.summarize(cluster);
            }

            Map<String, Object> json = JsonUtil.parseObject(resp.body());
            List<Object> candidates = JsonUtil.asList(json.get("candidates"));
            if (candidates.isEmpty()) {
                return fallback.summarize(cluster);
            }
            Map<String, Object> firstCandidate = JsonUtil.asMap(candidates.get(0));
            if (firstCandidate == null) {
                return fallback.summarize(cluster);
            }
            Map<String, Object> content = JsonUtil.asMap(firstCandidate.get("content"));
            if (content == null) {
                return fallback.summarize(cluster);
            }
            List<Object> parts = JsonUtil.asList(content.get("parts"));
            if (parts.isEmpty()) {
                return fallback.summarize(cluster);
            }
            Map<String, Object> firstPart = JsonUtil.asMap(parts.get(0));
            String text = firstPart == null ? null : JsonUtil.asString(firstPart.get("text"));
            if (text == null || text.isBlank()) {
                return fallback.summarize(cluster);
            }

            return new AirrsModels.SummaryResult(text.trim(), "gemini");
        } catch (Exception e) {
            System.out.println("Gemini failed: " + e.getClass().getSimpleName());
            return fallback.summarize(cluster);
        }
    }
}
