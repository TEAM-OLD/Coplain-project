package com.coplain.problem;

import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/problems")
public class ProblemController {

    private final ProblemService problemService;

    public ProblemController(ProblemService problemService) {
        this.problemService = problemService;
    }

    @GetMapping
    public List<ProblemSummaryResponse> list(@RequestParam MultiValueMap<String, String> filters) {
        return findProblems(filters).stream()
                .map(ProblemSummaryResponse::from)
                .toList();
    }

    private List<Problem> findProblems(MultiValueMap<String, String> filters) {
        if (filters.isEmpty()) {
            return problemService.findAll();
        }
        if (!filters.keySet().equals(Set.of("format", "difficulty"))
                || filters.values().stream().anyMatch(values -> values.size() != 1 || values.getFirst() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "형식과 난이도만 각각 한 번씩 지정해야 합니다.");
        }

        Problem.Format selectedFormat;
        Problem.Difficulty selectedDifficulty;
        try {
            selectedFormat = Problem.Format.valueOf(filters.getFirst("format"));
            selectedDifficulty = Problem.Difficulty.valueOf(filters.getFirst("difficulty"));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "문제 형식 또는 난이도가 올바르지 않습니다.");
        }
        return problemService.findByFormatAndDifficulty(selectedFormat, selectedDifficulty);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProblemDetailResponse> detail(@PathVariable String id) {
        long problemId = parseProblemId(id);
        return ResponseEntity.of(problemService.findById(problemId).map(ProblemDetailResponse::from));
    }

    private static long parseProblemId(String id) {
        // Spring의 숫자 변환은 0x1도 허용하므로 변환 전에 URL의 표기를 확인한다.
        if (!id.matches("[0-9]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "문제 번호에는 숫자 0~9만 사용할 수 있습니다.");
        }
        long problemId;
        try {
            problemId = Long.parseLong(id);
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "문제 번호가 허용 범위를 초과했습니다.");
        }
        if (problemId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "문제 번호는 양수여야 합니다.");
        }
        return problemId;
    }
}
