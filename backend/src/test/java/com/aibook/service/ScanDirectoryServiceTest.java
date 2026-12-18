package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.OperationLog;
import com.aibook.model.entity.ScanDirectory;
import com.aibook.model.entity.User;
import com.aibook.repository.BookScanSourceRepository;
import com.aibook.repository.ScanDirectoryBookCountProjection;
import com.aibook.repository.ScanDirectoryRepository;
import java.util.Optional;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScanDirectoryServiceTest {

    @Test
    void createsDirectoryWithSelectedStrategyAndDefaultsForOlderClients() {
        User user = User.builder().id(1L).username("reader").build();
        ScanDirectoryRepository repository = mock(ScanDirectoryRepository.class);
        when(repository.save(any(ScanDirectory.class))).thenAnswer(call -> call.getArgument(0));
        ScanDirectoryService service = new ScanDirectoryService(
                repository,
                mock(FileScannerService.class),
                mock(CategoryService.class),
                mock(BookScanSourceRepository.class),
                mock(OperationLogService.class));

        ScanDirectory audio = service.addDirectory(user, "/audio", null, "AUDIO", " 听书 ");
        assertThat(audio.getContentType()).isEqualTo("AUDIO");
        assertThat(audio.getAlias()).isEqualTo("听书");
        assertThat(audio.displayWithPath()).isEqualTo("听书（/audio）");
        assertThat(service.addDirectory(user, "/mixed", null, "MIXED", null).getContentType())
                .isEqualTo("MIXED");
        assertThat(service.addDirectory(user, "/books", null, null, null).getContentType())
                .isEqualTo("EBOOK");
        assertThatThrownBy(() -> service.addDirectory(user, "/invalid", null, "INVALID", null))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).existsByUserAndPath(user, "/invalid");
    }

    @Test
    void changesOnlyTheOwnedDirectoryAliasAndAllowsClearingIt() {
        User user = User.builder().id(1L).build();
        ScanDirectory directory = ScanDirectory.builder().id(2L).user(user).path("/books").build();
        var repository = mock(ScanDirectoryRepository.class);
        when(repository.findByIdAndUser(2L, user)).thenReturn(Optional.of(directory));
        when(repository.save(directory)).thenReturn(directory);
        var service = new ScanDirectoryService(repository, mock(FileScannerService.class),
                mock(CategoryService.class), mock(BookScanSourceRepository.class),
                mock(OperationLogService.class));

        assertThat(service.updateAlias(2L, " 书房 ", user).getAlias()).isEqualTo("书房");
        assertThatThrownBy(() -> service.updateAlias(2L, "书".repeat(61), user))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateAlias(2L, "换\n行", user))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateAlias(2L, "新名称", User.builder().id(9L).build()))
                .isInstanceOf(com.aibook.exception.ResourceNotFoundException.class);
        assertThat(directory.getAlias()).isEqualTo("书房");
        assertThat(service.updateAlias(2L, "  ", user).getAlias()).isNull();
        assertThat(directory.displayWithPath()).isEqualTo("/books");
        assertThat(directory.getPath()).isEqualTo("/books");
    }

    @Test
    void updatesLibraryVisibilityIndependentlyAndIdempotently() {
        User user = User.builder().id(1L).username("reader").build();
        ScanDirectory directory = ScanDirectory.builder()
                .id(2L)
                .path("/books/fiction")
                .user(user)
                .enabled(true)
                .libraryVisible(true)
                .build();
        ScanDirectoryRepository directoryRepository = mock(ScanDirectoryRepository.class);
        OperationLogService operationLogService = mock(OperationLogService.class);
        when(directoryRepository.findByIdAndUser(2L, user)).thenReturn(Optional.of(directory));
        when(directoryRepository.save(directory)).thenReturn(directory);

        ScanDirectoryService service = new ScanDirectoryService(
                directoryRepository,
                mock(FileScannerService.class),
                mock(CategoryService.class),
                mock(BookScanSourceRepository.class),
                operationLogService);

        ScanDirectory hidden = service.updateLibraryVisibility(2L, false, user);
        assertThat(hidden.getLibraryVisible()).isFalse();
        assertThat(hidden.getEnabled()).isTrue();
        verify(operationLogService).record(
                user,
                OperationLog.Action.UPDATE_SCAN_DIRECTORY_VISIBILITY,
                null,
                "书库隐藏扫描目录",
                "/books/fiction");

        service.updateLibraryVisibility(2L, false, user);
        verify(operationLogService).record(
                user,
                OperationLog.Action.UPDATE_SCAN_DIRECTORY_VISIBILITY,
                null,
                "书库隐藏扫描目录",
                "/books/fiction");
        verify(directoryRepository, never()).delete(directory);
    }

    @Test
    void returnsCurrentGroupedSourceCountsInsteadOfCachedScanResult() {
        User user = User.builder().id(1L).username("reader").build();
        ScanDirectory first = ScanDirectory.builder()
                .id(2L).path("/books/fiction").user(user).bookCount(44).build();
        ScanDirectory second = ScanDirectory.builder()
                .id(3L).path("/books/tech").user(user).bookCount(12).build();
        ScanDirectoryRepository directoryRepository = mock(ScanDirectoryRepository.class);
        BookScanSourceRepository sourceRepository = mock(BookScanSourceRepository.class);
        ScanDirectoryBookCountProjection firstCount = mock(ScanDirectoryBookCountProjection.class);
        when(firstCount.getScanDirectoryId()).thenReturn(2L);
        when(firstCount.getBookCount()).thenReturn(67L);
        when(directoryRepository.findByUser(user)).thenReturn(List.of(first, second));
        when(sourceRepository.countDistinctActiveBooksByDirectoryAndUser(user))
                .thenReturn(List.of(firstCount));

        ScanDirectoryService service = new ScanDirectoryService(
                directoryRepository,
                mock(FileScannerService.class),
                mock(CategoryService.class),
                sourceRepository,
                mock(OperationLogService.class));

        List<ScanDirectory> directories = service.getAllDirectories(user);

        assertThat(directories).containsExactly(first, second);
        assertThat(first.getBookCount()).isEqualTo(67);
        assertThat(second.getBookCount()).isZero();
        verify(sourceRepository).countDistinctActiveBooksByDirectoryAndUser(user);
    }
}
