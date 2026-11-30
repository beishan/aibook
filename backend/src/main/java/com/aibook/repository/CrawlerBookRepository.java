package com.aibook.repository;

import com.aibook.model.entity.*;
import com.aibook.repository.projections.BookTitleMatchProjection;
import com.aibook.repository.projections.CrawlerCategoryCleanupCandidate;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

public interface CrawlerBookRepository extends JpaRepository<CrawlerBook, Long> {
    @Query("select coalesce(max(b.id), 0) from CrawlerBook b where b.site.user = :user")
    long blacklistScreenUpperId(@Param("user") User user);

    @Query("select count(b) from CrawlerBook b where b.site.user = :user "
            + "and b.site.id in :siteIds and b.id <= :upperId "
            + "and b.discoveryStatus = 'ACTIVE' "
            + "and ((:discoveryOnly = true and b.crawlStatus = 'DISCOVERED') "
            + "or (:discoveryOnly = false and b.crawlStatus <> 'DISCOVERED'))")
    long countBlacklistScreenCandidates(@Param("user") User user,
            @Param("siteIds") Collection<Long> siteIds, @Param("upperId") long upperId,
            @Param("discoveryOnly") boolean discoveryOnly);

    @Query("select b from CrawlerBook b where b.site.user = :user "
            + "and b.site.id in :siteIds and b.id > :afterId and b.id <= :upperId "
            + "and b.discoveryStatus = 'ACTIVE' "
            + "and ((:discoveryOnly = true and b.crawlStatus = 'DISCOVERED') "
            + "or (:discoveryOnly = false and b.crawlStatus <> 'DISCOVERED')) order by b.id")
    List<CrawlerBook> blacklistScreenCandidates(@Param("user") User user,
            @Param("siteIds") Collection<Long> siteIds, @Param("afterId") long afterId,
            @Param("upperId") long upperId, @Param("discoveryOnly") boolean discoveryOnly, Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update CrawlerBook b set b.discoveryStatus = 'BLACKLISTED', "
            + "b.blacklistedAt = :now, b.updatedAt = :now where b.site.user = :user "
            + "and (b.discoveryStatus is null or b.discoveryStatus <> 'BLACKLISTED') "
            + "and b.id in (select r.bookId from CrawlerBlacklistScreenResult r "
            + "where r.job.id = :jobId and r.job.user = :user and coalesce(r.ignored, false) = false)")
    int blacklistAllScreenResults(@Param("user") User user, @Param("jobId") String jobId,
            @Param("now") java.time.LocalDateTime now);


    @Query("""
            select b from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :status
              and (:siteId is null or b.site.id = :siteId)
              and (:keyword = ''
                   or lower(b.bookName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.author, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.site.siteName) like lower(concat('%', :keyword, '%')))
            """)
    Page<CrawlerBook> searchBlacklistBooks(
            @Param("user") User user,
            @Param("status") CrawlerBook.DiscoveryStatus status,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            Pageable pageable);

    @Query("""
            select b.id as id, b.bookName as bookName, b.author as author, b.category as category,
                   b.site.siteName as siteName, library.id as libraryBookId,
                   category.id as libraryCategoryId, category.name as libraryCategoryName
            from CrawlerBook b
            left join b.libraryBook library on library.deletedAt is null
            left join library.category category
            where b.site.user = :user and b.id > :afterId
              and (:siteId is null or b.site.id = :siteId)
              and b.category is not null and trim(b.category) <> ''
            order by b.id
            """)
    List<CrawlerCategoryCleanupCandidate> findCategoryCleanupCandidates(
            @Param("user") User user, @Param("siteId") Long siteId,
            @Param("afterId") Long afterId, Pageable pageable);

    @Modifying
    @Query("update CrawlerBook b set b.category = null where b.id = :id "
            + "and b.site.user = :user and b.category = :originalCategory")
    int clearCategoryIfUnchanged(@Param("id") Long id, @Param("user") User user,
            @Param("originalCategory") String originalCategory);

    /** 为升级前已入库的采集书籍补齐来源网站名称。 */
    @Modifying
    @Query(value = """
            update books b
            set source_site_name = s.site_name
            from crawler_books cb
            join crawler_sites s on s.id = cb.site_id
            where cb.library_book_id = b.id
              and b.source_type = 'CRAWLER'
              and b.source_site_name is null
            """, nativeQuery = true)
    int backfillLibrarySourceSiteNames();

    Optional<CrawlerBook> findByIdAndSiteUser(Long id, User user);

