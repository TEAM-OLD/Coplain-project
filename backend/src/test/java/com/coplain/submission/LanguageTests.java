package com.coplain.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LanguageTests {

    @ParameterizedTest
    @CsvSource({"python, PYTHON", "java, JAVA", "cpp, CPP", "javascript, JAVASCRIPT"})
    void matchesTeamLanguageCodes(String code, Language language) {
        assertEquals(language, Language.fromCode(code));
        assertEquals(code, language.code());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"JAVA", "Java", "C++", "js", "kotlin"})
    void rejectsUnknownCodesAndDisplayNames(String code) {
        assertThrows(IllegalArgumentException.class, () -> Language.fromCode(code));
    }
}
