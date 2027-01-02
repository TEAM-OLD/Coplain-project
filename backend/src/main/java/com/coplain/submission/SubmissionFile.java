package com.coplain.submission;

import java.util.Objects;

// 지원하지 않는 파일은 language를 null로 두고 원본만 보관한다.
public record SubmissionFile(String path, Language language, String content) {

    public SubmissionFile {
        // 면접에서 같은 파일을 참조할 수 있도록 OS와 무관하게 '/'로 구분한 상대경로를 사용한다.
        if (path == null || path.isBlank() || path.contains("\\")
                || path.matches("[A-Za-z]:.*") || path.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("제출 파일에는 유효한 상대경로가 필요합니다.");
        }
        for (String part : path.split("/", -1)) {
            if (part.isBlank() || part.equals(".") || part.equals("..")) {
                throw new IllegalArgumentException("제출 파일 경로에 빈 구간이나 상대 이동을 사용할 수 없습니다.");
            }
        }
        Objects.requireNonNull(content, "제출 파일 내용이 필요합니다.");
    }

    // record의 기본 문자열 표현에 사용자 코드가 포함되지 않도록 한다.
    @Override
    public String toString() {
        return "SubmissionFile[내용 비공개]";
    }
}
