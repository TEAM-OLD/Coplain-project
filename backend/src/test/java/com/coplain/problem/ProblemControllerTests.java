package com.coplain.problem;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.json.JsonCompareMode.STRICT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import com.coplain.problem.Problem.Difficulty;
import com.coplain.problem.Problem.Format;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProblemController.class)
class ProblemControllerTests {

    private static final Problem.Details DETAILS = new Problem.Details(
            "두 수를 더하세요.", List.of("두 수는 양수입니다."), "정수 두 개", "합",
            List.of(new Problem.Example("1 2", "3\n")));
    private static final Problem ADD = new Problem(7L, "덧셈", Format.ALGORITHM, Difficulty.BASIC, DETAILS);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProblemService problemService;

    @Test
    void listsOnlySummariesInCatalogOrder() throws Exception {
        Problem other = new Problem(2L, "메모", Format.ASSIGNMENT, Difficulty.STANDARD, DETAILS);
        given(problemService.findAll()).willReturn(List.of(ADD, other));

        mvc.perform(get("/api/problems"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [
                          {"id":7,"title":"덧셈","format":"ALGORITHM","difficulty":"BASIC"},
                          {"id":2,"title":"메모","format":"ASSIGNMENT","difficulty":"STANDARD"}
                        ]
                        """, STRICT));
    }

    @Test
    void filtersByFormatAndDifficultyTogether() throws Exception {
        given(problemService.findByFormatAndDifficulty(Format.ALGORITHM, Difficulty.BASIC))
                .willReturn(List.of(ADD));

        mvc.perform(get("/api/problems?format=ALGORITHM&difficulty=BASIC"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":7,"title":"덧셈","format":"ALGORITHM","difficulty":"BASIC"}]
                        """, STRICT));
    }

    @Test
    void returnsEmptyArrayWhenNoProblemMatches() throws Exception {
        mvc.perform(get("/api/problems?format=ASSIGNMENT&difficulty=BASIC"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", STRICT));

        verify(problemService).findByFormatAndDifficulty(Format.ASSIGNMENT, Difficulty.BASIC);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "format=ALGORITHM", "difficulty=BASIC", "format=&difficulty=",
            "format=algorithm&difficulty=BASIC", "format=ALGORITHM&difficulty=HARD",
            "format=0&difficulty=1", "format=ALGORITHM&format=ASSIGNMENT&difficulty=BASIC",
            "format=ALGORITHM&difficulty=BASIC&difficulty=BASIC", "format&difficulty=BASIC",
            "type=ALGORITHM&level=BASIC", "format=ALGORITHM&difficulty=BASIC&level=BASIC"
    })
    void rejectsIncompleteOrInvalidFilters(String query) throws Exception {
        mvc.perform(get("/api/problems?" + query)).andExpect(status().isBadRequest());

        verifyNoInteractions(problemService);
    }

    @Test
    void returnsDetailsWithExampleLineBreaks() throws Exception {
        given(problemService.findById(7L)).willReturn(Optional.of(ADD));

        mvc.perform(get("/api/problems/7"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "id":7,"title":"덧셈","format":"ALGORITHM","difficulty":"BASIC",
                          "details":{
                            "description":"두 수를 더하세요.",
                            "constraints":["두 수는 양수입니다."],
                            "inputFormat":"정수 두 개","outputFormat":"합",
                            "examples":[{"input":"1 2","output":"3\\n"}]
                          }
                        }
                        """, STRICT));
    }

    @Test
    void returnsNotFoundForUnknownProblem() throws Exception {
        given(problemService.findById(99L)).willReturn(Optional.empty());

        mvc.perform(get("/api/problems/99")).andExpect(status().isNotFound());

        verify(problemService).findById(99L);
    }

    @Test
    void readsLeadingZerosAsDecimal() throws Exception {
        given(problemService.findById(10L)).willReturn(Optional.empty());

        mvc.perform(get("/api/problems/010")).andExpect(status().isNotFound());

        verify(problemService).findById(10L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "9223372036854775808", "0x1", "0X1", "+1", "1 0", "１"})
    void rejectsInvalidProblemIds(String id) throws Exception {
        mvc.perform(get("/api/problems/{id}", id)).andExpect(status().isBadRequest());

        verifyNoInteractions(problemService);
    }
}
