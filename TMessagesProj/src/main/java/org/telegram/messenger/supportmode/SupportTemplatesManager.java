package org.telegram.messenger.supportmode;

import org.telegram.messenger.supportmode.SupportTemplatesError.Kind;
import org.telegram.messenger.supportmode.SupportTemplatesFileChangeError.Problem;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.Executor;

public final class SupportTemplatesManager {

    public interface Notify {
        void updated(String name, SupportTemplatesDelta delta);
    }

    public interface Log {
        void log(String text);
    }

    public interface StateListener {
        void changed(State state);
    }

    public interface ResultCallback {
        void done(ReloadResult result);
    }

    public interface ChangeCallback {
        void done(SupportTemplatesFileChangeError error);
    }

    public interface Source {
        String name();

        byte[] read() throws IOException;
    }

    public static final class FileInfo {
        public final String name;
        public final int templateCount;
        public final boolean hasUrl;
        public final String url;
        public final int editCount;

        public FileInfo(String name, int templateCount, String url, int editCount) {
            this.name = name;
            this.templateCount = templateCount;
            this.hasUrl = !url.isEmpty();
            this.url = url;
            this.editCount = editCount;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof FileInfo)) {
                return false;
            }
            final FileInfo info = (FileInfo) other;
            return name.equals(info.name) && templateCount == info.templateCount
                && url.equals(info.url) && editCount == info.editCount;
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, templateCount, url, editCount);
        }

        @Override
        public String toString() {
            return "FileInfo(" + name + ", " + templateCount + ", " + url + ", " + editCount
                + ")";
        }
    }

    public static final class State {
        public final List<FileInfo> files;
        public final int ownTemplateCount;
        public final int revision;
        public final boolean isReloading;
        public final List<SupportTemplatesError> errors;

        State(
            List<FileInfo> files,
            int ownTemplateCount,
            int revision,
            boolean isReloading,
            List<SupportTemplatesError> errors
        ) {
            this.files = Collections.unmodifiableList(new ArrayList<>(files));
            this.ownTemplateCount = ownTemplateCount;
            this.revision = revision;
            this.isReloading = isReloading;
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof State)) {
                return false;
            }
            final State state = (State) other;
            return files.equals(state.files) && ownTemplateCount == state.ownTemplateCount
                && revision == state.revision && isReloading == state.isReloading
                && errors.equals(state.errors);
        }

        @Override
        public int hashCode() {
            return Objects.hash(files, ownTemplateCount, revision, isReloading, errors);
        }
    }

    public static final class ReloadResult {
        public final List<SupportTemplatesError> errors;
        public final List<String> updatedFiles;

        ReloadResult(List<SupportTemplatesError> errors, List<String> updatedFiles) {
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
            this.updatedFiles = Collections.unmodifiableList(new ArrayList<>(updatedFiles));
        }
    }

    private static final String OLD_SUFFIX = ".old";
    private static final String TEMPORARY_SUFFIX = ".tmp";
    private static final String RENAMING_SUFFIX = ".renaming";
    private static final int COPY_BUFFER_SIZE = 64 * 1024;

    private final File folder;
    private final SupportTemplatesFetch fetch;
    private final Notify notify;
    private final Log log;
    private final Executor queue;
    private final Executor main;

    private final Object lock = new Object();
    private SupportTemplates currentTemplates = new SupportTemplates(Collections.emptyMap());
    private State currentState = new State(
        Collections.emptyList(), 0, 0, false, Collections.emptyList()
    );
    private Map<String, SupportTemplatesFile> currentFiles = Collections.emptyMap();
    private Map<String, Map<String, SupportTemplateEdit>> currentEdits = Collections.emptyMap();
    private List<SupportOwnTemplate> currentOwn = Collections.emptyList();
    private final List<StateListener> listeners = new ArrayList<>();

    private Map<String, SupportTemplatesFile> files = new TreeMap<>();
    private Map<String, Map<String, SupportTemplateEdit>> edits = new TreeMap<>();
    private final List<SupportOwnTemplate> own = new ArrayList<>();
    private int revision;
    private final List<SupportTemplatesError> errors = new ArrayList<>();
    private final List<String> updatedFiles = new ArrayList<>();
    private boolean isRunning;
    private boolean reloadAfterRun;
    private boolean closed;
    private final List<Runnable> operationsAfterRun = new ArrayList<>();
    private final List<ResultCallback> completions = new ArrayList<>();

    public SupportTemplatesManager(
        File folder,
        SupportTemplatesFetch fetch,
        Notify notify,
        Log log,
        Executor queue,
        Executor main
    ) {
        this.folder = folder;
        this.fetch = fetch;
        this.notify = notify;
        this.log = log;
        this.queue = queue;
        this.main = main;
        queue.execute(this::loadLocal);
    }

    public SupportTemplates templates() {
        synchronized (lock) {
            return currentTemplates;
        }
    }

    public State state() {
        synchronized (lock) {
            return currentState;
        }
    }

    public void addStateListener(StateListener listener) {
        synchronized (lock) {
            listeners.add(listener);
        }
    }

    public void removeStateListener(StateListener listener) {
        synchronized (lock) {
            listeners.remove(listener);
        }
    }

    public void reload(ResultCallback completion) {
        queue.execute(() -> {
            if (closed) {
                return;
            }
            if (completion != null) {
                completions.add(completion);
            }
            if (isRunning) {
                reloadAfterRun = true;
            } else {
                startRun();
            }
        });
    }

    public void importFiles(List<Source> sources, ResultCallback completion) {
        whenIdle(() -> {
            final List<SupportTemplatesError> importErrors = new ArrayList<>();
            int imported = 0;
            for (Source source : sources) {
                final SupportTemplatesError error = importFile(source);
                if (error == null) {
                    imported++;
                } else {
                    importErrors.add(error);
                }
            }
            log.log("imported " + imported + " of " + sources.size() + " files");
            if (imported == 0) {
                final ReloadResult result = new ReloadResult(importErrors, Collections.emptyList());
                main.execute(() -> completion.done(result));
                return;
            }
            completions.add(result -> {
                final List<SupportTemplatesError> all = new ArrayList<>(importErrors);
                all.addAll(result.errors);
                completion.done(new ReloadResult(all, result.updatedFiles));
            });
            reloadAfterRun = true;
        });
    }

    public void removeFile(String name) {
        whenIdle(() -> {
            final File file = new File(folder, name);
            file.delete();
            new File(folder, name + OLD_SUFFIX).delete();
            files.remove(name);
            if (edits.remove(name) != null) {
                saveEdits();
            }
            publish();
        });
    }

    public void changeFile(String name, String newName, String url, ChangeCallback completion) {
        final ChangeCallback finish = error -> main.execute(() -> completion.done(error));
        final String trimmedUrl = SupportTemplatesText.trimmed(url);
        whenIdle(() -> {
            final SupportTemplatesFile existing = files.get(name);
            if (existing == null) {
                finish.done(SupportTemplatesFileChangeError.of(Problem.FILE_MISSING));
                return;
            }
            final Problem problem = renameProblem(name, newName);
            if (problem != null) {
                finish.done(SupportTemplatesFileChangeError.of(problem));
                return;
            }
            if (trimmedUrl.equals(existing.url) || trimmedUrl.isEmpty()) {
                applyFileChange(name, newName, trimmedUrl, null, finish);
                return;
            }
            if (!SupportTemplatesLoad.isFetchableUrl(trimmedUrl)) {
                finish.done(SupportTemplatesFileChangeError.of(Problem.INVALID_URL));
                return;
            }
            log.log("verifying a new URL for '" + name + "'");
            fetch.fetch(trimmedUrl, result -> {
                if (result.problem != null) {
                    finish.done(SupportTemplatesFileChangeError.fetch(result));
                    return;
                }
                final SupportTemplatesLoad.Parsed parsed = SupportTemplatesLoad.parse(result.data);
                if (parsed.file != null && !parsed.file.questions.isEmpty()) {
                    whenIdle(() -> applyFileChange(name, newName, trimmedUrl, result.data, finish));
                } else if (parsed.problem == Kind.NOT_TEXT) {
                    finish.done(SupportTemplatesFileChangeError.of(Problem.NOT_TEXT));
                } else {
                    finish.done(SupportTemplatesFileChangeError.of(Problem.NO_TEMPLATES));
                }
            });
        });
    }

    private Problem renameProblem(String name, String newName) {
        if (newName.equals(name)) {
            return null;
        }
        if (!SupportTemplatesFile.isValidName(newName)) {
            return Problem.WRONG_NAME;
        }
        final String lowercasedNew = SupportTemplatesText.lowercased(newName);
        for (String other : files.keySet()) {
            final boolean sameName = SupportTemplatesText.lowercased(other).equals(lowercasedNew);
            if (sameName && !other.equals(name)) {
                return Problem.NAME_TAKEN;
            }
        }
        if (SupportTemplatesText.lowercased(name).equals(lowercasedNew)) {
            return null;
        }
        final String[] names = folder.list();
        if (names != null) {
            for (String other : names) {
                if (SupportTemplatesText.lowercased(other).equals(lowercasedNew)) {
                    return Problem.NAME_TAKEN;
                }
            }
        }
        return null;
    }

    private void applyFileChange(
        String name,
        String newName,
        String url,
        byte[] downloaded,
        ChangeCallback finish
    ) {
        final SupportTemplatesFile existing = files.get(name);
        if (existing == null) {
            finish.done(SupportTemplatesFileChangeError.of(Problem.FILE_MISSING));
            return;
        }
        final Problem problem = renameProblem(name, newName);
        if (problem != null) {
            finish.done(SupportTemplatesFileChangeError.of(problem));
            return;
        }
        final byte[] replacement;
        if (downloaded != null) {
            replacement = SupportTemplatesUpdate.rewrittenFile(
                downloaded, url, Collections.emptyMap()
            );
        } else if (!url.equals(existing.url)) {
            final byte[] current = readFile(name);
            if (current == null) {
                finish.done(SupportTemplatesFileChangeError.of(Problem.FILE_MISSING));
                return;
            }
            replacement = SupportTemplatesUpdate.rewrittenFile(
                current, url, Collections.emptyMap()
            );
        } else {
            replacement = null;
        }
        try {
            if (!newName.equals(name)) {
                final File temporary = new File(folder, name + RENAMING_SUFFIX);
                move(new File(folder, name), temporary);
                move(temporary, new File(folder, newName));
                final File old = new File(folder, name + OLD_SUFFIX);
                if (old.exists()) {
                    final File newOld = new File(folder, newName + OLD_SUFFIX);
                    if (newOld.exists() && !newOld.delete()) {
                        throw new IOException("cannot replace " + newOld);
                    }
                    move(old, newOld);
                }
            }
            if (replacement != null) {
                write(replacement, newName);
            }
        } catch (IOException e) {
            log.log("could not change '" + name + "'");
            finish.done(SupportTemplatesFileChangeError.of(Problem.SAVE_FAILED));
            return;
        }
        final byte[] stored = readFile(newName);
        final SupportTemplatesFile updated = stored != null
            ? SupportTemplatesFile.parse(stored)
            : existing;
        files.remove(name);
        files.put(newName, updated);
        if (!newName.equals(name) && edits.containsKey(name)) {
            edits.put(newName, edits.remove(name));
            saveEdits();
        }
        log.log("changed '" + name + "'"
            + (newName.equals(name) ? "" : " to '" + newName + "'")
            + (replacement != null ? " with new content" : ""));
        publish();
        finish.done(null);
    }

    private byte[] readFile(String name) {
        try (InputStream input = new FileInputStream(new File(folder, name))) {
            return SupportTemplatesLoad.readCapped(input);
        } catch (IOException e) {
            return null;
        }
    }

    private static void move(File from, File to) throws IOException {
        if (!from.renameTo(to)) {
            throw new IOException("cannot move " + from + " to " + to);
        }
    }

    public List<SupportTemplatesListEntry> listEntries(String fileName) {
        final SupportTemplatesFile file;
        final Map<String, SupportTemplateEdit> fileEdits;
        synchronized (lock) {
            file = currentFiles.get(fileName);
            fileEdits = currentEdits.get(fileName);
        }
        if (file == null) {
            return Collections.emptyList();
        }
        return SupportTemplatesEdits.listEntries(
            file, fileEdits != null ? fileEdits : Collections.emptyMap()
        );
    }

    public List<SupportTemplatesListEntry> ownEntries() {
        synchronized (lock) {
            return SupportTemplatesEdits.ownEntries(currentOwn);
        }
    }

    public String exportText(String fileName) {
        return SupportTemplatesEdits.exportText(listEntries(fileName));
    }

    public String ownExportText() {
        return SupportTemplatesEdits.exportText(ownEntries());
    }

    public SupportOwnTemplate ownTemplate(String id) {
        synchronized (lock) {
            for (SupportOwnTemplate template : currentOwn) {
                if (template.id.equals(id)) {
                    return template;
                }
            }
            return null;
        }
    }

    public void setEdit(String fileName, String id, SupportTemplateEdit edit) {
        whenIdle(() -> {
            final Map<String, SupportTemplateEdit> fileEdits = edits.containsKey(fileName)
                ? new TreeMap<>(edits.get(fileName))
                : new TreeMap<>();
            final SupportTemplatesFile file = files.get(fileName);
            if (edit != null && file != null && file.questions.containsKey(id) && !edit.isEmpty()) {
                fileEdits.put(id, edit);
            } else {
                fileEdits.remove(id);
            }
            if (fileEdits.isEmpty()) {
                edits.remove(fileName);
            } else {
                edits.put(fileName, fileEdits);
            }
            saveEdits();
            publish();
        });
    }

    public void restoreDefaults(String fileName) {
        whenIdle(() -> {
            edits.remove(fileName);
            saveEdits();
            publish();
        });
    }

    public void saveOwnTemplate(SupportOwnTemplate template) {
        whenIdle(() -> {
            int index = -1;
            for (int i = 0; i < own.size(); i++) {
                if (own.get(i).id.equals(template.id)) {
                    index = i;
                    break;
                }
            }
            if (index >= 0) {
                own.set(index, template);
            } else {
                own.add(template);
            }
            saveOwn();
            publish();
        });
    }

    public void removeOwnTemplate(String id) {
        whenIdle(() -> {
            own.removeIf(template -> template.id.equals(id));
            saveOwn();
            publish();
        });
    }

    private void loadLocal() {
        final byte[] editsData = readLocal(SupportTemplatesLocal.EDITS_FILE_NAME);
        if (editsData != null) {
            try {
                edits = SupportTemplatesLocal.decodeEdits(editsData);
            } catch (RuntimeException e) {
                log.log("could not read " + SupportTemplatesLocal.EDITS_FILE_NAME);
            }
        }
        final byte[] ownData = readLocal(SupportTemplatesLocal.OWN_FILE_NAME);
        if (ownData != null) {
            try {
                own.addAll(SupportTemplatesLocal.decodeOwn(ownData));
            } catch (RuntimeException e) {
                log.log("could not read " + SupportTemplatesLocal.OWN_FILE_NAME);
            }
        }
    }

    private byte[] readLocal(String name) {
        final File file = new File(folder, name);
        if (!file.isFile()) {
            return null;
        }
        try (InputStream input = new FileInputStream(file)) {
            return SupportTemplatesLoad.readCapped(input);
        } catch (IOException e) {
            log.log("could not read " + name);
            return null;
        }
    }

    private void saveLocal(String name, byte[] data) {
        final File file = new File(folder, name);
        try {
            if (data == null) {
                if (file.exists() && !file.delete()) {
                    throw new IOException("cannot delete " + file);
                }
                return;
            }
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("cannot create " + folder);
            }
            final File temporary = new File(folder, name + TEMPORARY_SUFFIX);
            try (OutputStream output = new FileOutputStream(temporary)) {
                output.write(data);
                output.flush();
            }
            if (!temporary.renameTo(file)) {
                temporary.delete();
                throw new IOException("cannot write " + file);
            }
        } catch (IOException e) {
            log.log("could not save " + name);
        }
    }

    private void saveEdits() {
        saveLocal(
            SupportTemplatesLocal.EDITS_FILE_NAME,
            edits.isEmpty() ? null : SupportTemplatesLocal.encodeEdits(edits)
        );
    }

    private void saveOwn() {
        saveLocal(
            SupportTemplatesLocal.OWN_FILE_NAME,
            own.isEmpty() ? null : SupportTemplatesLocal.encodeOwn(own)
        );
    }

    public void close(boolean deleteFiles) {
        queue.execute(() -> {
            closed = true;
            operationsAfterRun.clear();
            completions.clear();
            if (deleteFiles) {
                deleteFolder(folder);
            }
        });
    }

    public static void deleteFolder(File folder) {
        final File[] children = folder.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) {
                    deleteFolder(child);
                } else {
                    child.delete();
                }
            }
        }
        folder.delete();
    }

    private void whenIdle(Runnable operation) {
        queue.execute(() -> {
            if (closed) {
                return;
            }
            if (isRunning) {
                operationsAfterRun.add(operation);
            } else {
                operation.run();
                if (reloadAfterRun) {
                    startRun();
                }
            }
        });
    }

    private SupportTemplatesError importFile(Source source) {
        final String name = source.name();
        if (!SupportTemplatesFile.isFileName(name)) {
            return SupportTemplatesError.file(SupportTemplatesError.Kind.WRONG_NAME, name);
        }
        final byte[] data;
        try {
            data = source.read();
        } catch (IOException | RuntimeException e) {
            return SupportTemplatesError.file(SupportTemplatesError.Kind.IMPORT_FAILED, name);
        }
        final SupportTemplatesLoad.Parsed parsed = SupportTemplatesLoad.parse(data);
        if (parsed.problem != null) {
            return SupportTemplatesError.file(parsed.problem, name);
        }
        try {
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("cannot create " + folder);
            }
            write(data, name);
        } catch (IOException e) {
            return SupportTemplatesError.file(SupportTemplatesError.Kind.IMPORT_FAILED, name);
        }
        return null;
    }

    private void write(byte[] data, String name) throws IOException {
        final File file = new File(folder, name);
        if (file.exists()) {
            final File old = new File(folder, name + OLD_SUFFIX);
            if (old.exists() && !old.delete()) {
                throw new IOException("cannot replace " + old);
            }
            copy(file, old);
        }
        final File temporary = new File(folder, name + TEMPORARY_SUFFIX);
        try (OutputStream output = new FileOutputStream(temporary)) {
            output.write(data);
            output.flush();
        }
        if (!temporary.renameTo(file)) {
            temporary.delete();
            throw new IOException("cannot write " + file);
        }
    }

    private static void copy(File from, File to) throws IOException {
        try (InputStream input = new FileInputStream(from);
             OutputStream output = new FileOutputStream(to)) {
            final byte[] buffer = new byte[COPY_BUFFER_SIZE];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
        }
    }

    private void startRun() {
        isRunning = true;
        reloadAfterRun = false;
        errors.clear();
        updatedFiles.clear();
        files = readFiles();
        publish();

        final List<String[]> requests = new ArrayList<>();
        for (Map.Entry<String, SupportTemplatesFile> entry : files.entrySet()) {
            final String url = entry.getValue().url;
            if (url.isEmpty()) {
                continue;
            }
            if (SupportTemplatesLoad.isFetchableUrl(url)) {
                requests.add(new String[] { entry.getKey(), url });
            } else {
                errors.add(SupportTemplatesError.url(
                    SupportTemplatesError.Kind.INVALID_URL, entry.getKey(), url
                ));
            }
        }
        log.log("read " + files.size() + " files, fetching " + requests.size());
        if (requests.isEmpty()) {
            finishRun();
            return;
        }
        final int[] remaining = { requests.size() };
        for (String[] request : requests) {
            fetch.fetch(request[1], result -> queue.execute(() -> {
                applyFetch(request[0], request[1], result);
                remaining[0]--;
                if (remaining[0] == 0) {
                    finishRun();
                }
            }));
        }
    }

    private Map<String, SupportTemplatesFile> readFiles() {
        final Map<String, SupportTemplatesFile> result = new TreeMap<>();
        final String[] names = folder.list();
        if (names == null) {
            return result;
        }
        Arrays.sort(names);
        for (String name : names) {
            if (!SupportTemplatesFile.isFileName(name)) {
                continue;
            }
            final byte[] data;
            try (InputStream input = new FileInputStream(new File(folder, name))) {
                data = SupportTemplatesLoad.readCapped(input);
            } catch (IOException e) {
                errors.add(SupportTemplatesError.file(SupportTemplatesError.Kind.UNREADABLE, name));
                continue;
            }
            final SupportTemplatesLoad.Parsed parsed = SupportTemplatesLoad.parse(data);
            if (parsed.file != null) {
                result.put(name, parsed.file);
            } else {
                errors.add(SupportTemplatesError.file(parsed.problem, name));
            }
        }
        return result;
    }

    private void applyFetch(String name, String url, SupportTemplatesFetch.Result result) {
        final SupportTemplatesFile existing = files.get(name);
        if (existing == null || closed) {
            return;
        }
        if (result.problem != null) {
            errors.add(SupportTemplatesError.fetch(name, url, result));
            log.log("'" + name + "' update failed");
            return;
        }
        final SupportTemplatesLoad.Parsed parsed = SupportTemplatesLoad.parse(result.data);
        if (parsed.file == null || parsed.file.questions.isEmpty()) {
            final Kind kind = parsed.problem == Kind.NOT_TEXT
                ? Kind.UPDATE_NOT_TEXT
                : Kind.UPDATE_NO_TEMPLATES;
            errors.add(SupportTemplatesError.url(kind, name, url));
            log.log("'" + name + "' update failed");
            return;
        }
        final SupportTemplatesFile merged =
            SupportTemplatesUpdate.keepingOwnData(parsed.file, existing);
        final SupportTemplatesDelta delta = SupportTemplatesUpdate.delta(existing, merged);
        log.log("'" + name + "' fetched: " + delta.added.size() + " added, "
            + delta.changed.size() + " changed, " + delta.removed.size() + " removed");
        if (!delta.isEmpty()) {
            try {
                write(
                    SupportTemplatesUpdate.rewrittenFile(result.data, existing.url, delta.keys),
                    name
                );
            } catch (IOException e) {
                errors.add(SupportTemplatesError.file(Kind.SAVE_FAILED, name));
                return;
            }
            notify.updated(name, delta);
            updatedFiles.add(name);
        }
        files.put(name, merged);
    }

    private void finishRun() {
        isRunning = false;
        final List<Runnable> operations = new ArrayList<>(operationsAfterRun);
        operationsAfterRun.clear();
        for (Runnable operation : operations) {
            operation.run();
        }
        if (reloadAfterRun) {
            startRun();
            return;
        }
        publish();
        final ReloadResult result = new ReloadResult(errors, updatedFiles);
        final List<ResultCallback> callbacks = new ArrayList<>(completions);
        completions.clear();
        if (!callbacks.isEmpty()) {
            main.execute(() -> {
                for (ResultCallback callback : callbacks) {
                    callback.done(result);
                }
            });
        }
    }

    private void publish() {
        final Map<String, SupportTemplatesFile> effective = new TreeMap<>();
        final List<FileInfo> infos = new ArrayList<>();
        for (Map.Entry<String, SupportTemplatesFile> entry : files.entrySet()) {
            final Map<String, SupportTemplateEdit> fileEdits = edits.get(entry.getKey());
            effective.put(entry.getKey(), fileEdits == null
                ? entry.getValue()
                : SupportTemplatesEdits.applying(entry.getValue(), fileEdits));
            infos.add(new FileInfo(
                entry.getKey(),
                entry.getValue().questions.size(),
                entry.getValue().url,
                SupportTemplatesEdits.editCount(entry.getValue(), fileEdits)
            ));
        }
        if (!own.isEmpty()) {
            effective.put(SupportTemplatesEdits.OWN_FILE_NAME, SupportTemplatesEdits.ownFile(own));
        }
        revision++;
        final State state = new State(infos, own.size(), revision, isRunning, errors);
        final List<StateListener> callbacks;
        final boolean changed;
        synchronized (lock) {
            currentTemplates = new SupportTemplates(effective);
            currentFiles = Collections.unmodifiableMap(new TreeMap<>(files));
            currentEdits = copied(edits);
            currentOwn = Collections.unmodifiableList(new ArrayList<>(own));
            changed = !currentState.equals(state);
            currentState = state;
            callbacks = new ArrayList<>(listeners);
        }
        if (changed) {
            main.execute(() -> {
                for (StateListener callback : callbacks) {
                    callback.changed(state);
                }
            });
        }
    }

    private static Map<String, Map<String, SupportTemplateEdit>> copied(
        Map<String, Map<String, SupportTemplateEdit>> edits
    ) {
        final Map<String, Map<String, SupportTemplateEdit>> result = new TreeMap<>();
        for (Map.Entry<String, Map<String, SupportTemplateEdit>> entry : edits.entrySet()) {
            result.put(
                entry.getKey(), Collections.unmodifiableMap(new TreeMap<>(entry.getValue()))
            );
        }
        return Collections.unmodifiableMap(result);
    }
}
