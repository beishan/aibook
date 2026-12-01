package com.aibook.dto.backup;

import com.aibook.model.entity.BackupExecution;
import java.time.Duration;
import java.time.LocalDateTime;

public record BackupExecutionView(
        Long id,
        Long taskId,
        String taskName,
        String status,
        String contents,
        String details,
        String currentStage,
        Integer progressPercent,
        String progressDetail,
        String outputPath,
        String errorMessage,
        Long fileSizeBytes,
        Long fileCount,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        String executionStatus,
        LocalDateTime deletedAt,
        String deletionReason,
        Long durationMillis) {

    public static BackupExecutionView from(BackupExecution execution) {
        String executionStatus = execution.getCancelledAt() != null ? "CANCELLED" : execution.getStatus().name();
        return new BackupExecutionView(
                execution.getId(), execution.getTaskId(), execution.getTaskName(),
                execution.getDeletionReason() != null ? "DELETED" : executionStatus,
                execution.getContents(), execution.getDetails(),
                execution.getCurrentStage(), execution.getProgressPercent(),
                execution.getProgressDetail(),
                execution.getOutputPath(), execution.getErrorMessage(),
                execution.getFileSizeBytes(), execution.getFileCount(),
                execution.getStartedAt(), execution.getFinishedAt(),
                executionStatus, execution.getDeletedAt(), execution.getDeletionReason(),
                durationMillis(execution));
    }

    private static Long durationMillis(BackupExecution execution) {
        LocalDateTime started = execution.getStartedAt();
        LocalDateTime finished = execution.getFinishedAt();
        if (started == null || finished == null || finished.isBefore(started)) {
            return null;
        }
        return Duration.between(started, finished).toMillis();
    }
}
