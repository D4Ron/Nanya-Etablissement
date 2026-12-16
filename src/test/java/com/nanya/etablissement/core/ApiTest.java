package com.nanya.etablissement.core;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import com.nanya.etablissement.NanyaTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Base for tests that go through the HTTP API, on the demo data (tokoin, bujumbura). */
@NanyaTest
@AutoConfigureMockMvc
public abstract class ApiTest {

    @Autowired
    protected MockMvc mvc;

    protected String login(String identifier) throws Exception {
        return login(identifier, "password");
    }

    protected String login(String identifier, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    protected ResultActions call(org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request, String token, String establishment) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (establishment != null) {
            request.header("X-Establishment", establishment);
        }
        return mvc.perform(request);
    }

    protected ResultActions get(String url, String token, String establishment) throws Exception {
        return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url), token, establishment);
    }

    protected ResultActions send(MockHttpServletRequestBuilder request, String json, String token, String establishment) throws Exception {
        return call(request.contentType(MediaType.APPLICATION_JSON).content(json), token, establishment);
    }

    protected static String read(ResultActions result, String path) throws Exception {
        Object value = JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
        return value == null ? null : value.toString();
    }
}