    List<CrawlerBook> findTop2ByLibraryBookAndSiteUserOrderByIdAsc(Book libraryBook, User user);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from CrawlerBook b where b.id = :id and b.site.user = :user")
    Optional<CrawlerBook> findForLibraryImport(@Param("id") Long id, @Param("user") User user);

    /** 入库事务已回滚后单独保存失败状态，不修改已有书库关联。 */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @Modifying
    @Query("update CrawlerBook b set b.importStatus = :status "
            + "where b.id = :id and b.site.user = :user")
    int updateImportFailure(@Param("id") Long id, @Param("user") User user,
            @Param("status") CrawlerBook.ImportStatus status);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("update CrawlerBook b set b.libraryBook = :libraryBook, b.importStatus = :status "
            + "where b.id = :id and b.site.user = :user")
    int linkLibraryBook(@Param("id") Long id, @Param("user") User user,
            @Param("libraryBook") Book libraryBook, @Param("status") CrawlerBook.ImportStatus status);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("update CrawlerBook b set b.importStatus = "
            + "case when b.libraryBook is null then :unimportedStatus else :importedStatus end "
            + "where b.id = :id")
    int updateImportStatus(@Param("id") Long id,
            @Param("unimportedStatus") CrawlerBook.ImportStatus unimportedStatus,
            @Param("importedStatus") CrawlerBook.ImportStatus importedStatus);

