package org.telegram.messenger.supportmode;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class SupportTemplatesLocal {

    public static final String EDITS_FILE_NAME = "edits.json";
    public static final String OWN_FILE_NAME = "own.json";

    private static final String QUESTION = "question";
    private static final String VALUE = "value";
    private static final String ADDED_KEYS = "addedKeys";
    private static final String REMOVED_KEYS = "removedKeys";
    private static final String IS_REMOVED = "isRemoved";
    private static final String ID = "id";
    private static final String KEYS = "keys";

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private SupportTemplatesLocal() {
    }

    public static Map<String, Map<String, SupportTemplateEdit>> decodeEdits(byte[] data) {
        final Map<String, Map<String, SupportTemplateEdit>> result = new TreeMap<>();
        for (Map.Entry<String, JsonElement> file : object(parse(data)).entrySet()) {
            final Map<String, SupportTemplateEdit> edits = new TreeMap<>();
            for (Map.Entry<String, JsonElement> edit : object(file.getValue()).entrySet()) {
                edits.put(edit.getKey(), decodeEdit(object(edit.getValue())));
            }
            result.put(file.getKey(), edits);
        }
        return result;
    }

    public static List<SupportOwnTemplate> decodeOwn(byte[] data) {
        final List<SupportOwnTemplate> result = new ArrayList<>();
        for (JsonElement element : array(parse(data))) {
            final JsonObject template = object(element);
            result.add(new SupportOwnTemplate(
                requiredString(template, ID),
                requiredString(template, QUESTION),
                strings(template.get(KEYS)),
                requiredString(template, VALUE)
            ));
        }
        return result;
    }

    public static byte[] encodeEdits(Map<String, Map<String, SupportTemplateEdit>> edits) {
        final JsonObject root = new JsonObject();
        for (Map.Entry<String, Map<String, SupportTemplateEdit>> file : sorted(edits).entrySet()) {
            final JsonObject fileObject = new JsonObject();
            for (Map.Entry<String, SupportTemplateEdit> edit : sorted(file.getValue()).entrySet()) {
                fileObject.add(edit.getKey(), encodeEdit(edit.getValue()));
            }
            root.add(file.getKey(), fileObject);
        }
        return bytes(root);
    }

    public static byte[] encodeOwn(List<SupportOwnTemplate> templates) {
        final JsonArray root = new JsonArray();
        for (SupportOwnTemplate template : templates) {
            final JsonObject object = new JsonObject();
            object.addProperty(ID, template.id);
            object.add(KEYS, stringArray(template.keys));
            object.addProperty(QUESTION, template.question);
            object.addProperty(VALUE, template.value);
            root.add(object);
        }
        return bytes(root);
    }

    static SupportTemplateEdit decodeEdit(JsonObject object) {
        return new SupportTemplateEdit(
            optionalString(object, QUESTION),
            optionalString(object, VALUE),
            optionalStrings(object, ADDED_KEYS),
            optionalStrings(object, REMOVED_KEYS),
            optionalBoolean(object, IS_REMOVED)
        );
    }

    private static JsonObject encodeEdit(SupportTemplateEdit edit) {
        final JsonObject object = new JsonObject();
        object.add(ADDED_KEYS, stringArray(edit.addedKeys));
        object.addProperty(IS_REMOVED, edit.isRemoved);
        if (edit.question != null) {
            object.addProperty(QUESTION, edit.question);
        }
        object.add(REMOVED_KEYS, stringArray(edit.removedKeys));
        if (edit.value != null) {
            object.addProperty(VALUE, edit.value);
        }
        return object;
    }

    private static JsonElement parse(byte[] data) {
        try {
            return JsonParser.parseString(new String(data, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            throw new JsonParseException("not JSON", e);
        }
    }

    private static <T> Map<String, T> sorted(Map<String, T> map) {
        return map instanceof TreeMap ? map : new TreeMap<>(map);
    }

    private static byte[] bytes(JsonElement element) {
        return GSON.toJson(element).getBytes(StandardCharsets.UTF_8);
    }

    private static JsonArray stringArray(List<String> values) {
        final JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }

    private static JsonObject object(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            throw new JsonParseException("expected an object");
        }
        return element.getAsJsonObject();
    }

    private static JsonArray array(JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            throw new JsonParseException("expected an array");
        }
        return element.getAsJsonArray();
    }

    private static String string(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()
            || !element.getAsJsonPrimitive().isString()) {
            throw new JsonParseException("expected a string");
        }
        return element.getAsString();
    }

    private static String requiredString(JsonObject object, String name) {
        return string(object.get(name));
    }

    private static String optionalString(JsonObject object, String name) {
        final JsonElement element = object.get(name);
        return element == null || element.isJsonNull() ? null : string(element);
    }

    private static List<String> strings(JsonElement element) {
        final List<String> result = new ArrayList<>();
        for (JsonElement item : array(element)) {
            result.add(string(item));
        }
        return result;
    }

    private static List<String> optionalStrings(JsonObject object, String name) {
        final JsonElement element = object.get(name);
        return element == null || element.isJsonNull() ? Collections.emptyList() : strings(element);
    }

    private static boolean optionalBoolean(JsonObject object, String name) {
        final JsonElement element = object.get(name);
        if (element == null || element.isJsonNull()) {
            return false;
        }
        if (!element.isJsonPrimitive() || !((JsonPrimitive) element).isBoolean()) {
            throw new JsonParseException("expected a boolean");
        }
        return element.getAsBoolean();
    }
}
