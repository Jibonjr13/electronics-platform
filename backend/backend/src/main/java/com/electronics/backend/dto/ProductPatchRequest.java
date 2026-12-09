
package com.electronics.backend.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;

public class ProductPatchRequest {

    private final Map<String, JsonNode> fields = new HashMap<>();

    @JsonAnySetter
    public void addField(String name, JsonNode value) {
        fields.put(name, value);
    }

    public Map<String, JsonNode> getFields() {
        return fields;
    }
}
