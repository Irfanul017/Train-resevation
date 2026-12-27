package com.trainreservation.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class TrainApiControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void unauthenticatedRequestRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/api/trains/12951"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @WithMockUser(username = "irfan.khan")
    void knownTrainReturnsNameRunningDaysAndOrderedStops() throws Exception {
        mockMvc.perform(get("/api/trains/12951"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainNumber").value("12951"))
                .andExpect(jsonPath("$.trainName").value("Mumbai Rajdhani Express"))
                .andExpect(jsonPath("$.runningDays").value("1111111"))
                .andExpect(jsonPath("$.stops.length()").value(5))
                .andExpect(jsonPath("$.stops[0].sequence").value(1))
                .andExpect(jsonPath("$.stops[0].stationCode").value("MMCT"))
                .andExpect(jsonPath("$.stops[4].sequence").value(5))
                .andExpect(jsonPath("$.stops[4].stationCode").value("NDLS"));
    }

    @Test
    @WithMockUser(username = "irfan.khan")
    void shortBadlyFormedAndUnknownTrainNumbersReturn404() throws Exception {
        mockMvc.perform(get("/api/trains/1295"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/trains/ABCDE"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/trains/99999"))
                .andExpect(status().isNotFound());
    }
}
