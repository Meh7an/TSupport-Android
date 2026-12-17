package org.telegram.messenger.supportmode;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class SupportTemplateRepos {

    public static final String FILE_NAME = "repos.json";

    public static final class Saved {
        public final String url;
        public final String version;
        public final List<String> fileUrls;

        public Saved(String url, String version, List<String> fileUrls) {
            this.url = url;
            this.version = version;
            this.fileUrls = Collections.unmodifiableList(new ArrayList<>(fileUrls));
        }

        static Saved of(SupportTemplateRepo repo) {
            final List<String> urls = new ArrayList<>();
            for (SupportTemplateRepo.Entry entry : repo.entries()) {
                urls.add(entry.url);
            }
            return new Saved(repo.url, repo.version, urls);
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Saved)) {
                return false;
            }
            final Saved saved = (Saved) other;
            return url.equals(saved.url) && version.equals(saved.version)
                && fileUrls.equals(saved.fileUrls);
        }

        @Override
        public int hashCode() {
            return Objects.hash(url, version, fileUrls);
        }

        @Override
        public String toString() {
            return "Saved(" + url + ", " + version + ", " + fileUrls + ")";
        }
    }

    private static final String URL = "url";
    private static final String VERSION = "version";
    private static final String FILES = "files";
    private static final String TEMPORARY_SUFFIX = ".tmp";

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final File folder;
    private List<Saved> repos;
    private boolean closed;

    public SupportTemplateRepos(File folder) {
        this.folder = folder;
    }

    public synchronized List<Saved> list() {
        if (repos == null) {
            repos = closed ? new ArrayList<>() : read();
        }
        return Collections.unmodifiableList(new ArrayList<>(repos));
    }

    public synchronized boolean contains(String url) {
        for (Saved saved : list()) {
            if (saved.url.equals(url)) {
                return true;
            }
        }
        return false;
    }

    public synchronized void save(Saved repo) throws IOException {
        repos = added(list(), repo);
        write();
    }

    public synchronized void remove(String url) throws IOException {
        repos = removed(list(), url);
        write();
    }

    public synchronized void close() {
        closed = true;
        repos = new ArrayList<>();
    }

    static List<Saved> added(List<Saved> repos, Saved repo) {
        final List<Saved> result = new ArrayList<>(repos);
        for (int i = 0; i < result.size(); i++) {
            if (result.get(i).url.equals(repo.url)) {
                result.set(i, repo);
                return result;
            }
        }
        result.add(repo);
        return result;
    }

    static List<Saved> removed(List<Saved> repos, String url) {
        final List<Saved> result = new ArrayList<>(repos);
        result.removeIf(saved -> saved.url.equals(url));
        return result;
    }

    static byte[] encode(List<Saved> repos) {
        final JsonArray root = new JsonArray();
        for (Saved saved : repos) {
            final JsonObject object = new JsonObject();
            object.addProperty(URL, saved.url);
            object.addProperty(VERSION, saved.version);
            final JsonArray files = new JsonArray();
            for (String url : saved.fileUrls) {
                files.add(url);
            }
            object.add(FILES, files);
            root.add(object);
        }
        return GSON.toJson(root).getBytes(StandardCharsets.UTF_8);
    }

    static List<Saved> decode(byte[] data) {
        final List<Saved> result = new ArrayList<>();
        final JsonElement root;
        try {
            root = JsonParser.parseString(new String(data, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            return result;
        }
        if (root == null || !root.isJsonArray()) {
            return result;
        }
        for (JsonElement element : root.getAsJsonArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            final JsonObject object = element.getAsJsonObject();
            final String url = string(object.get(URL));
            if (url.isEmpty()) {
                continue;
            }
            final List<String> files = new ArrayList<>();
            final JsonElement array = object.get(FILES);
            if (array != null && array.isJsonArray()) {
                for (JsonElement file : array.getAsJsonArray()) {
                    final String fileUrl = string(file);
                    if (!fileUrl.isEmpty()) {
                        files.add(fileUrl);
                    }
                }
            }
            result.add(new Saved(url, string(object.get(VERSION)), files));
        }
        return result;
    }

    private static String string(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()
            || !((JsonPrimitive) element).isString()) {
            return "";
        }
        return element.getAsString();
    }

    private List<Saved> read() {
        final File file = new File(folder, FILE_NAME);
        if (!file.isFile()) {
            return new ArrayList<>();
        }
        try (InputStream input = new FileInputStream(file)) {
            return decode(SupportTemplatesLoad.readCapped(input));
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    private void write() throws IOException {
        if (closed) {
            return;
        }
        final File file = new File(folder, FILE_NAME);
        if (repos.isEmpty()) {
            if (file.exists() && !file.delete()) {
                throw new IOException("cannot delete " + file);
            }
            return;
        }
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("cannot create " + folder);
        }
        final File temporary = new File(folder, FILE_NAME + TEMPORARY_SUFFIX);
        try (OutputStream output = new FileOutputStream(temporary)) {
            output.write(encode(repos));
            output.flush();
        }
        if (!temporary.renameTo(file)) {
            temporary.delete();
            throw new IOException("cannot write " + file);
        }
    }
}
