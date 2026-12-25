package com.ian.springbootredis;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HelloController.class)
class HelloControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StringRedisTemplate redisTemplate;

    @MockitoBean
    @SuppressWarnings("rawtypes")
    private ValueOperations valueOperations;

    @SuppressWarnings("unchecked")
    private ValueOperations<String, String> ops() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        return (ValueOperations<String, String>) valueOperations;
    }

    @Test
    void hello_firstCall_startsAtOne() throws Exception {
        when(ops().increment("hello")).thenReturn(1L);

        mockMvc.perform(post("/hello"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("seen : 1 times")));

        verify(valueOperations).increment("hello");
    }

    @Test
    void hello_subsequentCall_increments() throws Exception {
        when(ops().increment("hello")).thenReturn(5L);

        mockMvc.perform(post("/hello"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("seen : 5 times")));

        verify(valueOperations).increment("hello");
    }

    @Test
    void setRedis_storesFixedDataKey() throws Exception {
        ops();

        mockMvc.perform(put("/redis/set/world"))
                .andExpect(status().isOk())
                .andExpect(content().string("set OK !"));

        verify(valueOperations).set(eq("data"), eq("world"));
    }

    @Test
    void getRedis_returnsValue_whenPresent() throws Exception {
        when(ops().get("data")).thenReturn("world");

        mockMvc.perform(get("/redis/get"))
                .andExpect(status().isOk())
                .andExpect(content().string("world"));
    }

    @Test
    void getRedis_returns404_whenAbsent() throws Exception {
        when(ops().get("data")).thenReturn(null);

        mockMvc.perform(get("/redis/get"))
                .andExpect(status().isNotFound());
    }

    @Test
    void setRedisKeyValue_storesArbitraryKey() throws Exception {
        ops();

        mockMvc.perform(put("/redis/set/mykey/myvalue"))
                .andExpect(status().isOk())
                .andExpect(content().string("set OK !"));

        verify(valueOperations).set(eq("named:mykey"), eq("myvalue"));
    }

    @Test
    void getRedisKey_returnsValue_whenPresent() throws Exception {
        when(ops().get("named:mykey")).thenReturn("myvalue");

        mockMvc.perform(get("/redis/get/mykey"))
                .andExpect(status().isOk())
                .andExpect(content().string("myvalue"));
    }

    @Test
    void getRedisKey_returns404_whenAbsent() throws Exception {
        when(ops().get("named:missing")).thenReturn(null);

        mockMvc.perform(get("/redis/get/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getCannotWrite() throws Exception {
        for (String path : new String[]{"/hello", "/redis/set/world", "/redis/set/hello/world"}) {
            mockMvc.perform(get(path)).andExpect(status().isMethodNotAllowed());
        }
        org.mockito.Mockito.verifyNoInteractions(redisTemplate);
    }

    @Test
    void namedHelloCannotOverwriteCounter() throws Exception {
        ops();
        mockMvc.perform(put("/redis/set/hello/world")).andExpect(status().isOk());
        verify(valueOperations).set("named:hello", "world");
    }
}
