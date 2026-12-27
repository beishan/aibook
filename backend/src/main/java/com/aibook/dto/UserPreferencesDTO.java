package com.aibook.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;

import java.util.Map;
import java.util.List;

/**
 * 用户界面偏好。字体字段记录是否出现在请求 JSON 中，以支持 partial PUT
 * 和显式传 null 清空之间的区别。
 */
public class UserPreferencesDTO {

    private String theme;
    private String modernThemeColor;
    private String warmThemeColor;
    private String naturalThemeColor;
    private String macos26ThemeColor;
    private Map<String, ThemeBackgroundDTO> themeBackgrounds;
    private Map<String, Integer> androidInkSettings;
    private Integer androidMistDensity;
    private Integer androidMistSpeed;
    private Integer androidMistLayers;
    private Integer androidMistDrift;
    private Integer androidRippleCount;
    private Integer androidRippleSpeed;
    private String androidPageTurnMode;
    private String androidCloudViewMode;
    private String libraryViewMode;
    private Integer libraryPageSize;
    private Integer libraryCardPageSize;
    private Integer libraryListPageSize;
    private Integer authorPageSize;
    private Integer tagManagePageSize;
    private Integer categoryPageSize;
    private String bookListViewMode;
    private String shelfViewMode;
    private String shelfCardSize;
    private Integer libraryPickerPageSize;
    private Integer shelfPageSize;
    private Boolean hideBookNames;
    private String bookNameMaskMode;
    private String bookDisplaySettingsTab;
    private List<String> navigationMenuOrder;
    private Integer bookNamePrefixLength;
    private String bookNameMaskCharacter;

    private Integer scanThreadCount;
    private String crawlerStatisticsWindow;
    private Integer crawlerPollingIntervalSeconds;
    private Boolean crawlerFollowCurrentChapter;
    private Integer crawlerChapterPageSize;
    private String crawlerDiscoveryViewMode;
    private String crawlerBookViewMode;
    private Boolean crawlerHideBookNames;
    private String scraperTrialViewMode;
    private Integer dockSize;
    private Integer dockOpacity;
    private Integer dockMagnification;
    private Integer dockBlur;
    private String dockIconStyle;
    private List<DockNavigationItemDTO> dockNavigationItems;
    private List<RewriteSearchRuleDTO> rewriteSearchRules;
    private Long uiFontId;
    private Long readerFontId;
    private ReaderSettingsDTO readerSettings;
    private QuickReaderWindowDTO quickReaderWindow;

    @JsonIgnore
    private boolean uiFontIdPresent;
    @JsonIgnore
    private boolean readerFontIdPresent;

    public UserPreferencesDTO() {
    }

