package com.aibook.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiModelManagementService {
    public record Model(String id, String name, String purpose, String ollamaName, boolean supportsMetadata) {}

    public record Download(String modelId, String state, String message, long completed, long total) {}

    private static final List<Model> CATALOG = List.of(
            new Model("qwen", "Huihui Qwen3 4B Abliterated", "元信息整理",
                    "hf.co/mradermacher/Huihui-Qwen3-4B-Instruct-2507-abliterated-GGUF:Q4_K_M", true),
            new Model("gemma", "Huihui Gemma 3 4B IT Abliterated", "元信息整理",
                    "hf.co/hikeri/gemma-3-4b-it-abliterated-Q4_K_M-GGUF:Q4_K_M", true),
            new Model("embedding", "Qwen3 Embedding 0.6B", "语义搜索",
                    "qwen3-embedding:0.6b", false));

    private final ObjectMapper mapper;
    private final BookMetadataAiService metadataAi;
    private final String baseUrl;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ExecutorService downloads = Executors.newSingleThreadExecutor();
    private volatile Download current;

    public AiModelManagementService(
            ObjectMapper mapper,
            BookMetadataAiService metadataAi,
            @Value("${aibook.metadata-ai.base-url:}") String baseUrl) {
        this.mapper = mapper;
        this.metadataAi = metadataAi;
        this.baseUrl = baseUrl.strip().replaceFirst("/+$", "");
    }

    public record Overview(boolean configured, boolean reachable, List<Model> catalog,
                           List<String> installed, Download download, String defaultMetadataModel) {}

    public Overview overview() {
        String defaultModel = metadataAi.defaultModel();
        if (baseUrl.isBlank()) {
            return new Overview(false, false, CATALOG, List.of(), current, defaultModel);
        }
        try {
            var request = HttpRequest.newBuilder(uri("/api/tags"))
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return new Overview(true, false, CATALOG, List.of(), current, defaultModel);
            }
            return new Overview(true, true, CATALOG, installedNames(mapper.readTree(response.body())), current, defaultModel);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Overview(true, false, CATALOG, List.of(), current, defaultModel);
        } catch (Exception ex) {
            return new Overview(true, false, CATALOG, List.of(), current, defaultModel);
        }
    }

    private List<String> installedNames(JsonNode payload) {
        var names = new java.util.ArrayList<String>();
        for (JsonNode model : payload.path("models")) {
            if (model.path("name").isTextual()) {
                names.add(model.path("name").asText());
            }
        }
        return List.copyOf(names);
    }

    public synchronized Download start(String id) {
        if (baseUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "尚未配置 Ollama 服务地址");
        }
        Model model = catalogModel(id);
        if (current != null && current.state().equals("running")) {
            if (current.modelId().equals(id)) {
                return current;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "已有模型正在下载");
        }
        Download queued = new Download(id, "running", "等待下载", 0, 0);
        current = queued;
        downloads.submit(() -> pull(model));
        return queued;
    }

    public String activateMetadataModel(String id) {
        Model model = catalogModel(id);
        if (!model.supportsMetadata()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该模型不支持元信息整理");
        }
        Overview state = overview();
        if (!state.reachable()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法连接 Ollama");
        }
        String installedName = state.installed().stream()
                .filter(name -> name.equalsIgnoreCase(model.ollamaName()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "请先下载该模型"));
        metadataAi.testAndSetDefault(installedName);
        return installedName;
    }

    private static Model catalogModel(String id) {
        return CATALOG.stream().filter(candidate -> candidate.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "未找到预置模型"));
    }

    private void pull(Model model) {
        try {
            String body = mapper.writeValueAsString(Map.of("model", model.ollamaName(), "stream", true));
            var request = HttpRequest.newBuilder(uri("/api/pull"))
                    .timeout(Duration.ofHours(4))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                if (response.statusCode() != 200) {
                    fail(model, "Ollama 拒绝了下载请求");
                    return;
                }
                for (String line; (line = reader.readLine()) != null; ) {
                    JsonNode event = mapper.readTree(line);
                    if (event.hasNonNull("error")) {
                        fail(model, "模型下载失败，请检查 Ollama 下载日志和代理设置");
                        return;
                    }
                    String status = event.path("status").asText();
                    if ("success".equals(status)) {
                        current = new Download(model.id(), "completed", "下载完成", 0, 0);
                        return;
                    }
                    current = new Download(model.id(), "running", progressMessage(status),
                            event.path("completed").asLong(), event.path("total").asLong());
                }
                fail(model, "下载连接已中断，可再次尝试");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            fail(model, "下载任务已中断");
        } catch (Exception ex) {
            fail(model, "无法下载模型，请检查 Ollama 的服务状态、网络和磁盘空间");
        }
    }

    private static String progressMessage(String status) {
        if (status.startsWith("pulling ") && !status.equals("pulling manifest")) {
            return "正在下载模型文件";
        }
        return switch (status) {
            case "pulling manifest" -> "正在读取模型清单";
            case "verifying sha256 digest" -> "正在校验文件";
            case "writing manifest" -> "正在保存模型";
            default -> "正在处理下载";
        };
    }

    private void fail(Model model, String message) {
        current = new Download(model.id(), "failed", message, 0, 0);
    }

    private URI uri(String path) {
        return URI.create(baseUrl + path);
    }

    @PreDestroy
    void close() {
        downloads.shutdownNow();
    }
}
