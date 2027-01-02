package com.coplain.submission;

import com.coplain.problem.Problem;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

@Component
public class SubmissionFactory {
    private final long maxAlgorithmFileBytes;

    public SubmissionFactory(@Value("${coplain.submission.max-algorithm-file-size:100KB}") DataSize maxSize) {
        if (maxSize.toBytes() <= 0) {
            throw new IllegalArgumentException("알고리즘형 파일 크기 제한은 양수여야 합니다.");
        }
        maxAlgorithmFileBytes = maxSize.toBytes();
    }

    // 새 제출에는 서버가 조회한 문제와 풀이 시작 당시의 설정을 사용한다.
    public Submission forProblem(
            long id, Problem problem, long userId, Instant startedAt, Instant submittedAt,
            boolean timeLimitEnabledAtStart, List<SubmissionFile> files
    ) {
        Integer timeLimitSeconds = timeLimitEnabledAtStart ? limitInSeconds(problem.difficulty()) : null;
        Submission submission = new Submission(id, problem.id(), userId, startedAt, submittedAt, timeLimitSeconds, files);
        if (problem.format() == Problem.Format.ALGORITHM) {
            validateAlgorithmFiles(submission.files());
        }
        return submission;
    }

    private void validateAlgorithmFiles(List<SubmissionFile> files) {
        if (files.size() != 1) {
            throw new IllegalArgumentException("알고리즘형은 파일을 한 개만 제출할 수 있습니다.");
        }
        SubmissionFile file = files.getFirst();
        if (file.language() == null) {
            throw new IllegalArgumentException("알고리즘형은 지원하는 언어의 코드 파일이 필요합니다.");
        }
        if (file.content().getBytes(StandardCharsets.UTF_8).length > maxAlgorithmFileBytes) {
            throw new IllegalArgumentException("알고리즘형 파일 크기 제한을 초과했습니다.");
        }
    }

    private static int limitInSeconds(Problem.Difficulty difficulty) {
        return switch (difficulty) {
            case BASIC -> 30 * 60;
            case STANDARD -> 60 * 60;
        };
    }
}
