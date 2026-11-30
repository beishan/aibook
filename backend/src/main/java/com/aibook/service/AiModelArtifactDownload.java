package com.aibook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

final class AiModelArtifactDownload {
    private static final long MAX_BYTES = 4L * 1024 * 1024 * 1024;

    record Artifact(String repository, String fileName) {
        URI uri() {
            return URI.create("https://huggingface.co/" + repository + "/resolve/main/" + fileName);
        }
    }

    interface Transfer {
        boolean attach(InputStream stream);
        void progress(String stage, long completed, long total) throws InterruptedException;
    }

    private AiModelArtifactDownload() {}

    static void run(HttpClient proxy, HttpClient ollama, String ollamaUrl, String modelName,
                    Artifact artifact, ObjectMapper mapper, Transfer transfer) throws Exception {
        Path file = Files.createTempFile("aibook-model-", ".gguf.part");
        try {
            String digest = download(proxy, artifact.uri(), file, transfer);
            transfer.progress("正在导入模型", 0, 0);
            upload(ollama, ollamaUrl, digest, file);
            var request = jsonPost(ollamaUrl + "/api/create", mapper.writeValueAsString(Map.of(
                    "model", modelName, "files", Map.of(artifact.fileName(), digest), "stream", false)));
            var response = ollama.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2
                    || !"success".equals(mapper.readTree(response.body()).path("status").asText())) {
                throw new IOException("Ollama import failed");
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static String download(HttpClient proxy, URI source, Path file, Transfer transfer) throws Exception {
        URI uri = source;
        String expectedDigest = null;
        for (int redirects = 0; redirects <= 5; redirects++) {
            if (!allowedSource(uri)) {
                throw new IOException("Unexpected model download destination");
            }
            var request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(2)).GET().build();
            var response = proxy.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (!transfer.attach(body)) {
                    throw new InterruptedException("Download cancelled");
                }
                if (expectedDigest == null) {
                    expectedDigest = response.headers().firstValue("x-linked-etag")
                            .map(value -> value.replace("\"", "").toLowerCase(Locale.ROOT))
                            .orElse(null);
                }
                if (response.statusCode() / 100 == 3) {
                    uri = uri.resolve(response.headers().firstValue("location").orElseThrow());
                    continue;
                }
                if (response.statusCode() != 200 || expectedDigest == null
                        || !expectedDigest.matches("[0-9a-f]{64}")) {
                    throw new IOException("Model download did not provide a valid SHA-256 digest");
                }
                long total = response.headers().firstValueAsLong("content-length").orElse(0);
                if (total > MAX_BYTES || total > Files.getFileStore(file).getUsableSpace()) {
                    throw new IOException("Insufficient space for model file");
                }
                var digest = MessageDigest.getInstance("SHA-256");
                long completed = 0;
                try (var input = new DigestInputStream(body, digest); var output = Files.newOutputStream(file)) {
                    byte[] buffer = new byte[128 * 1024];
                    long lastUpdate = 0;
                    for (int read; (read = input.read(buffer)) != -1; ) {
                        completed += read;
                        if (completed > MAX_BYTES) {
                            throw new IOException("Model file exceeds download size limit");
                        }
                        output.write(buffer, 0, read);
                        long now = System.nanoTime();
                        if (now - lastUpdate >= Duration.ofSeconds(1).toNanos()) {
                            transfer.progress("正在通过系统代理下载模型", completed, total);
                            lastUpdate = now;
                        }
                    }
                }
                String actual = HexFormat.of().formatHex(digest.digest());
                if (!actual.equals(expectedDigest) || (total > 0 && total != completed)) {
                    throw new IOException("Model checksum or length mismatch");
                }
                return "sha256:" + actual;
            }
        }
        throw new IOException("Too many download redirects");
    }

    static void probe(HttpClient proxy, URI source) throws Exception {
        URI uri = source;
        for (int redirects = 0; redirects <= 5; redirects++) {
            if (!allowedSource(uri)) {
                throw new IOException("Unexpected model download destination");
            }
            var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                    .header("Range", "bytes=0-0")
                    .GET()
                    .build();
            var response = proxy.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() / 100 == 3) {
                    uri = uri.resolve(response.headers().firstValue("location").orElseThrow());
                } else if ((response.statusCode() == 200 || response.statusCode() == 206)) {
                    return;
                } else {
                    throw new IOException("Model source is unavailable");
                }
            }
        }
        throw new IOException("Too many download redirects");
    }

    static boolean allowedSource(URI uri) {
        String host = uri.getHost();
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null
                && (uri.getPort() == -1 || uri.getPort() == 443) && host != null
                && (host.equals("huggingface.co") || host.endsWith(".huggingface.co")
                    || host.endsWith(".xethub.hf.co"));
    }

    private static void upload(HttpClient ollama, String base, String digest, Path file) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + "/api/blobs/" + digest))
                .timeout(Duration.ofMinutes(30))
                .header("Content-Type", "application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofFile(file))
                .build();
        var response = ollama.send(request, HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("Ollama blob upload failed");
        }
    }

    private static HttpRequest jsonPost(String url, String body) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }
}
