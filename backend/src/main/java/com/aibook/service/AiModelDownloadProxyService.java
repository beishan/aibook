package com.aibook.service;

import com.aibook.model.entity.SystemConfig;
import com.aibook.model.entity.SystemProxyConfig;
import com.aibook.repository.SystemConfigRepository;
import com.aibook.repository.SystemProxyConfigRepository;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AiModelDownloadProxyService {
    private static final String CONFIG_KEY = "ai.models.download-proxy";
    private final SystemConfigRepository configs;
    private final SystemProxyConfigRepository proxies;

    public record Option(Long id, String name) {}
    public record Settings(Long proxyId, List<Option> options) {}

    public Settings settings() {
        return new Settings(selectedId(), proxies.findAllByOrderByPriorityAscIdAsc().stream()
                .filter(proxy -> endpoint(proxy) != null)
                .map(proxy -> new Option(proxy.getId(), proxy.getName()))
                .toList());
    }

    public Settings select(Long id) {
        if (id != null) {
            requireEndpoint(id);
        }
        configs.save(SystemConfig.builder().configKey(CONFIG_KEY)
                .configValue(id == null ? "" : id.toString())
                .description("AI 模型下载使用的系统代理")
                .build());
        return settings();
    }

    HttpClient selectedClient() {
        Long id = selectedId();
        if (id == null) {
            return null;
        }
        URI proxy = requireEndpoint(id);
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .proxy(ProxySelector.of(InetSocketAddress.createUnresolved(proxy.getHost(), proxy.getPort())))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    private Long selectedId() {
        return configs.findById(CONFIG_KEY).map(SystemConfig::getConfigValue)
                .filter(value -> !value.isBlank())
                .map(Long::valueOf)
                .orElse(null);
    }

    private URI requireEndpoint(Long id) {
        URI uri = proxies.findById(id).map(AiModelDownloadProxyService::endpoint).orElse(null);
        if (uri == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "所选下载代理不可用，请选择已启用且无需认证的 HTTP 代理");
        }
        return uri;
    }

    static URI endpoint(SystemProxyConfig proxy) {
        if (!Boolean.TRUE.equals(proxy.getEnabled()) || proxy.getUrl() == null) {
            return null;
        }
        try {
            URI uri = URI.create(proxy.getUrl());
            return "http".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && uri.getPort() > 0 && uri.getPort() <= 65535 && uri.getUserInfo() == null
                    ? uri : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
