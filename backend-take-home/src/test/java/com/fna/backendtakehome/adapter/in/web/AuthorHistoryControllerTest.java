package com.fna.backendtakehome.adapter.in.web;

import com.fna.backendtakehome.application.GetAuthorHistoryUseCase;
import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import com.fna.backendtakehome.domain.BlankAuthorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthorHistoryController.class)
@Import(ApiExceptionHandler.class)
@ExtendWith(OutputCaptureExtension.class)
class AuthorHistoryControllerTest {

    private static final String HISTORY_URL = "/api/authors/{authorName}/history";
    private static final String UPSTREAM_HOST = "jsonmock.hackerrank.com";
    private static final String UPSTREAM_BODY = "secret upstream body text";
    private static final String UPSTREAM_DETAIL =
            "GET https://" + UPSTREAM_HOST + "/api/articles?author=epaga&page=2 failed: " + UPSTREAM_BODY;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetAuthorHistoryUseCase getAuthorHistoryUseCase;

    @Test
    void returns200WithJsonArrayOfStrings() throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("epaga"))
                .thenReturn(List.of("About <p>me", "First title", "Second title"));

        mockMvc.perform(get(HISTORY_URL, "epaga"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0]").value("About <p>me"))
                .andExpect(jsonPath("$[1]").value("First title"))
                .andExpect(jsonPath("$[2]").value("Second title"));

        verify(getAuthorHistoryUseCase).getAuthorHistory("epaga");
    }

    @Test
    void returns200WithEmptyArrayForEmptyHistory() throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("nosuchuser"))
                .thenReturn(List.of());

        mockMvc.perform(get(HISTORY_URL, "nosuchuser"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string("[]"));
    }

    @Test
    void returns400ProblemDetailForBlankAuthorName() throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory(" "))
                .thenThrow(new BlankAuthorException());

        mockMvc.perform(get(HISTORY_URL, " "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void returns502ProblemDetailWhenUpstreamFails() throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("epaga"))
                .thenThrow(new UpstreamException("upstream failed"));

        mockMvc.perform(get(HISTORY_URL, "epaga"))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(502));
    }

    @Test
    void returns504ProblemDetailWhenUpstreamTimesOut() throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("epaga"))
                .thenThrow(new UpstreamTimeoutException("upstream timed out"));

        mockMvc.perform(get(HISTORY_URL, "epaga"))
                .andExpect(status().isGatewayTimeout())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(504));
    }

    @Test
    void returns404ForEmptyAuthorPathSegment() throws Exception {
        mockMvc.perform(get("/api/authors//history"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(getAuthorHistoryUseCase);
    }

    @Test
    void badGatewayBodyDoesNotLeakUpstreamDetail() throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("epaga"))
                .thenThrow(new UpstreamException(UPSTREAM_DETAIL));

        mockMvc.perform(get(HISTORY_URL, "epaga"))
                .andExpect(status().isBadGateway())
                .andExpect(content().string(not(containsString(UPSTREAM_HOST))))
                .andExpect(content().string(not(containsString(UPSTREAM_BODY))));
    }

    @Test
    void gatewayTimeoutBodyDoesNotLeakUpstreamDetail() throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("epaga"))
                .thenThrow(new UpstreamTimeoutException(UPSTREAM_DETAIL));

        mockMvc.perform(get(HISTORY_URL, "epaga"))
                .andExpect(status().isGatewayTimeout())
                .andExpect(content().string(not(containsString(UPSTREAM_HOST))))
                .andExpect(content().string(not(containsString(UPSTREAM_BODY))));
    }

    @Test
    void logsUpstreamFailureWithItsDetailAndCause(CapturedOutput output) throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("epaga"))
                .thenThrow(new UpstreamException(UPSTREAM_DETAIL, new IllegalStateException("root cause marker")));

        mockMvc.perform(get(HISTORY_URL, "epaga"))
                .andExpect(status().isBadGateway());

        assertThat(output.getAll())
                .contains(UPSTREAM_DETAIL)
                .contains("root cause marker");
    }

    @Test
    void logsUpstreamTimeoutWithItsDetailAndCause(CapturedOutput output) throws Exception {
        when(getAuthorHistoryUseCase.getAuthorHistory("epaga"))
                .thenThrow(new UpstreamTimeoutException(UPSTREAM_DETAIL, new IllegalStateException("root cause marker")));

        mockMvc.perform(get(HISTORY_URL, "epaga"))
                .andExpect(status().isGatewayTimeout());

        assertThat(output.getAll())
                .contains(UPSTREAM_DETAIL)
                .contains("root cause marker");
    }
}
