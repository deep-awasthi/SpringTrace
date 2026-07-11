package io.springtrace.core.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.util.*;

/**
 * Utility for masking sensitive fields in Maps and JSON payloads.
 */
public class MaskingUtils {

    private static final Set<String> DEFAULT_SENSITIVE_FIELDS = Set.of(
            "password", "passwd", "token", "secret", "authorization",
            "accesstoken", "refreshtoken", "apikey", "privatekey",
            "cardnumber", "cvv", "otp"
    );

    private static final String MASK_STRING = "********";

    /**
     * Recursively masks sensitive fields in a Map.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> maskMap(Map<String, Object> map, Set<String> sensitiveFields) {
        if (map == null) {
            return null;
        }
        
        Set<String> normalizedFields = normalizeFields(sensitiveFields);
        Map<String, Object> maskedMap = new HashMap<>();

        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (key != null && normalizedFields.contains(key.toLowerCase(Locale.ROOT))) {
                maskedMap.put(key, MASK_STRING);
            } else if (value instanceof Map) {
                maskedMap.put(key, maskMap((Map<String, Object>) value, sensitiveFields));
            } else if (value instanceof List) {
                maskedMap.put(key, maskList((List<Object>) value, sensitiveFields));
            } else {
                maskedMap.put(key, value);
            }
        }
        return maskedMap;
    }

    /**
     * Recursively masks sensitive fields in a List.
     */
    @SuppressWarnings("unchecked")
    private static List<Object> maskList(List<Object> list, Set<String> sensitiveFields) {
        if (list == null) {
            return null;
        }
        List<Object> maskedList = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map) {
                maskedList.add(maskMap((Map<String, Object>) item, sensitiveFields));
            } else if (item instanceof List) {
                maskedList.add(maskList((List<Object>) item, sensitiveFields));
            } else {
                maskedList.add(item);
            }
        }
        return maskedList;
    }

    /**
     * Recursively masks sensitive fields inside a Jackson JsonNode in place.
     */
    public static void maskJsonNode(JsonNode node, Set<String> sensitiveFields) {
        if (node == null) {
            return;
        }

        Set<String> normalizedFields = normalizeFields(sensitiveFields);

        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            Iterator<Map.Entry<String, JsonNode>> fields = objectNode.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                String key = field.getKey();
                JsonNode value = field.getValue();

                if (normalizedFields.contains(key.toLowerCase(Locale.ROOT))) {
                    objectNode.put(key, MASK_STRING);
                } else {
                    maskJsonNode(value, sensitiveFields);
                }
            }
        } else if (node.isArray()) {
            ArrayNode arrayNode = (ArrayNode) node;
            for (int i = 0; i < arrayNode.size(); i++) {
                maskJsonNode(arrayNode.get(i), sensitiveFields);
            }
        }
    }

    /**
     * Normalizes configured sensitive fields to lowercase.
     */
    public static Set<String> normalizeFields(Set<String> customFields) {
        Set<String> fields = new HashSet<>(DEFAULT_SENSITIVE_FIELDS);
        if (customFields != null) {
            for (String field : customFields) {
                if (field != null) {
                    fields.add(field.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return fields;
    }

    /**
     * Helper to mask simple key-value header/query maps.
     */
    public static Map<String, String> maskSimpleMap(Map<String, String> map, Set<String> sensitiveFields) {
        if (map == null) {
            return null;
        }
        Set<String> normalizedFields = normalizeFields(sensitiveFields);
        Map<String, String> maskedMap = new HashMap<>();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            String key = entry.getKey();
            if (key != null && normalizedFields.contains(key.toLowerCase(Locale.ROOT))) {
                maskedMap.put(key, MASK_STRING);
            } else {
                maskedMap.put(key, entry.getValue());
            }
        }
        return maskedMap;
    }
}
