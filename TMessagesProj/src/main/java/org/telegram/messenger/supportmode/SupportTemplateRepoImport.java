package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SupportTemplateRepoImport {

    public enum Problem {
        INVALID_URL,
        FETCH,
        NOT_A_LIST
    }

    public static final class Opened {
        public final SupportTemplateRepo repo;
        public final Problem problem;
        public final SupportTemplatesFileChangeError fetchError;

        private Opened(
            SupportTemplateRepo repo,
            Problem problem,
            SupportTemplatesFileChangeError fetchError
        ) {
            this.repo = repo;
            this.problem = problem;
            this.fetchError = fetchError;
        }
    }

    public static final class Failure {
        public final String fileName;
        public final String url;
        public final SupportTemplatesFileChangeError error;

        Failure(String fileName, String url, SupportTemplatesFileChangeError error) {
            this.fileName = fileName;
            this.url = url;
            this.error = error;
        }
    }

    public interface OpenCallback {
        void done(Opened opened);
    }

    public interface DownloadCallback {
        void done(List<SupportTemplatesManager.Source> sources, List<Failure> failures);
    }

    private SupportTemplateRepoImport() {
    }

    static void open(SupportTemplatesFetch fetch, String url, OpenCallback callback) {
        final String trimmed = SupportTemplatesText.trimmed(url);
        if (!SupportTemplatesLoad.isFetchableUrl(trimmed)) {
            callback.done(new Opened(null, Problem.INVALID_URL, null));
            return;
        }
        fetch.fetch(trimmed, result -> {
            if (result.problem != null) {
                callback.done(new Opened(
                    null, Problem.FETCH, SupportTemplatesFileChangeError.fetch(result)
                ));
                return;
            }
            final SupportTemplateRepo repo = SupportTemplateRepo.parse(trimmed, result.data);
            callback.done(repo != null
                ? new Opened(repo, null, null)
                : new Opened(null, Problem.NOT_A_LIST, null));
        });
    }

    static void download(
        SupportTemplatesFetch fetch,
        List<SupportTemplateRepo.Entry> entries,
        DownloadCallback callback
    ) {
        if (entries.isEmpty()) {
            callback.done(Collections.emptyList(), Collections.emptyList());
            return;
        }
        final SupportTemplatesFetch.Result[] results =
            new SupportTemplatesFetch.Result[entries.size()];
        final int[] remaining = { entries.size() };
        for (int i = 0; i < entries.size(); i++) {
            final int index = i;
            fetch.fetch(entries.get(i).url, result -> {
                synchronized (results) {
                    results[index] = result;
                    remaining[0]--;
                    if (remaining[0] > 0) {
                        return;
                    }
                }
                finish(entries, results, callback);
            });
        }
    }

    private static void finish(
        List<SupportTemplateRepo.Entry> entries,
        SupportTemplatesFetch.Result[] results,
        DownloadCallback callback
    ) {
        final List<SupportTemplatesManager.Source> sources = new ArrayList<>();
        final List<Failure> failures = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            final SupportTemplateRepo.Entry entry = entries.get(i);
            final SupportTemplatesFetch.Result result = results[i];
            if (result.problem != null) {
                failures.add(new Failure(
                    entry.fileName, entry.url, SupportTemplatesFileChangeError.fetch(result)
                ));
                continue;
            }
            final SupportTemplatesLoad.Parsed parsed = SupportTemplatesLoad.parse(result.data);
            if (parsed.file == null || parsed.file.questions.isEmpty()) {
                final SupportTemplatesFileChangeError.Problem problem =
                    parsed.problem == SupportTemplatesError.Kind.NOT_TEXT
                        ? SupportTemplatesFileChangeError.Problem.NOT_TEXT
                        : SupportTemplatesFileChangeError.Problem.NO_TEMPLATES;
                failures.add(new Failure(
                    entry.fileName, entry.url, SupportTemplatesFileChangeError.of(problem)
                ));
                continue;
            }
            sources.add(new Downloaded(entry.fileName, SupportTemplatesUpdate.rewrittenFile(
                result.data, entry.url, Collections.emptyMap()
            )));
        }
        callback.done(sources, failures);
    }

    private static final class Downloaded implements SupportTemplatesManager.Source {
        private final String name;
        private final byte[] data;

        Downloaded(String name, byte[] data) {
            this.name = name;
            this.data = data;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public byte[] read() {
            return data;
        }
    }
}
