package com.coplain.problem;

import java.util.List;

public record ProblemDetailResponse(
        long id, String title, Problem.Format format, Problem.Difficulty difficulty, Details details
) {
    public record Details(
            String description,
            List<String> constraints,
            String inputFormat,
            String outputFormat,
            List<Example> examples
    ) {}

    public record Example(String input, String output) {}

    static ProblemDetailResponse from(Problem problem) {
        Problem.Details details = problem.details();
        List<Example> examples = details.examples().stream()
                .map(example -> new Example(example.input(), example.output()))
                .toList();
        return new ProblemDetailResponse(
                problem.id(), problem.title(), problem.format(), problem.difficulty(),
                new Details(details.description(), details.constraints(), details.inputFormat(),
                        details.outputFormat(), examples));
    }
}
