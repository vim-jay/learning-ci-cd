package com.example.demo_ci_cd.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DemoCICDController.class)
@AutoConfigureMockMvc
public class DemoCICDControllerTests {
    

    @Autowired
    private MockMvc mockMvc;

    @Test
    void test_hello_endpoint() throws Exception {

        mockMvc.perform(
                get("/hello").param("name", "Chintu")
        )
                .andExpect(status().isOk())
                .andExpect(content().string("Hello there! Chintu"));
    }

}
