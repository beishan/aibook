package com.aibook.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 扫描目录实体
 */
@Entity
@Table(name = "scan_directories")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScanDirectory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 目录路径
     */
    @Column(nullable = false)
    private String path;

    /** 仅用于展示。扫描和文件定位始终使用 path。 */
    @Column(name = "directory_alias", length = 60)
    private String alias;

    public String displayWithPath() {
        return alias == null || alias.isBlank() ? path : alias + "（" + path + "）";
    }

    /**
     * 是否启用
     */
    @Builder.Default
    @Column(nullable = false)
    private Boolean enabled = true;

    /**
     * 是否在书库及协议发现列表中展示本目录来源的书籍。
     * 该开关只影响展示，不影响目录扫描是否启用。
     */
    @Builder.Default
    @Column(name = "library_visible", nullable = false, columnDefinition = "boolean default true")
    private Boolean libraryVisible = true;

    @Builder.Default
    @Column(name = "content_type", nullable = false, columnDefinition = "varchar(20) default 'EBOOK'")
    private String contentType = "EBOOK";

    /**
     * 上次扫描时间
     */
    @Column(name = "last_scan_time")
    private LocalDateTime lastScanTime;

    @Column(name = "last_scan_result")
    private String lastScanResult;
    /**
     * 扫描到的书籍数量
     */
    @Builder.Default
    private Integer bookCount = 0;

    /**
     * 新扫描入库书籍的默认分类。
     */
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_category_id")
    private Category defaultCategory;

    /**
     * 所属用户
     */
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @JsonProperty("defaultCategoryId")
    public Long defaultCategoryId() {
        return defaultCategory == null ? null : defaultCategory.getId();
    }

    @JsonProperty("defaultCategoryName")
    public String defaultCategoryName() {
        return defaultCategory == null ? null : defaultCategory.getName();
    }
}
