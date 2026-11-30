package com.aibook.service;

import com.aibook.model.entity.SystemConfig;
import com.aibook.repository.SystemConfigRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class AiModelManagementService {
    public record Model(String id, String name, String purpose, String ollamaName, boolean supportsMetadata) {}

    public record Download(String modelId, String state, String message, long completed, long total,
                           Instant startedAt, Instant finishedAt) {
        Download withStatus(String state, String message, Instant finishedAt) {
            return new Download(modelId, state, message, completed, total, startedAt, finishedAt);
        }
    }

    record DownloadJournal(Download current, List<Download> previous) {}

    private static final int HISTORY_LIMIT = 20;

    static final String DOWNLOAD_STATE_KEY = "ai.models.last-download";
    private static final long PROGRESS_INTERVAL_NANOS = Duration.ofSeconds(5).toNanos();

    private static final List<Model> CATALOG = List.of(
            new Model("qwen", "Huihui Qwen3 4B Abliterated", "元信息整理",
                    "hf.co/mradermacher/Huihui-Qwen3-4B-Instruct-2507-abliterated-GGUF:Q4_K_M", true),
            new Model("gemma", "Huihui Gemma 3 4B IT Abliterated", "元信息整理",
                    "hf.co/hikeri/gemma-3-4b-it-abliterated-Q4_K_M-GGUF:Q4_K_M", true),
            new Model("embedding", "Qwen3 Embedding 0.6B", "语义搜索",
                    "qwen3-embedding:0.6b", false));

    private final ObjectMapper mapper;
    private final BookMetadataAiService metadataAi;
    private final SystemConfigRepository configs;
    private final String baseUrl;
    private final AiModelDownloadProxyService proxySettings;
    private final HttpClient client;
    private final ExecutorService downloads = Executors.newSingleThreadExecutor();
    private volatile DownloadJournal journal = new DownloadJournal(null, List.of());
    private ActiveDownload active;

    private static final class ActiveDownload {
        private Future<?> future;
        private InputStream stream;
    }

    @Autowired
    public AiModelManagementService(
            ObjectMapper mapper,
            BookMetadataAiService metadataAi,
            SystemConfigRepository configs,
            AiModelDownloadProxyService proxySettings,
            @Value("${aibook.metadata-ai.base-url:}") String baseUrl) {
        this(mapper, metadataAi, configs, proxySettings, baseUrl,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    AiModelManagementService(
            ObjectMapper mapper,
            BookMetadataAiService metadataAi,
            SystemConfigRepository configs,
            AiModelDownloadProxyService proxySettings,
            String baseUrl,
            HttpClient client) {
        this.client = client;
        this.mapper = mapper;
        this.metadataAi = metadataAi;
        this.configs = configs;
        this.proxySettings = proxySettings;
        this.baseUrl = baseUrl.strip().replaceFirst("/+$", "");
    }

    @PostConstruct
    void restoreDownload() {
        configs.findById(DOWNLOAD_STATE_KEY).map(SystemConfig::getConfigValue).ifPresent(value -> {
            try {
                JsonNode saved = mapper.readTree(value);
                journal = saved.has("previous")
                        ? mapper.treeToValue(saved, DownloadJournal.class)
                        : new DownloadJournal(mapper.treeToValue(saved, Download.class), List.of());
                Download restored = journal.current();
                if (restored != null && "running".equals(restored.state())) {
                    publish(restored.withStatus("interrupted",
                            "上次下载已中断，可重新请求 Ollama 下载", Instant.now()), true);
                }
            } catch (JsonProcessingException ex) {
                log.warn("Unable to read saved AI model download state");
            }
        });
    }

    private void saveDownload(DownloadJournal snapshot) {
        try {
            configs.save(SystemConfig.builder()
                    .configKey(DOWNLOAD_STATE_KEY)
                    .configValue(mapper.writeValueAsString(snapshot))
                    .description("AI 模型下载状态与历史")
                    .build());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to encode AI model download state", ex);
        }
    }

    private void publish(Download download, boolean persist) {
        var snapshot = new DownloadJournal(download, journal.previous());
        if (persist) {
            try {
                saveDownload(snapshot);
            } catch (RuntimeException ex) {
                log.warn("Unable to save AI model download state: {}", ex.getClass().getSimpleName());
            }
        }
        journal = snapshot;
    }

    public record Overview(boolean configured, boolean reachable, List<Model> catalog,
                           List<String> installed, Download download, String defaultMetadataModel,
                           List<Download> downloadHistory) {}

    public Overview overview() {
        String defaultModel = metadataAi.defaultModel();
        DownloadJournal snapshot = journal;
        if (baseUrl.isBlank()) {
            return new Overview(false, false, CATALOG, List.of(), snapshot.current(), defaultModel, history(snapshot));
        }
        try {
            var request = HttpRequest.newBuilder(uri("/api/tags"))
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return new Overview(true, false, CATALOG, List.of(), snapshot.current(), defaultModel, history(snapshot));
            }
            return new Overview(true, true, CATALOG, installedNames(mapper.readTree(response.body())), snapshot.current(), defaultModel, history(snapshot));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Overview(true, false, CATALOG, List.of(), snapshot.current(), defaultModel, history(snapshot));
        } catch (Exception ex) {
            return new Overview(true, false, CATALOG, List.of(), snapshot.current(), defaultModel, history(snapshot));
        }
    }

    private static List<Download> history(DownloadJournal snapshot) {
        var history = new ArrayList<Download>();
        if (snapshot.current() != null && !"running".equals(snapshot.current().state())) {
            history.add(snapshot.current());
        }
        history.addAll(snapshot.previous());
        return history.stream().limit(HISTORY_LIMIT).toList();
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
        Download current = journal.current();
        if (current != null && current.state().equals("running")) {
            if (current.modelId().equals(id)) {
                return current;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "已有模型正在下载");
        }
        HttpClient proxy = proxySettings.selectedClient();
        var queued = new Download(id, "running", "等待下载", 0, 0, Instant.now(), null);
        var snapshot = new DownloadJournal(queued, history(journal));
        saveDownload(snapshot);
        journal = snapshot;
        var run = new ActiveDownload();
        active = run;
        run.future = downloads.submit(() -> {
            if (proxy == null) {
                pull(model, run);
            } else {
                pullThroughProxy(model, run, proxy);
            }
        });
        return queued;
    }

    public Download cancel(String id) {
        ActiveDownload cancelled;
        Download result;
        synchronized (this) {
            Download current = journal.current();
            if (current == null || !current.modelId().equals(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "该模型没有正在下载的任务");
            }
            if ("cancelled".equals(current.state())) {
                return current;
            }
            if (active == null || !"running".equals(current.state())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "该模型下载已结束");
            }
            result = current.withStatus("cancelled", "已取消本次下载请求", Instant.now());
            var snapshot = new DownloadJournal(result, journal.previous());
            saveDownload(snapshot);
            cancelled = active;
            active = null;
            journal = snapshot;
        }
        cancelled.future.cancel(true);
        closeStream(cancelled.stream);
        return result;
    }

    private synchronized boolean attachStream(ActiveDownload run, InputStream stream) {
        if (active != run) {
            return false;
        }
        run.stream = stream;
        return true;
    }

    private synchronized boolean publishProgress(
            ActiveDownload run, String message, long completed, long total, boolean persist) {
        if (active != run) {
            return false;
        }
        Download current = journal.current();
        publish(new Download(current.modelId(), "running", message, completed, total,
                current.startedAt(), null), persist);
        return true;
    }

    private synchronized void finish(ActiveDownload run, String state, String message) {
        if (active == run) {
            publish(journal.current().withStatus(state, message, Instant.now()), true);
            active = null;
        }
    }

    private static void closeStream(InputStream stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException ex) {
                log.debug("Unable to close AI model download stream");
            }
        }
    }

    public record MetadataModelOption(String id, String name) {}

    public record MetadataModelOptions(String defaultModel, boolean reachable, List<MetadataModelOption> options) {}

    public MetadataModelOptions metadataModelOptions() {
        Overview state = overview();
        var options = CATALOG.stream().filter(Model::supportsMetadata)
                .filter(model -> installedName(state, model).isPresent())
                .map(model -> new MetadataModelOption(model.id(), model.name()))
                .toList();
        return new MetadataModelOptions(state.defaultMetadataModel(), state.reachable(), options);
    }

    public String resolveMetadataModel(String id) {
        if (id == null || id.isBlank()) {
            String model = metadataAi.defaultModel();
            if (!metadataAi.hasEndpoint() || model.isBlank()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "请先选择或配置元信息整理模型");
            }
            return model;
        }
        return requireInstalledMetadataModel(id);
    }

    public String activateMetadataModel(String id) {
        String installedName = requireInstalledMetadataModel(id);
        metadataAi.testAndSetDefault(installedName);
        return installedName;
    }

    private String requireInstalledMetadataModel(String id) {
        Model model = catalogModel(id);
        if (!model.supportsMetadata()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该模型不支持元信息整理");
        }
        Overview state = overview();
        if (!state.reachable()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法连接 Ollama");
        }
        return installedName(state, model)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "请先下载该模型"));
    }

    private static java.util.Optional<String> installedName(Overview state, Model model) {
        return state.installed().stream().filter(name -> name.equalsIgnoreCase(model.ollamaName())).findFirst();
    }

    private static Model catalogModel(String id) {
        return CATALOG.stream().filter(candidate -> candidate.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "未找到预置模型"));
    }

    private static AiModelArtifactDownload.Artifact artifact(String id) {
        return switch (id) {
            case "qwen" -> new AiModelArtifactDownload.Artifact(
                    "mradermacher/Huihui-Qwen3-4B-Instruct-2507-abliterated-GGUF",
                    "Huihui-Qwen3-4B-Instruct-2507-abliterated.Q4_K_M.gguf");
            case "gemma" -> new AiModelArtifactDownload.Artifact(
                    "hikeri/gemma-3-4b-it-abliterated-Q4_K_M-GGUF",
                    "gemma-3-4b-it-abliterated-q4_k_m.gguf");
            case "embedding" -> new AiModelArtifactDownload.Artifact(
                    "Qwen/Qwen3-Embedding-0.6B-GGUF", "Qwen3-Embedding-0.6B-Q8_0.gguf");
            default -> throw new IllegalArgumentException("Unknown model");
        };
    }

    public void testDownloadProxy(String id) {
        Model model = catalogModel(id);
        HttpClient proxy = proxySettings.selectedClient();
        if (proxy == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先选择并保存系统代理");
        }
        try (proxy) {
            AiModelArtifactDownload.probe(proxy, artifact(model.id()).uri());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "代理测试中断");
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "所选代理无法访问模型文件源");
        }
    }

    private void pullThroughProxy(Model model, ActiveDownload run, HttpClient proxy) {
        try (proxy) {
            AiModelArtifactDownload.run(proxy, client, baseUrl, model.ollamaName(), artifact(model.id()), mapper,
                    new AiModelArtifactDownload.Transfer() {
                        private long lastCheckpoint = System.nanoTime();

                        @Override
                        public boolean attach(InputStream stream) {
                            return attachStream(run, stream);
                        }

                        @Override
                        public void progress(String stage, long completed, long total) throws InterruptedException {
                            long now = System.nanoTime();
                            boolean checkpoint = now - lastCheckpoint >= PROGRESS_INTERVAL_NANOS;
                            if (!publishProgress(run, stage, completed, total, checkpoint)) {
                                throw new InterruptedException("Download cancelled");
                            }
                            if (checkpoint) {
                                lastCheckpoint = now;
                            }
                        }
                    });
            finish(run, "completed", "下载并导入完成");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            finish(run, "failed", "代理下载已中断");
        } catch (Exception ex) {
            finish(run, "failed", "代理下载或模型导入失败，请检查代理、磁盘空间及 Ollama");
        }
    }

    private void pull(Model model, ActiveDownload run) {
        try {
            String body = mapper.writeValueAsString(Map.of("model", model.ollamaName(), "stream", true));
            var request = HttpRequest.newBuilder(uri("/api/pull"))
                    .timeout(Duration.ofHours(4))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                if (!attachStream(run, response.body())) {
                    return;
                }
                if (response.statusCode() != 200) {
                    finish(run, "failed", "Ollama 拒绝了下载请求");
                    return;
                }
                long lastPersistedAt = System.nanoTime();
                for (String line; (line = reader.readLine()) != null; ) {
                    JsonNode event = mapper.readTree(line);
                    if (event.hasNonNull("error")) {
                        finish(run, "failed", "模型下载失败，请检查 Ollama 下载日志和代理设置");
                        return;
                    }
                    String status = event.path("status").asText();
                    if ("success".equals(status)) {
                        finish(run, "completed", "下载完成");
                        return;
                    }
                    long now = System.nanoTime();
                    boolean checkpoint = now - lastPersistedAt >= PROGRESS_INTERVAL_NANOS;
                    if (!publishProgress(run, progressMessage(status),
                            event.path("completed").asLong(), event.path("total").asLong(), checkpoint)) {
                        return;
                    }
                    if (checkpoint) {
                        lastPersistedAt = now;
                    }
                }
                finish(run, "failed", "下载连接已中断，可再次尝试");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            finish(run, "failed", "下载任务已中断");
        } catch (Exception ex) {
            finish(run, "failed", "无法下载模型，请检查 Ollama 的服务状态、网络和磁盘空间");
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

    private URI uri(String path) {
        return URI.create(baseUrl + path);
    }

    @PreDestroy
    void close() {
        InputStream stream;
        synchronized (this) {
            stream = active == null ? null : active.stream;
            active = null;
            downloads.shutdownNow();
        }
        closeStream(stream);
    }
}
