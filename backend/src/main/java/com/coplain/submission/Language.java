package com.coplain.submission;

public enum Language {
    PYTHON("python"),
    JAVA("java"),
    CPP("cpp"),
    JAVASCRIPT("javascript");

    private final String code;

    Language(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Language fromCode(String code) {
        for (Language language : values()) {
            if (language.code.equals(code)) {
                return language;
            }
        }
        throw new IllegalArgumentException("지원하지 않는 제출 언어입니다.");
    }
}