    public static UserPreferencesDTOBuilder builder() {
        return new UserPreferencesDTOBuilder();
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public String getModernThemeColor() {
        return modernThemeColor;
    }

    public void setModernThemeColor(String modernThemeColor) {
        this.modernThemeColor = modernThemeColor;
    }

    public String getWarmThemeColor() {
        return warmThemeColor;
    }

    public void setWarmThemeColor(String warmThemeColor) {
        this.warmThemeColor = warmThemeColor;
    }

    public String getNaturalThemeColor() {
        return naturalThemeColor;
    }

    public void setNaturalThemeColor(String naturalThemeColor) {
        this.naturalThemeColor = naturalThemeColor;
    }

    public String getMacos26ThemeColor() {
        return macos26ThemeColor;
    }

    public void setMacos26ThemeColor(String macos26ThemeColor) {
        this.macos26ThemeColor = macos26ThemeColor;
    }

    public Map<String, ThemeBackgroundDTO> getThemeBackgrounds() {
        return themeBackgrounds;
    }

    public void setThemeBackgrounds(Map<String, ThemeBackgroundDTO> themeBackgrounds) {
        this.themeBackgrounds = themeBackgrounds;
    }

    public Map<String, Integer> getAndroidInkSettings() {
        return androidInkSettings;
    }

    public void setAndroidInkSettings(Map<String, Integer> settings) {
        androidInkSettings = settings;
    }

    public Integer getAndroidMistDensity() {
        return androidMistDensity;
    }

    public void setAndroidMistDensity(Integer value) {
        androidMistDensity = value;
    }

    public Integer getAndroidMistSpeed() {
        return androidMistSpeed;
    }

    public void setAndroidMistSpeed(Integer value) {
        androidMistSpeed = value;
    }

    public Integer getAndroidMistLayers() {
        return androidMistLayers;
    }

    public void setAndroidMistLayers(Integer value) {
        androidMistLayers = value;
    }

    public Integer getAndroidMistDrift() {
        return androidMistDrift;
    }

    public void setAndroidMistDrift(Integer value) {
        androidMistDrift = value;
    }

    public Integer getAndroidRippleCount() {
        return androidRippleCount;
    }

    public void setAndroidRippleCount(Integer value) {
        androidRippleCount = value;
    }

    public Integer getAndroidRippleSpeed() {
        return androidRippleSpeed;
    }

    public void setAndroidRippleSpeed(Integer value) {
        androidRippleSpeed = value;
    }

    public String getAndroidPageTurnMode() {
        return androidPageTurnMode;
    }

    public void setAndroidPageTurnMode(String mode) {
        androidPageTurnMode = mode;
    }

    public String getAndroidCloudViewMode() {
        return androidCloudViewMode;
    }

    public String getLibraryViewMode() {
        return libraryViewMode;
    }

    public void setAndroidCloudViewMode(String androidCloudViewMode) {
        this.androidCloudViewMode = androidCloudViewMode;
    }

    public void setLibraryViewMode(String libraryViewMode) {
        this.libraryViewMode = libraryViewMode;
    }

    public Integer getLibraryPageSize() {
        return libraryPageSize;
    }

    public void setLibraryPageSize(Integer libraryPageSize) {
        this.libraryPageSize = libraryPageSize;
    }

    public Integer getLibraryCardPageSize() {
        return libraryCardPageSize;
    }

    public void setLibraryCardPageSize(Integer libraryCardPageSize) {
        this.libraryCardPageSize = libraryCardPageSize;
    }

    public Integer getLibraryListPageSize() {
        return libraryListPageSize;
    }

    public void setLibraryListPageSize(Integer libraryListPageSize) {
        this.libraryListPageSize = libraryListPageSize;
    }

    public Integer getTagManagePageSize() {
        return tagManagePageSize;
    }

    public void setTagManagePageSize(Integer value) {
        tagManagePageSize = value;
    }

    public Integer getAuthorPageSize() {
        return authorPageSize;
    }

    public void setAuthorPageSize(Integer authorPageSize) {
        this.authorPageSize = authorPageSize;
    }

    public Integer getScanThreadCount() {
        return scanThreadCount;
    }

    public void setScanThreadCount(Integer scanThreadCount) {
        this.scanThreadCount = scanThreadCount;
    }

    public String getCrawlerStatisticsWindow() {
        return crawlerStatisticsWindow;
    }

    public void setCrawlerStatisticsWindow(String value) {
        crawlerStatisticsWindow = value;
    }

    public Integer getCrawlerPollingIntervalSeconds() {
        return crawlerPollingIntervalSeconds;
    }

    public void setCrawlerPollingIntervalSeconds(Integer crawlerPollingIntervalSeconds) {
        this.crawlerPollingIntervalSeconds = crawlerPollingIntervalSeconds;
    }

    public Boolean getCrawlerFollowCurrentChapter() {
        return crawlerFollowCurrentChapter;
    }

    public void setCrawlerFollowCurrentChapter(Boolean crawlerFollowCurrentChapter) {
        this.crawlerFollowCurrentChapter = crawlerFollowCurrentChapter;
    }

    public Integer getCrawlerChapterPageSize() {
        return crawlerChapterPageSize;
    }

    public void setCrawlerChapterPageSize(Integer crawlerChapterPageSize) {
        this.crawlerChapterPageSize = crawlerChapterPageSize;
    }

    public String getCrawlerDiscoveryViewMode() {
        return crawlerDiscoveryViewMode;
    }

    public void setCrawlerDiscoveryViewMode(String crawlerDiscoveryViewMode) {
        this.crawlerDiscoveryViewMode = crawlerDiscoveryViewMode;
    }

    public Boolean getCrawlerHideBookNames() {
        return crawlerHideBookNames;
    }

    public void setCrawlerHideBookNames(Boolean value) {
        this.crawlerHideBookNames = value;
    }

    public String getCrawlerBookViewMode() {
        return crawlerBookViewMode;
    }

    public void setCrawlerBookViewMode(String crawlerBookViewMode) {
        this.crawlerBookViewMode = crawlerBookViewMode;
    }

    public String getScraperTrialViewMode() {
        return scraperTrialViewMode;
    }

    public void setScraperTrialViewMode(String scraperTrialViewMode) {
        this.scraperTrialViewMode = scraperTrialViewMode;
    }

    public Integer getDockSize() {
        return dockSize;
    }

    public void setDockSize(Integer dockSize) {
        this.dockSize = dockSize;
    }

    public Integer getDockOpacity() {
        return dockOpacity;
    }

    public void setDockOpacity(Integer dockOpacity) {
        this.dockOpacity = dockOpacity;
    }

    public Integer getDockMagnification() {
        return dockMagnification;
    }

    public void setDockMagnification(Integer dockMagnification) {
        this.dockMagnification = dockMagnification;
    }

    public Integer getDockBlur() {
        return dockBlur;
    }

    public void setDockBlur(Integer dockBlur) {
        this.dockBlur = dockBlur;
    }

    public String getDockIconStyle() {
        return dockIconStyle;
    }

    public void setDockIconStyle(String dockIconStyle) {
        this.dockIconStyle = dockIconStyle;
    }

    public List<DockNavigationItemDTO> getDockNavigationItems() {
        return dockNavigationItems;
    }

    public void setDockNavigationItems(List<DockNavigationItemDTO> items) {
        this.dockNavigationItems = items;
    }

    public List<RewriteSearchRuleDTO> getRewriteSearchRules() {
        return rewriteSearchRules;
    }

    public void setRewriteSearchRules(List<RewriteSearchRuleDTO> rules) {
        this.rewriteSearchRules = rules;
    }

    public Long getUiFontId() {
        return uiFontId;
    }

    @JsonSetter("uiFontId")
    public void setUiFontId(Long uiFontId) {
        this.uiFontId = uiFontId;
        this.uiFontIdPresent = true;
    }

    public Long getReaderFontId() {
        return readerFontId;
    }

    @JsonSetter("readerFontId")
    public void setReaderFontId(Long readerFontId) {
        this.readerFontId = readerFontId;
        this.readerFontIdPresent = true;
    }

    public ReaderSettingsDTO getReaderSettings() {
        return readerSettings;
    }

    public void setReaderSettings(ReaderSettingsDTO readerSettings) {
        this.readerSettings = readerSettings;
    }

    public Boolean getHideBookNames() {
        return hideBookNames;
    }

    public void setHideBookNames(Boolean value) {
        this.hideBookNames = value;
    }

    public List<String> getNavigationMenuOrder() {
        return navigationMenuOrder;
    }

    public void setNavigationMenuOrder(List<String> value) {
        this.navigationMenuOrder = value;
    }

    public String getBookDisplaySettingsTab() {
        return bookDisplaySettingsTab;
    }

    public void setBookDisplaySettingsTab(String value) {
        this.bookDisplaySettingsTab = value;
    }

    public String getBookNameMaskMode() {
        return bookNameMaskMode;
    }

    public void setBookNameMaskMode(String value) {
        this.bookNameMaskMode = value;
    }

    public String getBookNameMaskCharacter() {
        return bookNameMaskCharacter;
    }

    public void setBookNameMaskCharacter(String value) {
        this.bookNameMaskCharacter = value;
    }

    public Integer getBookNamePrefixLength() {
        return bookNamePrefixLength;
    }

    public void setBookNamePrefixLength(Integer value) {
        this.bookNamePrefixLength = value;
    }

    public String getBookListViewMode() {
        return bookListViewMode;
    }

    public void setBookListViewMode(String value) {
        bookListViewMode = value;
    }

    public String getShelfViewMode() { return shelfViewMode; }
    public void setShelfViewMode(String value) { shelfViewMode = value; }
    public String getShelfCardSize() { return shelfCardSize; }
    public void setShelfCardSize(String value) { shelfCardSize = value; }

    public Integer getLibraryPickerPageSize() {
        return libraryPickerPageSize;
    }

    public void setLibraryPickerPageSize(Integer value) {
        libraryPickerPageSize = value;
    }

    public Integer getShelfPageSize() {
        return shelfPageSize;
    }

    public void setShelfPageSize(Integer shelfPageSize) {
        this.shelfPageSize = shelfPageSize;
    }

    public Integer getCategoryPageSize() {
        return categoryPageSize;
    }

    public void setCategoryPageSize(Integer categoryPageSize) {
        this.categoryPageSize = categoryPageSize;
    }

    public QuickReaderWindowDTO getQuickReaderWindow() {
        return quickReaderWindow;
    }

    public void setQuickReaderWindow(QuickReaderWindowDTO quickReaderWindow) {
        this.quickReaderWindow = quickReaderWindow;
    }

    @JsonIgnore
    public boolean hasUiFontId() {
        return uiFontIdPresent;
    }

    @JsonIgnore
    public boolean hasReaderFontId() {
        return readerFontIdPresent;
    }

    public static final class UserPreferencesDTOBuilder {
        private final UserPreferencesDTO value = new UserPreferencesDTO();

        public UserPreferencesDTOBuilder theme(String theme) {
            value.setTheme(theme);
            return this;
        }

        public UserPreferencesDTOBuilder androidInkSettings(Map<String, Integer> settings) {
            value.setAndroidInkSettings(settings);
            return this;
        }

        public UserPreferencesDTOBuilder androidMistDensity(Integer setting) {
            value.setAndroidMistDensity(setting);
            return this;
        }

        public UserPreferencesDTOBuilder androidMistSpeed(Integer setting) {
            value.setAndroidMistSpeed(setting);
            return this;
        }

        public UserPreferencesDTOBuilder androidMistLayers(Integer setting) {
            value.setAndroidMistLayers(setting);
            return this;
        }

        public UserPreferencesDTOBuilder androidMistDrift(Integer setting) {
            value.setAndroidMistDrift(setting);
            return this;
        }

        public UserPreferencesDTOBuilder androidRippleCount(Integer setting) {
            value.setAndroidRippleCount(setting);
            return this;
        }

        public UserPreferencesDTOBuilder androidRippleSpeed(Integer setting) {
            value.setAndroidRippleSpeed(setting);
            return this;
        }

        public UserPreferencesDTOBuilder androidPageTurnMode(String mode) {
            value.setAndroidPageTurnMode(mode);
            return this;
        }

        public UserPreferencesDTOBuilder androidCloudViewMode(String androidCloudViewMode) {
            value.setAndroidCloudViewMode(androidCloudViewMode);
            return this;
        }

        public UserPreferencesDTOBuilder libraryViewMode(String libraryViewMode) {
            value.setLibraryViewMode(libraryViewMode);
            return this;
        }

        public UserPreferencesDTOBuilder libraryPageSize(Integer libraryPageSize) {
            value.setLibraryPageSize(libraryPageSize);
            return this;
        }

        public UserPreferencesDTOBuilder libraryCardPageSize(Integer libraryCardPageSize) {
            value.setLibraryCardPageSize(libraryCardPageSize);
            return this;
        }

        public UserPreferencesDTOBuilder libraryListPageSize(Integer libraryListPageSize) {
            value.setLibraryListPageSize(libraryListPageSize);
            return this;
        }

        public UserPreferencesDTOBuilder tagManagePageSize(Integer tagManagePageSize) {
            value.setTagManagePageSize(tagManagePageSize);
            return this;
        }

        public UserPreferencesDTOBuilder authorPageSize(Integer authorPageSize) {
            value.setAuthorPageSize(authorPageSize);
            return this;
        }

        public UserPreferencesDTOBuilder scanThreadCount(Integer scanThreadCount) {
            value.setScanThreadCount(scanThreadCount);
            return this;
        }

        public UserPreferencesDTOBuilder crawlerStatisticsWindow(String value) {
            this.value.setCrawlerStatisticsWindow(value);
            return this;
        }

        public UserPreferencesDTOBuilder crawlerPollingIntervalSeconds(Integer value) {
            this.value.setCrawlerPollingIntervalSeconds(value);
            return this;
        }

        public UserPreferencesDTOBuilder crawlerFollowCurrentChapter(Boolean value) {
            this.value.setCrawlerFollowCurrentChapter(value);
            return this;
        }

        public UserPreferencesDTOBuilder crawlerChapterPageSize(Integer value) {
            this.value.setCrawlerChapterPageSize(value);
            return this;
        }

        public UserPreferencesDTOBuilder crawlerDiscoveryViewMode(String value) {
            this.value.setCrawlerDiscoveryViewMode(value);
            return this;
        }

        public UserPreferencesDTOBuilder crawlerHideBookNames(Boolean value) {
            this.value.setCrawlerHideBookNames(value);
            return this;
        }

        public UserPreferencesDTOBuilder crawlerBookViewMode(String value) {
            this.value.setCrawlerBookViewMode(value);
            return this;
        }

        public UserPreferencesDTOBuilder scraperTrialViewMode(String value) {
            this.value.setScraperTrialViewMode(value);
            return this;
        }

        public UserPreferencesDTOBuilder modernThemeColor(String modernThemeColor) {
            value.setModernThemeColor(modernThemeColor);
            return this;
        }

        public UserPreferencesDTOBuilder warmThemeColor(String warmThemeColor) {
            value.setWarmThemeColor(warmThemeColor);
            return this;
        }

        public UserPreferencesDTOBuilder naturalThemeColor(String naturalThemeColor) {
            value.setNaturalThemeColor(naturalThemeColor);
            return this;
        }

        public UserPreferencesDTOBuilder macos26ThemeColor(String macos26ThemeColor) {
            value.setMacos26ThemeColor(macos26ThemeColor);
            return this;
        }

        public UserPreferencesDTOBuilder themeBackgrounds(
                Map<String, ThemeBackgroundDTO> themeBackgrounds) {
            value.setThemeBackgrounds(themeBackgrounds);
            return this;
        }

        public UserPreferencesDTOBuilder dockSize(Integer dockSize) {
            value.setDockSize(dockSize);
            return this;
        }

        public UserPreferencesDTOBuilder dockOpacity(Integer dockOpacity) {
            value.setDockOpacity(dockOpacity);
            return this;
        }

        public UserPreferencesDTOBuilder dockMagnification(Integer dockMagnification) {
            value.setDockMagnification(dockMagnification);
            return this;
        }

        public UserPreferencesDTOBuilder dockBlur(Integer dockBlur) {
            value.setDockBlur(dockBlur);
            return this;
        }

        public UserPreferencesDTOBuilder dockIconStyle(String dockIconStyle) {
            value.setDockIconStyle(dockIconStyle);
            return this;
        }

        public UserPreferencesDTOBuilder dockNavigationItems(List<DockNavigationItemDTO> items) {
            value.setDockNavigationItems(items);
            return this;
        }

        public UserPreferencesDTOBuilder rewriteSearchRules(List<RewriteSearchRuleDTO> rules) {
            value.setRewriteSearchRules(rules);
            return this;
        }

        public UserPreferencesDTOBuilder uiFontId(Long uiFontId) {
            value.setUiFontId(uiFontId);
            return this;
        }

        public UserPreferencesDTOBuilder readerFontId(Long readerFontId) {
            value.setReaderFontId(readerFontId);
            return this;
        }

        public UserPreferencesDTOBuilder readerSettings(ReaderSettingsDTO readerSettings) {
            value.setReaderSettings(readerSettings);
            return this;
        }

        public UserPreferencesDTOBuilder hideBookNames(Boolean value) {
            this.value.setHideBookNames(value);
            return this;
        }

        public UserPreferencesDTOBuilder navigationMenuOrder(List<String> value) {
            this.value.setNavigationMenuOrder(value);
            return this;
        }

        public UserPreferencesDTOBuilder bookDisplaySettingsTab(String value) {
            this.value.setBookDisplaySettingsTab(value);
            return this;
        }

        public UserPreferencesDTOBuilder bookNameMaskMode(String value) {
            this.value.setBookNameMaskMode(value);
            return this;
        }

        public UserPreferencesDTOBuilder bookNameMaskCharacter(String value) {
            this.value.setBookNameMaskCharacter(value);
            return this;
        }

        public UserPreferencesDTOBuilder bookNamePrefixLength(Integer value) {
            this.value.setBookNamePrefixLength(value);
            return this;
        }

        public UserPreferencesDTOBuilder bookListViewMode(String value) {
            this.value.setBookListViewMode(value);
            return this;
        }

        public UserPreferencesDTOBuilder shelfViewMode(String value) {
            this.value.setShelfViewMode(value);
            return this;
        }
        public UserPreferencesDTOBuilder shelfCardSize(String value) {
            this.value.setShelfCardSize(value);
            return this;
        }

        public UserPreferencesDTOBuilder libraryPickerPageSize(Integer size) {
            value.setLibraryPickerPageSize(size);
            return this;
        }

        public UserPreferencesDTOBuilder shelfPageSize(Integer shelfPageSize) {
            value.setShelfPageSize(shelfPageSize);
            return this;
        }

        public UserPreferencesDTOBuilder categoryPageSize(Integer categoryPageSize) {
            value.setCategoryPageSize(categoryPageSize);
            return this;
        }

        public UserPreferencesDTOBuilder quickReaderWindow(
                QuickReaderWindowDTO quickReaderWindow) {
            value.setQuickReaderWindow(quickReaderWindow);
            return this;
        }

        public UserPreferencesDTO build() {
            return value;
        }
    }

    public static class QuickReaderWindowDTO {
        private Integer overlayTransparency;
        private Integer width;
        private Integer height;
        private Integer left;
        private Integer top;

        public QuickReaderWindowDTO() {
        }

        public QuickReaderWindowDTO(Integer width, Integer height, Integer left, Integer top) {
            this.width = width;
            this.height = height;
            this.left = left;
            this.top = top;
        }

        public Integer getOverlayTransparency() {
            return overlayTransparency;
        }

        public void setOverlayTransparency(Integer overlayTransparency) {
            this.overlayTransparency = overlayTransparency;
        }

        public Integer getWidth() {
            return width;
        }

        public void setWidth(Integer width) {
            this.width = width;
        }

        public Integer getHeight() {
            return height;
        }

        public void setHeight(Integer height) {
            this.height = height;
        }

        public Integer getLeft() {
            return left;
        }

        public void setLeft(Integer left) {
            this.left = left;
        }

        public Integer getTop() {
            return top;
        }

        public void setTop(Integer top) {
            this.top = top;
        }
    }

    public record DesktopReaderSettingsDTO(
            Integer opacity, Integer backgroundOpacity, Integer textOpacity, Boolean alwaysOnTop,
            String icon) {
        public DesktopReaderSettingsDTO(
                Integer opacity, Integer backgroundOpacity, Integer textOpacity, Boolean alwaysOnTop) {
            this(opacity, backgroundOpacity, textOpacity, alwaysOnTop, null);
        }
    }

    public static class ReaderSettingsDTO {
        private DesktopReaderSettingsDTO desktop;

        public DesktopReaderSettingsDTO getDesktop() {
            return desktop;
        }

        public void setDesktop(DesktopReaderSettingsDTO value) {
            desktop = value;
        }

        private String quickChapterTitleStyle;
        private Integer quickChapterTitleFontSize;
        private ReaderTypographyDTO blueGray;
        private ReaderTypographyDTO warmPaper;
        private String appearance;
        private String epubEngine;
        private String fontFamily;
        private Integer fontSize;
        private Double lineHeight;
        private Integer paragraphSpacing;
        private String contentWidth;
        private String backgroundColor;
        private String backgroundImageId;
        private Boolean paginationMode;
        private Boolean preferScrollMode;
        private Boolean quickReaderTocOpen;
        private String screenMode;
        private Boolean textIndent;
        private Boolean showProgress;

        public ReaderSettingsDTO() {
        }

        public ReaderSettingsDTO(
                String appearance,
                String epubEngine,
                String fontFamily,
                Integer fontSize,
                Double lineHeight,
                Integer paragraphSpacing,
                String contentWidth,
                String backgroundColor,
                String backgroundImageId,
                Boolean paginationMode,
                String screenMode,
                Boolean textIndent,
                Boolean showProgress) {
            this.appearance = appearance;
            this.epubEngine = epubEngine;
            this.fontFamily = fontFamily;
            this.fontSize = fontSize;
            this.lineHeight = lineHeight;
            this.paragraphSpacing = paragraphSpacing;
            this.contentWidth = contentWidth;
            this.backgroundColor = backgroundColor;
            this.backgroundImageId = backgroundImageId;
            this.paginationMode = paginationMode;
            this.screenMode = screenMode;
            this.textIndent = textIndent;
            this.showProgress = showProgress;
        }

        public String getAppearance() { return appearance; }
        public String getQuickChapterTitleStyle() {
            return quickChapterTitleStyle;
        }

        public void setQuickChapterTitleStyle(String value) {
            quickChapterTitleStyle = value;
        }

        public Integer getQuickChapterTitleFontSize() {
            return quickChapterTitleFontSize;
        }

        public void setQuickChapterTitleFontSize(Integer value) {
            quickChapterTitleFontSize = value;
        }

        public ReaderTypographyDTO getWarmPaper() { return warmPaper; }
        public void setWarmPaper(ReaderTypographyDTO value) { warmPaper = value; }
        public ReaderTypographyDTO getBlueGray() { return blueGray; }
        public void setBlueGray(ReaderTypographyDTO value) { blueGray = value; }
        public void setAppearance(String value) { appearance = value; }
        public String getEpubEngine() { return epubEngine; }
        public void setEpubEngine(String value) { epubEngine = value; }
        public String getFontFamily() { return fontFamily; }
        public void setFontFamily(String value) { fontFamily = value; }
        public Integer getFontSize() { return fontSize; }
        public void setFontSize(Integer value) { fontSize = value; }
        public Double getLineHeight() { return lineHeight; }
        public void setLineHeight(Double value) { lineHeight = value; }
        public Integer getParagraphSpacing() { return paragraphSpacing; }
        public void setParagraphSpacing(Integer value) { paragraphSpacing = value; }
        public String getContentWidth() { return contentWidth; }
        public void setContentWidth(String value) { contentWidth = value; }
        public String getBackgroundColor() { return backgroundColor; }
        public void setBackgroundColor(String value) { backgroundColor = value; }
        public String getBackgroundImageId() { return backgroundImageId; }
        public void setBackgroundImageId(String value) { backgroundImageId = value; }
        public Boolean getPreferScrollMode() { return preferScrollMode; }
        public void setPreferScrollMode(Boolean value) { preferScrollMode = value; }
        public Boolean getQuickReaderTocOpen() { return quickReaderTocOpen; }
        public void setQuickReaderTocOpen(Boolean value) { quickReaderTocOpen = value; }
        public Boolean getPaginationMode() { return paginationMode; }
        public void setPaginationMode(Boolean value) { paginationMode = value; }
        public String getScreenMode() { return screenMode; }
        public void setScreenMode(String value) { screenMode = value; }
        public Boolean getTextIndent() { return textIndent; }
        public void setTextIndent(Boolean value) { textIndent = value; }
        public Boolean getShowProgress() { return showProgress; }
        public void setShowProgress(Boolean value) { showProgress = value; }
    }

    public record ReaderTypographyDTO(
            String fontFamily,
            Integer fontSize,
            Double lineHeight,
            Integer paragraphSpacing,
            String contentWidth,
            String backgroundColor,
            String backgroundImageId,
            String textAlign) {
        public ReaderTypographyDTO(
                String fontFamily, Integer fontSize, Double lineHeight,
                Integer paragraphSpacing, String contentWidth, String backgroundColor,
                String backgroundImageId) {
            this(fontFamily, fontSize, lineHeight, paragraphSpacing, contentWidth,
                    backgroundColor, backgroundImageId, null);
        }
    }

    public static class ThemeBackgroundDTO {
        private String mode;
        private String pageColor;
        private String secondaryColor;
        private String navColor;
        private Integer navOpacity;
        private String surfaceColor;
        private Integer surfaceOpacity;

        public ThemeBackgroundDTO() {
        }

        public ThemeBackgroundDTO(
                String mode,
                String pageColor,
                String secondaryColor,
                String navColor,
                Integer navOpacity,
                String surfaceColor,
                Integer surfaceOpacity) {
            this.mode = mode;
            this.pageColor = pageColor;
            this.secondaryColor = secondaryColor;
            this.navColor = navColor;
            this.navOpacity = navOpacity;
            this.surfaceColor = surfaceColor;
            this.surfaceOpacity = surfaceOpacity;
        }

        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public String getPageColor() { return pageColor; }
        public void setPageColor(String pageColor) { this.pageColor = pageColor; }
        public String getSecondaryColor() { return secondaryColor; }
        public void setSecondaryColor(String secondaryColor) { this.secondaryColor = secondaryColor; }
        public String getNavColor() { return navColor; }
        public void setNavColor(String navColor) { this.navColor = navColor; }
        public Integer getNavOpacity() { return navOpacity; }
        public void setNavOpacity(Integer navOpacity) { this.navOpacity = navOpacity; }
        public String getSurfaceColor() { return surfaceColor; }
        public void setSurfaceColor(String surfaceColor) { this.surfaceColor = surfaceColor; }
        public Integer getSurfaceOpacity() { return surfaceOpacity; }
        public void setSurfaceOpacity(Integer surfaceOpacity) { this.surfaceOpacity = surfaceOpacity; }
    }
}
