package com.coplain.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SubmissionFileTests {

    @Test
    void preservesRelativePathAndSourceIncludingLastBlankLine() {
        String source = "\t// 한글 주석  \r\n  class Main {}\r\n\r\n";

        SubmissionFile file = new SubmissionFile("src/풀이/Main.java", Language.JAVA, source);

        assertEquals("src/풀이/Main.java", file.path());
        assertEquals(Language.JAVA, file.language());
        assertEquals(source, file.content());
        assertFalse(file.toString().contains("한글 주석"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "  ", "/Main.java", "C:/Main.java", "C:\\src\\Main.java", "src\\Main.java",
            ".", "..", "./Main.java", "../Main.java", "src/../Main.java", "src/./Main.java",
            "src//Main.java", "src/", "src/\0Main.java", "Main\n.java"
    })
    void rejectsInvalidRelativePaths(String path) {
        assertThrows(IllegalArgumentException.class, () -> new SubmissionFile(path, Language.JAVA, "class Main {}"));
    }

    @Test
    void rejectsNullContent() {
        assertThrows(NullPointerException.class, () -> new SubmissionFile("Main.java", Language.JAVA, null));
    }
}
