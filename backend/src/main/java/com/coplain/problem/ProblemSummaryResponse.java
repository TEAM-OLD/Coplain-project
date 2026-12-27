package com.coplain.problem;

public record ProblemSummaryResponse(long id, String title, Problem.Format format, Problem.Difficulty difficulty) {
    static ProblemSummaryResponse from(Problem problem) {
        return new ProblemSummaryResponse(problem.id(), problem.title(), problem.format(), problem.difficulty());
    }
}
