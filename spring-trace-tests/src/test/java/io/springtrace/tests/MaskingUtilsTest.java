package io.springtrace.tests;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.springtrace.core.util.MaskingUtils;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class MaskingUtilsTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    public void testMapMasking() {
        Map<String, Object> map = new HashMap<>();
        map.put("username", "admin");
        map.put("password", "secret123");
        map.put("token", "myToken");

        Map<String, Object> nested = new HashMap<>();
        nested.put("apiKey", "key-xyz");
        nested.put("address", "123 street");
        map.put("security", nested);

        Set<String> sensitiveFields = Set.of("password", "token", "apikey");
        Map<String, Object> masked = MaskingUtils.maskMap(map, sensitiveFields);

        assertEquals("admin", masked.get("username"));
        assertEquals("********", masked.get("password"));
        assertEquals("********", masked.get("token"));

        @SuppressWarnings("unchecked")
        Map<String, Object> maskedNested = (Map<String, Object>) masked.get("security");
        assertNotNull(maskedNested);
        assertEquals("********", maskedNested.get("apiKey"));
        assertEquals("123 street", maskedNested.get("address"));
    }

    @Test
    public void testJsonNodeMasking() throws Exception {
        String json = """
                {
                  "username": "john",
                  "password": "mypassword",
                  "profile": {
                    "token": "secret-token",
                    "age": 30
                  }
                }
                """;

        JsonNode root = objectMapper.readTree(json);
        MaskingUtils.maskJsonNode(root, Set.of("password", "token"));

        assertEquals("john", root.get("username").asText());
        assertEquals("********", root.get("password").asText());
        assertEquals("********", root.get("profile").get("token").asText());
        assertEquals(30, root.get("profile").get("age").asInt());
    }
}
