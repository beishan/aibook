package com.aibook.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * 用户实体
 */
@Entity
@Table(name = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 用户名
     */
    @Column(unique = true, nullable = false)
    private String username;

    // 用户主动删除分类后，空分类库不再自动补回预置分类。
    @JsonIgnore
    @Column(nullable = false, updatable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean categoryAutoPresetsDisabled = false;

    /**
     * 邮箱
     */
    @Column(unique = true, nullable = false)
    private String email;

    /**
     * 密码（加密后）
     */
    @Column(nullable = false)
    private String password;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 头像URL
     */
    private String avatarUrl;

    /**
     * 当前心情或个性签名。
     */
    @Column(length = 100)
    private String mood;

    /**
     * 个人备注。
     */
    @Column(columnDefinition = "TEXT")
    private String profileNotes;

    /**
     * 出生日期。
     */
    private LocalDate birthDate;

    @JsonIgnore
    @OneToOne(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.EAGER)
    private UserPreference preferences;

    /**
     * 角色 (USER, ADMIN)
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Role role = Role.USER;

    /**
     * 是否启用
     */
    @Builder.Default
    private Boolean enabled = true;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public enum Role {
        USER,
        ADMIN
    }

    private UserPreference preference() {
        if (preferences == null) {
            preferences = UserPreference.builder().user(this).build();
        }
        return preferences;
    }

    public String getComicReadingMode() {
        return preference().getComicReadingMode();
    }

    public void setComicReadingMode(String value) {
        preference().setComicReadingMode(value);
    }

    public String getComicReadingDirection() {
        return preference().getComicReadingDirection();
    }

    public void setComicReadingDirection(String value) {
        preference().setComicReadingDirection(value);
    }

    public String getComicReadingFit() {
        return preference().getComicReadingFit();
    }

    public void setComicReadingFit(String value) {
        preference().setComicReadingFit(value);
    }

    public String getBookPreferences() {
        return preference().getBookPreferences();
    }

    public void setBookPreferences(String value) {
        preference().setBookPreferences(value);
    }

    public String getWebTheme() {
        return preference().getWebTheme();
    }

    public void setWebTheme(String value) {
        preference().setWebTheme(value);
    }

    public String getModernThemeColor() {
        return preference().getModernThemeColor();
    }

    public void setModernThemeColor(String value) {
        preference().setModernThemeColor(value);
    }

    public String getWarmThemeColor() {
        return preference().getWarmThemeColor();
    }

    public void setWarmThemeColor(String value) {
        preference().setWarmThemeColor(value);
    }

    public String getNaturalThemeColor() {
        return preference().getNaturalThemeColor();
    }

    public void setNaturalThemeColor(String value) {
        preference().setNaturalThemeColor(value);
    }

    public String getMacos26ThemeColor() {
        return preference().getMacos26ThemeColor();
    }

    public void setMacos26ThemeColor(String value) {
        preference().setMacos26ThemeColor(value);
    }

    public String getThemeBackgroundSettings() {
        return preference().getThemeBackgroundSettings();
    }

    public void setThemeBackgroundSettings(String value) {
        preference().setThemeBackgroundSettings(value);
    }

    public String getAndroidInkSettings() {
        return preference().getAndroidInkSettings();
    }

    public void setAndroidInkSettings(String value) {
        preference().setAndroidInkSettings(value);
    }

    public Integer getAndroidMistDensity() {
        return preference().getAndroidMistDensity();
    }

    public void setAndroidMistDensity(Integer value) {
        preference().setAndroidMistDensity(value);
    }

    public Integer getAndroidMistSpeed() {
        return preference().getAndroidMistSpeed();
    }

    public void setAndroidMistSpeed(Integer value) {
        preference().setAndroidMistSpeed(value);
    }

    public Integer getAndroidMistLayers() {
        return preference().getAndroidMistLayers();
    }

    public void setAndroidMistLayers(Integer value) {
        preference().setAndroidMistLayers(value);
    }

    public Integer getAndroidMistDrift() {
        return preference().getAndroidMistDrift();
    }

    public void setAndroidMistDrift(Integer value) {
        preference().setAndroidMistDrift(value);
    }

    public Integer getAndroidRippleCount() {
        return preference().getAndroidRippleCount();
    }

    public void setAndroidRippleCount(Integer value) {
        preference().setAndroidRippleCount(value);
    }

    public Integer getAndroidRippleSpeed() {
        return preference().getAndroidRippleSpeed();
    }

    public void setAndroidRippleSpeed(Integer value) {
        preference().setAndroidRippleSpeed(value);
    }

    public String getAndroidPageTurnMode() {
        return preference().getAndroidPageTurnMode();
    }

    public void setAndroidPageTurnMode(String value) {
        preference().setAndroidPageTurnMode(value);
    }

    public String getAndroidCloudViewMode() {
        return preference().getAndroidCloudViewMode();
    }

    public String getLibraryViewMode() {
        return preference().getLibraryViewMode();
    }

    public void setAndroidCloudViewMode(String value) {
        preference().setAndroidCloudViewMode(value);
    }

    public void setLibraryViewMode(String value) {
        preference().setLibraryViewMode(value);
    }

    public Integer getLibraryPageSize() {
        return preference().getLibraryPageSize();
    }

    public void setLibraryPageSize(Integer value) {
        preference().setLibraryPageSize(value);
    }

    public Integer getLibraryListPageSize() {
        return preference().getLibraryListPageSize();
    }

    public void setLibraryListPageSize(Integer value) {
        preference().setLibraryListPageSize(value);
    }

    public Integer getTagManagePageSize() {
        return preference().getTagManagePageSize();
    }

    public void setTagManagePageSize(Integer value) {
        preference().setTagManagePageSize(value);
    }

    public Integer getAuthorPageSize() {
        return preference().getAuthorPageSize();
    }

    public void setAuthorPageSize(Integer value) {
        preference().setAuthorPageSize(value);
    }

    public Integer getScanThreadCount() {
        return preference().getScanThreadCount();
    }

    public void setScanThreadCount(Integer value) {
        preference().setScanThreadCount(value);
    }

    public String getCrawlerStatisticsWindow() {
        return preference().getCrawlerStatisticsWindow();
    }

    public void setCrawlerStatisticsWindow(String value) {
        preference().setCrawlerStatisticsWindow(value);
    }

    public Integer getCrawlerPollingIntervalSeconds() {
        return preference().getCrawlerPollingIntervalSeconds();
    }

    public void setCrawlerPollingIntervalSeconds(Integer value) {
        preference().setCrawlerPollingIntervalSeconds(value);
    }

    public Boolean getCrawlerFollowCurrentChapter() {
        return preference().getCrawlerFollowCurrentChapter();
    }

    public void setCrawlerFollowCurrentChapter(Boolean value) {
        preference().setCrawlerFollowCurrentChapter(value);
    }

    public Integer getCrawlerChapterPageSize() {
        return preference().getCrawlerChapterPageSize();
    }

    public void setCrawlerChapterPageSize(Integer value) {
        preference().setCrawlerChapterPageSize(value);
    }

    public String getCrawlerDiscoveryViewMode() {
        return preference().getCrawlerDiscoveryViewMode();
    }

    public void setCrawlerDiscoveryViewMode(String value) {
        preference().setCrawlerDiscoveryViewMode(value);
    }

    public Boolean getCrawlerHideBookNames() {
        return preference().getCrawlerHideBookNames();
    }

    public void setCrawlerHideBookNames(Boolean value) {
        preference().setCrawlerHideBookNames(value);
    }

    public String getCrawlerBookViewMode() {
        return preference().getCrawlerBookViewMode();
    }

    public void setCrawlerBookViewMode(String value) {
        preference().setCrawlerBookViewMode(value);
    }

    public String getScraperTrialViewMode() {
        return preference().getScraperTrialViewMode();
    }

    public void setScraperTrialViewMode(String value) {
        preference().setScraperTrialViewMode(value);
    }

    public Boolean getScheduledScanEnabled() {
        return preference().getScheduledScanEnabled();
    }

    public void setScheduledScanEnabled(Boolean value) {
        preference().setScheduledScanEnabled(value);
    }

    public String getScheduledScanTime() {
        return preference().getScheduledScanTime();
    }

    public void setScheduledScanTime(String value) {
        preference().setScheduledScanTime(value);
    }

    public Integer getTrashRetentionDays() {
        return preference().getTrashRetentionDays();
    }

    public void setTrashRetentionDays(Integer value) {
        preference().setTrashRetentionDays(value);
    }

    public Integer getDockSize() {
        return preference().getDockSize();
    }

    public void setDockSize(Integer value) {
        preference().setDockSize(value);
    }

    public Integer getDockOpacity() {
        return preference().getDockOpacity();
    }

    public void setDockOpacity(Integer value) {
        preference().setDockOpacity(value);
    }

    public Integer getDockMagnification() {
        return preference().getDockMagnification();
    }

    public void setDockMagnification(Integer value) {
        preference().setDockMagnification(value);
    }

    public Integer getDockBlur() {
        return preference().getDockBlur();
    }

    public void setDockBlur(Integer value) {
        preference().setDockBlur(value);
    }

    public String getDockIconStyle() {
        return preference().getDockIconStyle();
    }

    public void setDockIconStyle(String value) {
        preference().setDockIconStyle(value);
    }

    public String getDockNavigationSettings() {
        return preference().getDockNavigationSettings();
    }

    public void setDockNavigationSettings(String value) {
        preference().setDockNavigationSettings(value);
    }

    public String getRewriteSearchRules() {
        return preference().getRewriteSearchRules();
    }

    public void setRewriteSearchRules(String value) {
        preference().setRewriteSearchRules(value);
    }

    public Long getUiFontId() {
        return preference().getUiFontId();
    }

    public void setUiFontId(Long value) {
        preference().setUiFontId(value);
    }

    public Long getReaderFontId() {
        return preference().getReaderFontId();
    }

    public void setReaderFontId(Long value) {
        preference().setReaderFontId(value);
    }

    public String getReaderSettings() {
        return preference().getReaderSettings();
    }

    public void setReaderSettings(String value) {
        preference().setReaderSettings(value);
    }

    public Boolean getHideBookNames() {
        return preference().getHideBookNames();
    }

    public void setHideBookNames(Boolean value) {
        preference().setHideBookNames(value);
    }

    public String getBookNameMaskMode() {
        return preference().getBookNameMaskMode();
    }

    public void setBookNameMaskMode(String value) {
        preference().setBookNameMaskMode(value);
    }

    public String getBookNameMaskCharacter() {
        return preference().getBookNameMaskCharacter();
    }

    public void setBookNameMaskCharacter(String value) {
        preference().setBookNameMaskCharacter(value);
    }

    public Integer getBookNamePrefixLength() {
        return preference().getBookNamePrefixLength();
    }

    public void setBookNamePrefixLength(Integer value) {
        preference().setBookNamePrefixLength(value);
    }

    public String getBookListViewMode() {
        return preference().getBookListViewMode();
    }

    public void setBookListViewMode(String value) {
        preference().setBookListViewMode(value);
    }

    public String getShelfViewMode() { return preference().getShelfViewMode(); }
    public void setShelfViewMode(String value) { preference().setShelfViewMode(value); }
    public String getShelfCardSize() { return preference().getShelfCardSize(); }
    public void setShelfCardSize(String value) { preference().setShelfCardSize(value); }

    public Integer getLibraryPickerPageSize() {
        return preference().getLibraryPickerPageSize();
    }

    public void setLibraryPickerPageSize(Integer value) {
        preference().setLibraryPickerPageSize(value);
    }

    public Integer getShelfPageSize() {
        return preference().getShelfPageSize();
    }

    public void setShelfPageSize(Integer value) {
        preference().setShelfPageSize(value);
    }

    public Integer getCategoryPageSize() {
        return preference().getCategoryPageSize();
    }

    public void setCategoryPageSize(Integer value) {
        preference().setCategoryPageSize(value);
    }

    public String getQuickReaderWindow() {
        return preference().getQuickReaderWindow();
    }

    public void setQuickReaderWindow(String value) {
        preference().setQuickReaderWindow(value);
    }

    public Boolean getAllBookCoversHidden() {
        return preference().getAllBookCoversHidden();
    }

    public void setAllBookCoversHidden(Boolean value) {
        preference().setAllBookCoversHidden(value);
    }

    public String getBookCoverVisibilityOverrides() {
        return preference().getBookCoverVisibilityOverrides();
    }

    public void setBookCoverVisibilityOverrides(String value) {
        preference().setBookCoverVisibilityOverrides(value);
    }

    public String getNavigationMenuOrder() {
        return preference().getNavigationMenuOrder();
    }

    public void setNavigationMenuOrder(String value) {
        preference().setNavigationMenuOrder(value);
    }

    public String getBookDisplaySettingsTab() {
        return preference().getBookDisplaySettingsTab();
    }

    public void setBookDisplaySettingsTab(String value) {
        preference().setBookDisplaySettingsTab(value);
    }

    public String getBookCoverPlaceholderSettings() {
        return preference().getBookCoverPlaceholderSettings();
    }

    public void setBookCoverPlaceholderSettings(String value) {
        preference().setBookCoverPlaceholderSettings(value);
    }

    public String getBookCardBadgeSettings() {
        return preference().getBookCardBadgeSettings();
    }

    public void setBookCardBadgeSettings(String value) {
        preference().setBookCardBadgeSettings(value);
    }

    public String getBookCoverImageSizes() {
        return preference().getBookCoverImageSizes();
    }

    public void setBookCoverImageSizes(String value) {
        preference().setBookCoverImageSizes(value);
    }

    public Boolean getAllRandomCoversHidden() {
        return preference().getAllRandomCoversHidden();
    }

    public void setAllRandomCoversHidden(Boolean value) {
        preference().setAllRandomCoversHidden(value);
    }

    public String getRandomCoverVisibilityOverrides() {
        return preference().getRandomCoverVisibilityOverrides();
    }

    public void setRandomCoverVisibilityOverrides(String value) {
        preference().setRandomCoverVisibilityOverrides(value);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
