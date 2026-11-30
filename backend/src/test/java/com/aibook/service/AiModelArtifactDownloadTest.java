package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

class AiModelArtifactDownloadTest {
    private static final AiModelArtifactDownload.Artifact ARTIFACT =
            new AiModelArtifactDownload.Artifact("owner/repo", "model.gguf");

    @Test
    void followsModelRedirectThroughTheSameProxyClient() throws Exception {
        var proxy = mock(HttpClient.class);
        var calls = new ArrayList<HttpRequest>();
        var destination = URI.create("https://cas-bridge.xethub.hf.co/download/file");
        when(proxy.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any()))
                .thenAnswer(invocation -> {
                    HttpRequest request = invocation.getArgument(0);
                    calls.add(request);
                    return request.uri().equals(ARTIFACT.uri())
                            ? response(302, Map.of("location", List.of(destination.toString())))
                            : response(206, Map.of());
                });

        AiModelArtifactDownload.probe(proxy, ARTIFACT.uri());

        assertThat(calls).extracting(HttpRequest::uri).containsExactly(ARTIFACT.uri(), destination);
        assertThat(calls).allSatisfy(request -> assertThat(request.headers().firstValue("Range"))
                .contains("bytes=0-0"));
    }

    @Test
    void checksumMismatchPreventsImport() throws Exception {
        var proxy = mock(HttpClient.class);
        var ollama = mock(HttpClient.class);
        var downloaded = response(200, Map.of("x-linked-etag", List.of("0".repeat(64))));
        when(proxy.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any()))
                .thenReturn(downloaded);
        var transfer = mock(AiModelArtifactDownload.Transfer.class);
        when(transfer.attach(any(InputStream.class))).thenReturn(true);

        assertThatThrownBy(() -> AiModelArtifactDownload.run(proxy, ollama, "http://ollama:11434",
                "example", ARTIFACT, new ObjectMapper(), transfer))
                .isInstanceOf(IOException.class).hasMessageContaining("checksum");
        verifyNoInteractions(ollama);
    }

    @Test
    void rejectsUnexpectedRedirectHosts() {
        assertThat(AiModelArtifactDownload.allowedSource(URI.create("http://huggingface.co/file"))).isFalse();
        assertThat(AiModelArtifactDownload.allowedSource(URI.create("https://huggingface.co.example.net/file")))
                .isFalse();
    }

    private static HttpResponse<InputStream> response(int status, Map<String, List<String>> headers) {
        @SuppressWarnings("unchecked")
        HttpResponse<InputStream> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.headers()).thenReturn(HttpHeaders.of(headers, (key, value) -> true));
        when(response.body()).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        return response;
    }
}
