package org.telegram.messenger.supportmode;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SupportTemplateRepo {

    public enum Kind {
        LANGUAGE,
        EXTRA
    }

    public static final class Entry {
        public final Kind kind;
        public final String code;
        public final String name;
        public final String nativeName;
        public final boolean rtl;
        public final String url;
        public final String fileName;

        Entry(
            Kind kind,
            String code,
            String name,
            String nativeName,
            boolean rtl,
            String url,
            String fileName
        ) {
            this.kind = kind;
            this.code = code;
            this.name = name;
            this.nativeName = nativeName;
            this.rtl = rtl;
            this.url = url;
            this.fileName = fileName;
        }

        @Override
        public String toString() {
            return "Entry(" + kind + ", " + code + ", " + name + ", " + url + ", " + fileName + ")";
        }
    }

    private static final String VERSION = "version";
    private static final String BASE_URL = "base_url";
    private static final String DEFAULT_LOCALE = "default_locale";
    private static final String META = "meta";
    private static final String LANGUAGES = "languages";
    private static final String CODE = "code";
    private static final String NAME = "name";
    private static final String NATIVE_NAME = "native_name";
    private static final String RTL = "rtl";
    private static final String URL = "url";
    private static final char PATH_SEPARATOR = '/';
    private static final char FALLBACK_SEPARATOR = '_';

    public final String url;
    public final String version;
    public final String defaultLocale;
    public final List<Entry> languages;
    public final List<Entry> extras;

    private SupportTemplateRepo(
        String url,
        String version,
        String defaultLocale,
        List<Entry> languages,
        List<Entry> extras
    ) {
        this.url = url;
        this.version = version;
        this.defaultLocale = defaultLocale;
        this.languages = Collections.unmodifiableList(languages);
        this.extras = Collections.unmodifiableList(extras);
    }

    public List<Entry> entries() {
        final List<Entry> result = new ArrayList<>(languages);
        result.addAll(extras);
        return result;
    }

    public static SupportTemplateRepo parse(String listUrl, byte[] data) {
        if (!SupportTemplatesLoad.isUtf8(data)) {
            return null;
        }
        final JsonElement root;
        try {
            root = JsonParser.parseString(new String(data, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            return null;
        }
        if (root == null || !root.isJsonObject()) {
            return null;
        }
        final JsonObject object = root.getAsJsonObject();
        final String baseUrl = string(object, BASE_URL);
        final String base = SupportTemplatesLoad.isFetchableUrl(baseUrl) ? baseUrl : listUrl;
        final Set<String> urls = new HashSet<>();
        final Set<String> names = new HashSet<>();
        final List<Entry> languages = new ArrayList<>();
        final JsonElement languageArray = object.get(LANGUAGES);
        if (languageArray != null && languageArray.isJsonArray()) {
            for (JsonElement element : languageArray.getAsJsonArray()) {
                if (element.isJsonObject()) {
                    final JsonObject language = element.getAsJsonObject();
                    add(languages, entry(
                        Kind.LANGUAGE, string(language, CODE), language, base, urls, names
                    ));
                }
            }
        }
        if (languages.isEmpty()) {
            return null;
        }
        final List<Entry> extras = new ArrayList<>();
        final JsonElement meta = object.get(META);
        if (meta != null && meta.isJsonObject()) {
            for (Map.Entry<String, JsonElement> item : meta.getAsJsonObject().entrySet()) {
                if (item.getValue().isJsonObject()) {
                    add(extras, entry(
                        Kind.EXTRA,
                        SupportTemplatesText.trimmed(item.getKey()),
                        item.getValue().getAsJsonObject(),
                        base,
                        urls,
                        names
                    ));
                }
            }
        }
        return new SupportTemplateRepo(
            listUrl,
            string(object, VERSION),
            string(object, DEFAULT_LOCALE),
            languages,
            extras
        );
    }

    static String resolvedUrl(String base, String reference) {
        final String trimmed = SupportTemplatesText.trimmed(reference);
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            final URI uri = new URI(trimmed);
            final String result;
            if (uri.isAbsolute()) {
                result = trimmed;
            } else {
                URI baseUri = new URI(base);
                final String path = baseUri.getRawPath();
                if (path == null || path.isEmpty()) {
                    baseUri = new URI(base + PATH_SEPARATOR);
                }
                result = baseUri.resolve(uri).toString();
            }
            return SupportTemplatesLoad.isFetchableUrl(result) ? result : null;
        } catch (URISyntaxException | IllegalArgumentException e) {
            return null;
        }
    }

    static String fileName(String url, String code) {
        try {
            final String path = new URI(url).getPath();
            if (path != null) {
                final String segment = path.substring(path.lastIndexOf(PATH_SEPARATOR) + 1);
                if (SupportTemplatesFile.isValidName(segment)) {
                    return segment;
                }
            }
        } catch (URISyntaxException e) {
            return null;
        }
        final String fallback = SupportTemplatesFile.normalizedName(
            code.replace(PATH_SEPARATOR, FALLBACK_SEPARATOR)
        );
        return SupportTemplatesFile.isValidName(fallback) ? fallback : null;
    }

    private static Entry entry(
        Kind kind,
        String code,
        JsonObject object,
        String base,
        Set<String> urls,
        Set<String> names
    ) {
        final String url = resolvedUrl(base, string(object, URL));
        if (url == null) {
            return null;
        }
        final String fileName = fileName(url, code);
        if (fileName == null) {
            return null;
        }
        if (urls.contains(url) || names.contains(SupportTemplatesText.lowercased(fileName))) {
            return null;
        }
        urls.add(url);
        names.add(SupportTemplatesText.lowercased(fileName));
        final String name = firstNonEmpty(string(object, NAME), code, fileName);
        return new Entry(
            kind,
            code,
            name,
            firstNonEmpty(string(object, NATIVE_NAME), name),
            bool(object, RTL),
            url,
            fileName
        );
    }

    private static void add(List<Entry> entries, Entry entry) {
        if (entry != null) {
            entries.add(entry);
        }
    }

    private static String firstNonEmpty(String... values) {
        for (String value : values) {
            if (!value.isEmpty()) {
                return value;
            }
        }
        return "";
    }

    private static String string(JsonObject object, String name) {
        final JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
            || !((JsonPrimitive) element).isString()) {
            return "";
        }
        return SupportTemplatesText.trimmed(element.getAsString());
    }

    private static boolean bool(JsonObject object, String name) {
        final JsonElement element = object.get(name);
        return element != null && element.isJsonPrimitive()
            && ((JsonPrimitive) element).isBoolean() && element.getAsBoolean();
    }
}
