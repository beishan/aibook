package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.SystemConfig;
import com.aibook.repository.SystemConfigRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AiModelManagementServiceTest {
    @Test
    void restartTurnsRunningDownloadIntoRetryableInterruption() throws Exception {
        var mapper = new ObjectMapper();
        var config = mock(SystemConfigRepository.class);
        String key = AiModelManagementService.DOWNLOAD_STATE_KEY;
        var running = new AiModelManagementService.Download("qwen", "running", "正在下载", 40, 100);
        when(config.findById(key)).thenReturn(Optional.of(SystemConfig.builder()
                .configKey(key).configValue(mapper.writeValueAsString(running)).build()));
        var service = new AiModelManagementService(mapper, mock(BookMetadataAiService.class), config, "");

        try {
            service.restoreDownload();
            var restored = service.overview().download();
            assertThat(restored.modelId()).isEqualTo("qwen");
            assertThat(restored.state()).isEqualTo("interrupted");
            assertThat(restored.completed()).isEqualTo(40);
            assertThat(restored.total()).isEqualTo(100);

            var saved = ArgumentCaptor.forClass(SystemConfig.class);
            verify(config).save(saved.capture());
            assertThat(mapper.readValue(saved.getValue().getConfigValue(), AiModelManagementService.Download.class))
                    .isEqualTo(restored);
        } finally {
            service.close();
        }
    }
}
