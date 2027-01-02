package com.coplain.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.coplain.problem.Problem;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.util.unit.DataSize;

class SubmissionTests {

    private final SubmissionFactory factory = new SubmissionFactory(DataSize.ofKilobytes(100));

    private static final Instant STARTED_AT = Instant.parse("2026-12-27T05:30:00Z");
    private static final Instant SUBMITTED_AT = Instant.parse("2026-12-27T06:00:00Z");
    private static final SubmissionFile MAIN = new SubmissionFile("Main.java", Language.JAVA, "class Main {}\n");

    @Test
    void preservesSubmittedSourceWhenEditorFilesChange() {
        List<SubmissionFile> editorFiles = new ArrayList<>(List.of(MAIN));
        Submission submission = submit(editorFiles);

        editorFiles.set(0, new SubmissionFile("Main.java", Language.JAVA, "class Main { int changed; }"));
        editorFiles.clear();

        assertEquals(List.of(MAIN), submission.files());
        assertEquals(STARTED_AT, submission.startedAt());
        assertEquals(SUBMITTED_AT, submission.submittedAt());
        assertThrows(UnsupportedOperationException.class, () -> submission.files().clear());
        assertFalse(submission.toString().contains(MAIN.content()));
    }

    @Test
    void preservesFileOrderAndDistinguishesSameNameInDifferentDirectories() {
        SubmissionFile other = new SubmissionFile("src/Main.java", Language.JAVA, "package src;\nclass Main {}");
        Submission submission = submit(List.of(other, MAIN));

        assertEquals(List.of(other, MAIN), submission.files());
    }

    @Test
    void rejectsDuplicatePathsEvenWhenContentsDiffer() {
        SubmissionFile other = new SubmissionFile("Main.java", Language.JAVA, "class Other {}");
        assertThrows(IllegalArgumentException.class, () -> submit(List.of(MAIN, other)));
    }

    @ParameterizedTest
    @CsvSource({
            "src, src/Main.java",
            "src/Main.java, src",
            "src, src/app/Main.java",
            "src/app/Main.java, src/app"
    })
    void rejectsFileUsedAsDirectoryRegardlessOfOrder(String first, String second) {
        List<SubmissionFile> files = List.of(
                new SubmissionFile(first, Language.JAVA, "class A {}"),
                new SubmissionFile(second, Language.JAVA, "class B {}"));

        assertThrows(IllegalArgumentException.class, () -> submit(files));
    }

    @Test
    void allowsSharedDirectoriesAndSimilarPathPrefixes() {
        List<SubmissionFile> files = List.of(
                new SubmissionFile("src", null, "example"),
                new SubmissionFile("src2/Main.java", Language.JAVA, "class Main {}"),
                new SubmissionFile("src2/Helper.java", Language.JAVA, "class Helper {}"));

        assertEquals(files, submit(files).files());
    }

    @Test
    void rejectsSingleEmptyFile() {
        SubmissionFile empty = new SubmissionFile("Main.java", Language.JAVA, "");
        assertThrows(IllegalArgumentException.class, () -> submit(List.of(empty)));
    }

    @Test
    void rejectsSubmissionWhenAllFilesAreBlank() {
        List<SubmissionFile> files = List.of(
                new SubmissionFile("Main.java", Language.JAVA, "  \t\r\n"),
                new SubmissionFile("Helper.java", Language.JAVA, ""));

        assertThrows(IllegalArgumentException.class, () -> submit(files));
    }

    @Test
    void preservesEmptyAndWhitespaceFilesAlongsideSourceCode() {
        List<SubmissionFile> files = List.of(
                new SubmissionFile("Empty.java", Language.JAVA, ""),
                new SubmissionFile("Whitespace.java", Language.JAVA, " \t\r\n"),
                MAIN);

        assertEquals(files, submit(files).files());
    }

    @Test
    void requiresAtLeastOneFileAndRejectsNullEntries() {
        assertThrows(IllegalArgumentException.class, () -> submit(List.of()));
        assertThrows(NullPointerException.class, () -> submit(null));
        assertThrows(NullPointerException.class, () -> submit(Arrays.asList(MAIN, null)));
    }

    @ParameterizedTest
    @CsvSource({"0, 1, 1", "1, -1, 1", "1, 1, 0"})
    void rejectsNonPositiveIds(long id, long problemId, long userId) {
        assertThrows(IllegalArgumentException.class,
                () -> new Submission(id, problemId, userId, STARTED_AT, SUBMITTED_AT, null, List.of(MAIN)));
    }

    @Test
    void keepsAllAssignmentFilesButOnlyAnalyzesSupportedLanguages() {
        Problem problem = problem(Problem.Format.ASSIGNMENT, Problem.Difficulty.STANDARD);
        SubmissionFile helper = new SubmissionFile("helper.py", Language.PYTHON, "print(1)");
        SubmissionFile config = new SubmissionFile("config.json", null, "{}");
        List<SubmissionFile> files = List.of(MAIN, config, helper);

        Submission submission = factory.forProblem(1, problem, 3, STARTED_AT, SUBMITTED_AT, true, files);

        assertEquals(problem.id(), submission.problemId());
        assertEquals(files, submission.files());
        assertEquals(List.of(MAIN, helper), submission.analyzableFiles());
    }

