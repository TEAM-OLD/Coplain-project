package com.coplain.submission;

import com.coplain.problem.Problem;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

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

    // 새 제출에는 서버가 조회한 문제와 풀이 시작 당시의 설정을 사용한다.
    public static Submission forProblem(
            long id, Problem problem, long userId, Instant startedAt, Instant submittedAt,
            boolean timeLimitEnabledAtStart, List<SubmissionFile> files
    ) {
        Integer timeLimitSeconds = timeLimitEnabledAtStart ? limitInSeconds(problem.difficulty()) : null;
        Submission submission = new Submission(id, problem.id(), userId, startedAt, submittedAt, timeLimitSeconds, files);
        if (problem.format() == Problem.Format.ALGORITHM && submission.files().size() != 1) {
            throw new IllegalArgumentException("알고리즘형은 파일을 한 개만 제출할 수 있습니다.");
        }
        return submission;
    }

    private static int limitInSeconds(Problem.Difficulty difficulty) {
        return switch (difficulty) {
            case BASIC -> 30 * 60;
            case STANDARD -> 60 * 60;
        };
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
