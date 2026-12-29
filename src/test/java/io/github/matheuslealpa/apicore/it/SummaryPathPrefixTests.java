package io.github.matheuslealpa.apicore.it;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.threads.virtual.enabled=false", "test.summarized-path=/v1/items"})
@AutoConfigureMockMvc
class SummaryPathPrefixTests {

    @Autowired
    MockMvc mvc;

    @Test
    void rotaSegueOPrefixoEOPlaceholderDoController() throws Exception {
        mvc.perform(get("/api/v1/items").with(jwt())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/items/summary").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @TestConfiguration
    static class PrefixConfiguration implements WebMvcConfigurer {

        @Override
        public void configurePathMatch(PathMatchConfigurer configurer) {
            configurer.addPathPrefix("/api", type -> type == SummaryControllers.Summarized.class);
        }
    }
}