    @Test
    void requiresExactlyOneFileForAlgorithmProblems() {
        Problem problem = problem(Problem.Format.ALGORITHM, Problem.Difficulty.BASIC);
        SubmissionFile helper = new SubmissionFile("Helper.java", Language.JAVA, "class Helper {}");

        assertThrows(IllegalArgumentException.class, () -> factory.forProblem(
                1, problem, 3, STARTED_AT, SUBMITTED_AT, true, List.of(MAIN, helper)));
    }

    @Test
    void rejectsUnsupportedAlgorithmFile() {
        Problem problem = problem(Problem.Format.ALGORITHM, Problem.Difficulty.BASIC);
        SubmissionFile config = new SubmissionFile("config.json", null, "{}");

        assertThrows(IllegalArgumentException.class, () -> factory.forProblem(
                1, problem, 3, STARTED_AT, SUBMITTED_AT, false, List.of(config)));
    }

    @Test
    void checksAlgorithmFileSizeInUtf8BytesIncludingTheBoundary() {
        Problem problem = problem(Problem.Format.ALGORITHM, Problem.Difficulty.STANDARD);
        String source = "가".repeat(34133) + "a"; // UTF-8로 102,400바이트
        SubmissionFile exact = new SubmissionFile("main.py", Language.PYTHON, source);
        SubmissionFile over = new SubmissionFile("main.py", Language.PYTHON, source + "b");

        assertEquals(List.of(exact), factory.forProblem(
                1, problem, 3, STARTED_AT, SUBMITTED_AT, true, List.of(exact)).files());
        assertThrows(IllegalArgumentException.class, () -> factory.forProblem(
                1, problem, 3, STARTED_AT, SUBMITTED_AT, true, List.of(over)));
    }

    @Test
    void usesConfiguredSizeOnlyForAlgorithmProblems() {
        SubmissionFactory small = new SubmissionFactory(DataSize.ofBytes(1));
        assertThrows(IllegalArgumentException.class, () -> small.forProblem(
                1, problem(Problem.Format.ALGORITHM, Problem.Difficulty.BASIC), 3,
                STARTED_AT, SUBMITTED_AT, false, List.of(MAIN)));
        Submission assignment = small.forProblem(1, problem(Problem.Format.ASSIGNMENT, Problem.Difficulty.BASIC),
                3, STARTED_AT, SUBMITTED_AT, false, List.of(MAIN));

        assertEquals(List.of(MAIN), assignment.files());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveFileSizeLimits(int bytes) {
        assertThrows(IllegalArgumentException.class, () -> new SubmissionFactory(DataSize.ofBytes(bytes)));
    }

    @ParameterizedTest
    @CsvSource({
            "ALGORITHM, BASIC, 1800",
            "ALGORITHM, STANDARD, 3600",
            "ASSIGNMENT, BASIC, 1800",
            "ASSIGNMENT, STANDARD, 3600"
    })
    void appliesLimitByDifficultyRegardlessOfFormat(Problem.Format format, Problem.Difficulty difficulty, int seconds) {
        Submission submission = factory.forProblem(
                1, problem(format, difficulty), 3, STARTED_AT, SUBMITTED_AT, true, List.of(MAIN));

        assertEquals(seconds, submission.timeLimitSeconds());
    }

    @Test
    void allowsDisablingTimeLimit() {
        Problem problem = problem(Problem.Format.ALGORITHM, Problem.Difficulty.STANDARD);
        Submission submission = factory.forProblem(1, problem, 3, STARTED_AT, STARTED_AT, false, List.of(MAIN));

        assertNull(submission.timeLimitSeconds());
    }

    @Test
    void requiresStartAndSubmissionTimes() {
        assertThrows(NullPointerException.class,
                () -> new Submission(1, 2, 3, null, SUBMITTED_AT, null, List.of(MAIN)));
        assertThrows(NullPointerException.class,
                () -> new Submission(1, 2, 3, STARTED_AT, null, null, List.of(MAIN)));
    }

    @Test
    void rejectsSubmissionBeforeStart() {
        assertThrows(IllegalArgumentException.class,
                () -> new Submission(1, 2, 3, STARTED_AT, STARTED_AT.minusNanos(1), null, List.of(MAIN)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveTimeLimits(int seconds) {
        assertThrows(IllegalArgumentException.class,
                () -> new Submission(1, 2, 3, STARTED_AT, SUBMITTED_AT, seconds, List.of(MAIN)));
    }

    private Problem problem(Problem.Format format, Problem.Difficulty difficulty) {
        Problem.Details details = new Problem.Details("설명", List.of(), "입력", "출력", List.of());
        return new Problem(2, "문제", format, difficulty, details);
    }

    private Submission submit(List<SubmissionFile> files) {
        return new Submission(1, 2, 3, STARTED_AT, SUBMITTED_AT, null, files);
    }
}
