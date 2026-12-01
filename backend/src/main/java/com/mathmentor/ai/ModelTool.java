package com.mathmentor.ai;

import java.util.Map;

/**
 * Something the model can ask the application to do.
 *
 * @param description tells the model what the tool does and when to use it
 * @param inputSchema JSON Schema of the tool's input (an object schema)
 */
public record ModelTool(String name, String description, Map<String, Object> inputSchema) {
}