    default int refreshImportStatus(Long id, CrawlerBook.ImportStatus unimportedStatus) {
        return updateImportStatus(id, unimportedStatus, CrawlerBook.ImportStatus.IMPORTED);
    }

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update CrawlerBook b set b.autoImportLibraryIds = :libraries, "
            + "b.autoImportEnabled = :enabled where b.id = :id and b.site.user = :user")
    int updateImportLibraries(@Param("id") Long id, @Param("user") User user,
            @Param("libraries") String libraries, @Param("enabled") boolean enabled);

    List<CrawlerBook> findByIdInAndSiteUser(Collection<Long> ids, User user);
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update CrawlerBook b set b.autoImportEnabled = :enabled, b.autoImportFormats = :formats "
            + "where b.id in :ids and b.site.user = :user")
    int updateAutoImport(@Param("ids") Collection<Long> ids, @Param("user") User user,
            @Param("enabled") boolean enabled, @Param("formats") String formats);
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update CrawlerBook b set b.favorite = :favorite where b.id = :id and b.site.user = :user")
    int updateFavorite(@Param("id") Long id, @Param("user") User user,
            @Param("favorite") boolean favorite);
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update CrawlerBook b set
                b.blacklistedAt = case when :blacklisted = true then
                    case when b.discoveryStatus = :status then b.blacklistedAt else :changedAt end
                    else null end,
                b.discoveryStatus = :status,
                b.updatedAt = :changedAt
            where b.id in :ids and b.site.user = :user
            """)
    int updateDiscoveryStatus(@Param("ids") Collection<Long> ids, @Param("user") User user,
            @Param("status") CrawlerBook.DiscoveryStatus status,
            @Param("blacklisted") boolean blacklisted,
            @Param("changedAt") java.time.LocalDateTime changedAt);

    Optional<CrawlerBook> findBySiteAndExternalBookId(CrawlerSite site, String externalBookId);
    Optional<CrawlerBook> findFirstBySiteOrderByLastCrawlTimeDesc(CrawlerSite site);
    Page<CrawlerBook> findBySiteUser(User user, Pageable pageable);
    @Query("""
            select distinct b.tags from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :discoveryStatus
              and b.crawlStatus <> :excludedStatus
              and (:siteId is null or b.site.id = :siteId)
            """)
    List<String> managedTagMetadata(@Param("user") User user,
            @Param("discoveryStatus") CrawlerBook.DiscoveryStatus discoveryStatus,
            @Param("excludedStatus") CrawlerBook.CrawlStatus excludedStatus,
            @Param("siteId") Long siteId);

    // Keep the sorting parameter bindable in the count query without filtering any status.
    @Query(value = """
            select b from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :discoveryStatus
              and b.crawlStatus <> :excludedCrawlStatus
              and (:siteId is null or b.site.id = :siteId)
              and (:crawlStatus is null or b.crawlStatus = :crawlStatus)
              and (:importStatus is null or b.importStatus = :importStatus)
              and (:chapterCountGreaterThan is null or b.chapterCount > :chapterCountGreaterThan)
              and (:favoriteOnly = false or b.favorite = true)
              and (:tag = '' or function('array_position',
                   function('regexp_split_to_array', trim(coalesce(b.tags, '')),
                            '[[:space:]]*[\\r\\n,，、]+[[:space:]]*'), :tag) is not null)
              and (:keyword = ''
                   or lower(b.bookName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.author, '')) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.tags, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.site.siteName) like lower(concat('%', :keyword, '%'))
                   or lower(b.externalBookId) like lower(concat('%', :keyword, '%')))
            order by case when b.crawlStatus in :runningStatuses then 0 else 1 end
            """, countQuery = """
            select count(b) from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :discoveryStatus
              and b.crawlStatus <> :excludedCrawlStatus
              and (:siteId is null or b.site.id = :siteId)
              and (:crawlStatus is null or b.crawlStatus = :crawlStatus)
              and (:importStatus is null or b.importStatus = :importStatus)
              and (:chapterCountGreaterThan is null or b.chapterCount > :chapterCountGreaterThan)
              and (:favoriteOnly = false or b.favorite = true)
              and (:tag = '' or function('array_position',
                   function('regexp_split_to_array', trim(coalesce(b.tags, '')),
                            '[[:space:]]*[\\r\\n,，、]+[[:space:]]*'), :tag) is not null)
              and (:keyword = ''
                   or lower(b.bookName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.author, '')) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.tags, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.site.siteName) like lower(concat('%', :keyword, '%'))
                   or lower(b.externalBookId) like lower(concat('%', :keyword, '%')))
              and (b.crawlStatus in :runningStatuses
                   or b.crawlStatus not in :runningStatuses or b.crawlStatus is null)
            """)
    Page<CrawlerBook> searchManagedBooks(
            @Param("user") User user,
            @Param("discoveryStatus") CrawlerBook.DiscoveryStatus discoveryStatus,
            @Param("excludedCrawlStatus") CrawlerBook.CrawlStatus excludedCrawlStatus,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("crawlStatus") CrawlerBook.CrawlStatus crawlStatus,
            @Param("importStatus") CrawlerBook.ImportStatus importStatus,
            @Param("favoriteOnly") boolean favoriteOnly,
            @Param("tag") String tag,
            @Param("chapterCountGreaterThan") Integer chapterCountGreaterThan,
            @Param("runningStatuses") Collection<CrawlerBook.CrawlStatus> runningStatuses,
            Pageable pageable);
    default Page<CrawlerBook> searchManagedBooks(
            User user, CrawlerBook.DiscoveryStatus discoveryStatus,
            CrawlerBook.CrawlStatus excludedCrawlStatus, String keyword, Long siteId,
            CrawlerBook.CrawlStatus crawlStatus, CrawlerBook.ImportStatus importStatus,
            Collection<CrawlerBook.CrawlStatus> runningStatuses, Pageable pageable) {
        return searchManagedBooks(user, discoveryStatus, excludedCrawlStatus, keyword, siteId,
                crawlStatus, importStatus, false, "", null, runningStatuses, pageable);
    }
    @Query("""
            select b from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :discoveryStatus
              and b.crawlStatus = :crawlStatus
              and (:siteId is null or b.site.id = :siteId)
              and (:favoriteOnly = false or b.favorite = true)
              and (:keyword = ''
                   or lower(b.bookName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.author, '')) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.tags, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.site.siteName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.discoveryPageName, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.externalBookId) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.latestChapter, '')) like lower(concat('%', :keyword, '%')))
            """)
    Page<CrawlerBook> searchDiscoveredBooks(
            @Param("user") User user,
            @Param("discoveryStatus") CrawlerBook.DiscoveryStatus discoveryStatus,
            @Param("crawlStatus") CrawlerBook.CrawlStatus crawlStatus,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("favoriteOnly") boolean favoriteOnly,
            Pageable pageable);
    @Query("""
            select b from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :discoveryStatus
              and b.crawlStatus = :crawlStatus
              and (:siteId is null or b.site.id = :siteId)
              and b.id not in :excludedIds
              and (:keyword = ''
                   or lower(b.bookName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.author, '')) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.tags, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.site.siteName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.discoveryPageName, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.externalBookId) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.latestChapter, '')) like lower(concat('%', :keyword, '%')))
            """)
    Page<CrawlerBook> searchDiscoveryCandidates(
            @Param("user") User user,
            @Param("discoveryStatus") CrawlerBook.DiscoveryStatus discoveryStatus,
            @Param("crawlStatus") CrawlerBook.CrawlStatus crawlStatus,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("excludedIds") Collection<Long> excludedIds,
            Pageable pageable);
    default Page<CrawlerBook> searchDiscoveredBooks(
            User user, CrawlerBook.DiscoveryStatus discoveryStatus,
            CrawlerBook.CrawlStatus crawlStatus, String keyword, Long siteId, Pageable pageable) {
        return searchDiscoveredBooks(user, discoveryStatus, crawlStatus, keyword, siteId, false, pageable);
    }
    @Query("""
            select b from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :discoveryStatus
              and b.crawlStatus = :crawlStatus
              and (:siteId is null or b.site.id = :siteId)
              and (:favoriteOnly = false or b.favorite = true)
              and (:category = '' or trim(b.category) = :category)
              and (:tag = '' or function('array_position',
                   function('regexp_split_to_array', trim(coalesce(b.tags, '')),
                            '[[:space:]]*[\\r\\n,，、]+[[:space:]]*'), :tag) is not null)
              and (:keyword = ''
                   or lower(b.bookName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.author, '')) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.tags, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.site.siteName) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.discoveryPageName, '')) like lower(concat('%', :keyword, '%'))
                   or lower(b.externalBookId) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(b.latestChapter, '')) like lower(concat('%', :keyword, '%')))
            """)
    Page<CrawlerBook> searchFilteredDiscoveredBooks(
            @Param("user") User user,
            @Param("discoveryStatus") CrawlerBook.DiscoveryStatus discoveryStatus,
            @Param("crawlStatus") CrawlerBook.CrawlStatus crawlStatus,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("favoriteOnly") boolean favoriteOnly,
            @Param("category") String category,
            @Param("tag") String tag,
            Pageable pageable);
    @Query("""
            select distinct b.category, b.tags from CrawlerBook b
            where b.site.user = :user
              and b.discoveryStatus = :discoveryStatus
              and b.crawlStatus = :crawlStatus
              and (:siteId is null or b.site.id = :siteId)
            """)
    List<Object[]> discoveryFilterMetadata(
            @Param("user") User user,
            @Param("discoveryStatus") CrawlerBook.DiscoveryStatus discoveryStatus,
            @Param("crawlStatus") CrawlerBook.CrawlStatus crawlStatus,
            @Param("siteId") Long siteId);

    @Query("""
            select lower(trim(b.bookName)) as normalizedTitle, b.id as recordId
            from CrawlerBook b
            where b.site.user = :user
              and lower(trim(b.bookName)) in :normalizedTitles
            """)
    List<BookTitleMatchProjection> findTitleMatchesByUser(
            @Param("user") User user,
            @Param("normalizedTitles") Collection<String> normalizedTitles);
    long countBySiteUser(User user);
    long countBySite(CrawlerSite site);
    boolean existsBySite(CrawlerSite site);
    List<CrawlerBook> findBySiteAndCrawlStatusIn(CrawlerSite site, Collection<CrawlerBook.CrawlStatus> statuses);
    long countBySiteUserAndCrawlStatus(User user, CrawlerBook.CrawlStatus status);
    long countBySiteUserAndImportStatus(User user, CrawlerBook.ImportStatus status);
    @Query("select count(b) from CrawlerBook b where b.site.user = :user and b.createdAt >= :start")
    long countCreatedSince(@Param("user") User user, @Param("start") java.time.LocalDateTime start);
    @Query("""
            select cast(b.createdAt as LocalDate), count(b)
            from CrawlerBook b
            where b.site.user = :user and b.createdAt >= :start
            group by cast(b.createdAt as LocalDate)
            order by cast(b.createdAt as LocalDate)
            """)
    List<Object[]> countCreatedByDay(@Param("user") User user,
            @Param("start") java.time.LocalDateTime start);
    @Query("""
            select cast(b.lastCrawlTime as LocalDate), count(b)
            from CrawlerBook b
            where b.site.user = :user and b.crawlStatus = :completedStatus
              and b.lastCrawlTime >= :start
            group by cast(b.lastCrawlTime as LocalDate)
            order by cast(b.lastCrawlTime as LocalDate)
            """)
    List<Object[]> countSuccessfullyCrawledByDay(@Param("user") User user,
            @Param("start") java.time.LocalDateTime start,
            @Param("completedStatus") CrawlerBook.CrawlStatus completedStatus);
    @Query("""
            select b.site.id, b.site.siteName, count(b)
            from CrawlerBook b
            where b.site.user = :user and b.createdAt >= :start
            group by b.site.id, b.site.siteName
            """)
    List<Object[]> countCreatedBySite(@Param("user") User user,
            @Param("start") java.time.LocalDateTime start);
}
