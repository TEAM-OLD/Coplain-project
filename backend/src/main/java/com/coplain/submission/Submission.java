package com.coplain.submission;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// 저장된 제출 원본을 표현한다. 새 제출의 형식별 규칙은 SubmissionFactory에서 검증한다.
public record Submission(
        long id,
        long problemId,
        long userId,
        Instant startedAt,
        Instant submittedAt,
        Integer timeLimitSeconds,
        List<SubmissionFile> files
) {
    public Submission {
        if (id <= 0 || problemId <= 0 || userId <= 0) {
            throw new IllegalArgumentException("제출, 문제, 사용자 ID는 양수여야 합니다.");
        }
        Objects.requireNonNull(startedAt, "풀이 시작 시각이 필요합니다.");
        Objects.requireNonNull(submittedAt, "제출 시각이 필요합니다.");
        if (submittedAt.isBefore(startedAt)) {
            throw new IllegalArgumentException("제출 시각은 풀이 시작 시각보다 빠를 수 없습니다.");
        }
        if (timeLimitSeconds != null && timeLimitSeconds <= 0) {
            throw new IllegalArgumentException("제한시간은 양수여야 합니다.");
        }

        files = List.copyOf(files);
        if (files.isEmpty()) {
            throw new IllegalArgumentException("제출 파일이 하나 이상 필요합니다.");
        }
        if (files.stream().allMatch(file -> file.content().isBlank())) {
            throw new IllegalArgumentException("모든 제출 파일의 내용이 비어 있습니다.");
        }
        validatePaths(files);
    }

    public List<SubmissionFile> analyzableFiles() {
        return files.stream().filter(file -> file.language() != null).toList();
    }

    private static void validatePaths(List<SubmissionFile> files) {
        Set<String> paths = new HashSet<>();
        for (SubmissionFile file : files) {
            if (!paths.add(file.path())) {
                throw new IllegalArgumentException("제출 파일 경로가 중복되었습니다.");
            }
        }

        // 입력 순서와 관계없이 각 상위 디렉터리가 파일로도 제출됐는지 확인한다.
        for (String path : paths) {
            int slash = path.indexOf('/');
            while (slash >= 0) {
                if (paths.contains(path.substring(0, slash))) {
                    throw new IllegalArgumentException("같은 경로를 파일과 디렉터리로 함께 사용할 수 없습니다.");
                }
                slash = path.indexOf('/', slash + 1);
            }
        }
    }

    @Override
    public String toString() {
        return "Submission[id=" + id + ", problemId=" + problemId + ", fileCount=" + files.size() + "]";
    }
}
