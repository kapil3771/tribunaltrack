package com.tribunaltrack.shared.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MissingResourceResponseTest {
    @RestController static class Fixture {
        @GetMapping("/missing") String missing() throws NoResourceFoundException {
            throw new NoResourceFoundException(HttpMethod.GET, "/missing", "internal-path");
        }
        @GetMapping("/broken") String broken() { throw new IllegalStateException("internal-secret"); }
    }
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Fixture())
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    @Test void missingResourceReturns404WithSafeProblemDetails() throws Exception {
        mvc.perform(get("/missing")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("The requested resource was not found."))
                .andExpect(jsonPath("$.instance").value("/missing"));
    }
    @Test void unexpectedFailuresRetainGeneric500() throws Exception {
        mvc.perform(get("/broken")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred. Reference the traceId when reporting this issue."));
    }
}
