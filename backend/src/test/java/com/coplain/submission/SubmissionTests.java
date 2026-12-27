package com.coplain.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SubmissionTests {

    private static final Instant SUBMITTED_AT = Instant.parse("2026-12-27T06:00:00Z");
    private static final SubmissionFile MAIN = new SubmissionFile("Main.java", "class Main {}\n");

    @Test
    void preservesSubmittedSourceWhenEditorFilesChange() {
        List<SubmissionFile> editorFiles = new ArrayList<>(List.of(MAIN));
        Submission submission = submit(editorFiles);

        editorFiles.set(0, new SubmissionFile("Main.java", "class Main { int changed; }"));
        editorFiles.clear();

        assertEquals(List.of(MAIN), submission.files());
        assertEquals(SUBMITTED_AT, submission.submittedAt());
        assertThrows(UnsupportedOperationException.class, () -> submission.files().clear());
        assertFalse(submission.toString().contains(MAIN.content()));
    }

    @Test
    void preservesFileOrderAndDistinguishesSameNameInDifferentDirectories() {
        SubmissionFile other = new SubmissionFile("src/Main.java", "package src;\nclass Main {}");
        Submission submission = submit(List.of(other, MAIN));

        assertEquals(List.of(other, MAIN), submission.files());
    }

    @Test
    void rejectsDuplicatePathsEvenWhenContentsDiffer() {
        SubmissionFile other = new SubmissionFile("Main.java", "class Other {}");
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
                new SubmissionFile(first, "class A {}"),
                new SubmissionFile(second, "class B {}"));

        assertThrows(IllegalArgumentException.class, () -> submit(files));
    }

    @Test
    void allowsSharedDirectoriesAndSimilarPathPrefixes() {
        List<SubmissionFile> files = List.of(
                new SubmissionFile("src", "example"),
                new SubmissionFile("src2/Main.java", "class Main {}"),
                new SubmissionFile("src2/Helper.java", "class Helper {}"));

        assertEquals(files, submit(files).files());
    }

    @Test
    void rejectsSingleEmptyFile() {
        SubmissionFile empty = new SubmissionFile("Main.java", "");
        assertThrows(IllegalArgumentException.class, () -> submit(List.of(empty)));
    }

    @Test
    void rejectsSubmissionWhenAllFilesAreBlank() {
        List<SubmissionFile> files = List.of(
                new SubmissionFile("Main.java", "  \t\r\n"),
                new SubmissionFile("Helper.java", ""));

        assertThrows(IllegalArgumentException.class, () -> submit(files));
    }

    @Test
    void preservesEmptyAndWhitespaceFilesAlongsideSourceCode() {
        List<SubmissionFile> files = List.of(
                new SubmissionFile("Empty.java", ""),
                new SubmissionFile("Whitespace.java", " \t\r\n"),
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
                () -> new Submission(id, problemId, userId, Language.JAVA, SUBMITTED_AT, List.of(MAIN)));
    }

    @Test
    void requiresLanguageAndSubmissionTime() {
        assertThrows(NullPointerException.class,
                () -> new Submission(1, 2, 3, null, SUBMITTED_AT, List.of(MAIN)));
        assertThrows(NullPointerException.class,
                () -> new Submission(1, 2, 3, Language.JAVA, null, List.of(MAIN)));
    }

    private Submission submit(List<SubmissionFile> files) {
        return new Submission(1, 2, 3, Language.JAVA, SUBMITTED_AT, files);
    }
}
