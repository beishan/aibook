package com.aibook.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class DockNavigationItemDTO {
    private String key;
    private String title;
    private String icon;
    private Boolean enabled;
    private Integer order;
    private boolean iconExplicit;

    public DockNavigationItemDTO(String key, String title, String icon, Boolean enabled, Integer order) {
        this.key = key;
        this.title = title;
        this.icon = icon;
        this.enabled = enabled;
        this.order = order;
    }
}
