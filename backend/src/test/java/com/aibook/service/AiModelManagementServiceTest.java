package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.SystemConfig;
import com.aibook.repository.SystemConfigRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

class AiModelManagementServiceTest {
    @Test
    void cancellationClosesStreamAndKeepsTheCancelledState() throws Exception {
        var configs = mock(SystemConfigRepository.class);
        var metadata = mock(BookMetadataAiService.class);
        var client = mock(HttpClient.class);
        var reading = new CountDownLatch(1);
        var closed = new CountDownLatch(1);
        InputStream stream = new InputStream() {
            @Override
            public int read() {
                reading.countDown();
                try {
                    closed.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                return -1;
            }

            @Override
            public void close() {
                closed.countDown();
            }
        };
        @SuppressWarnings("unchecked")
        HttpResponse<InputStream> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(stream);
        when(client.send(any(HttpRequest.class), ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any()))
                .thenReturn(response);
        var service = new AiModelManagementService(new ObjectMapper().findAndRegisterModules(), metadata, configs,
                mock(AiModelDownloadProxyService.class), "http://ollama:11434", client);

        try {
            service.start("qwen");
            assertThat(reading.await(5, TimeUnit.SECONDS)).isTrue();
            var cancelled = service.cancel("qwen");
            assertThat(closed.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(cancelled.state()).isEqualTo("cancelled");
            assertThat(service.cancel("qwen")).isEqualTo(cancelled);
            service.start("gemma");
            assertThat(service.overview().downloadHistory()).contains(cancelled);
        } finally {
            service.close();
        }
    }

    @Test
    void restartTurnsRunningDownloadIntoRetryableInterruption() throws Exception {
        var mapper = new ObjectMapper().findAndRegisterModules();
        var config = mock(SystemConfigRepository.class);
        String key = AiModelManagementService.DOWNLOAD_STATE_KEY;
        String legacy = """
                {"modelId":"qwen","state":"running","message":"正在下载","completed":40,"total":100}
                """;
        when(config.findById(key)).thenReturn(Optional.of(SystemConfig.builder()
                .configKey(key).configValue(legacy).build()));
        var service = new AiModelManagementService(mapper, mock(BookMetadataAiService.class), config, mock(AiModelDownloadProxyService.class), "", mock(HttpClient.class));

        try {
            service.restoreDownload();
            var restored = service.overview().download();
            assertThat(restored.modelId()).isEqualTo("qwen");
            assertThat(restored.state()).isEqualTo("interrupted");
            assertThat(restored.completed()).isEqualTo(40);
            assertThat(restored.total()).isEqualTo(100);

            var saved = ArgumentCaptor.forClass(SystemConfig.class);
            verify(config).save(saved.capture());
            var journal = mapper.readValue(
                    saved.getValue().getConfigValue(), AiModelManagementService.DownloadJournal.class);
            assertThat(journal.current()).isEqualTo(restored);
            assertThat(restored.finishedAt()).isNotNull();
            assertThat(service.overview().downloadHistory()).containsExactly(restored);
        } finally {
            service.close();
        }
    }
}
