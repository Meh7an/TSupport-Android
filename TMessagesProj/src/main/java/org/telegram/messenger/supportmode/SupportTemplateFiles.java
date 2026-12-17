package org.telegram.messenger.supportmode;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.Utilities;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public final class SupportTemplateFiles extends BaseController {

    private static final String FOLDER_NAME = "TEMPLATES";
    private static final String ACCOUNT_FOLDER_PREFIX = "account";
    private static final String EXPORT_MODE = "wt";

    public interface RepoImportCallback {
        void done(
            List<SupportTemplateRepoImport.Failure> failures,
            SupportTemplatesManager.ReloadResult result
        );
    }

    private final SupportTemplatesFetch fetch = new SupportTemplatesHttpFetch();
    private final SupportTemplatesManager manager;
    private final SupportTemplateRepos repos;

    SupportTemplateFiles(int accountNum) {
        super(accountNum);
        final SupportTemplatesNotice notice = new SupportTemplatesNotice(accountNum);
        repos = new SupportTemplateRepos(folder(accountNum));
        manager = new SupportTemplatesManager(
            folder(accountNum),
            fetch,
            notice::post,
            text -> FileLog.d("SupportTemplates account " + accountNum + " " + text),
            Executors.newSingleThreadExecutor(),
            AndroidUtilities::runOnUIThread
        );
        manager.addStateListener(state -> getNotificationCenter().postNotificationName(
            NotificationCenter.supportTemplatesDidChange
        ));
    }

    static File folder(int accountNum) {
        File base = ApplicationLoader.getFilesDirFixed();
        if (accountNum != 0) {
            base = new File(base, ACCOUNT_FOLDER_PREFIX + accountNum + "/");
        }
        return new File(base, FOLDER_NAME);
    }

    public SupportTemplates templates() {
        return manager.templates();
    }

    public SupportTemplatesManager.State state() {
        return manager.state();
    }

    public void reload(SupportTemplatesManager.ResultCallback completion) {
        manager.reload(completion);
    }

    public void importFiles(List<Uri> uris, SupportTemplatesManager.ResultCallback completion) {
        final ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
        final List<SupportTemplatesManager.Source> sources = new ArrayList<>();
        for (Uri uri : uris) {
            sources.add(new PickedFile(resolver, uri));
        }
        manager.importFiles(sources, completion);
    }

    public void removeFile(String name) {
        manager.removeFile(name);
    }

    public List<SupportTemplateRepos.Saved> repos() {
        return repos.list();
    }

    public boolean hasRepo(String url) {
        return repos.contains(SupportTemplatesText.trimmed(url));
    }

    public void openRepo(String url, SupportTemplateRepoImport.OpenCallback completion) {
        SupportTemplateRepoImport.open(fetch, url, opened -> {
            if (opened.repo == null) {
                AndroidUtilities.runOnUIThread(() -> completion.done(opened));
                return;
            }
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    repos.save(SupportTemplateRepos.Saved.of(opened.repo));
                } catch (IOException e) {
                    FileLog.e(e);
                }
                AndroidUtilities.runOnUIThread(() -> {
                    postTemplatesChanged();
                    completion.done(opened);
                });
            });
        });
    }

    public void removeRepo(String url) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                repos.remove(url);
            } catch (IOException e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(this::postTemplatesChanged);
        });
    }

    public void importFromRepo(
        List<SupportTemplateRepo.Entry> entries,
        RepoImportCallback completion
    ) {
        SupportTemplateRepoImport.download(fetch, entries, (sources, failures) ->
            manager.importFiles(sources, result -> completion.done(failures, result))
        );
    }

    private void postTemplatesChanged() {
        getNotificationCenter().postNotificationName(NotificationCenter.supportTemplatesDidChange);
    }

    public void changeFile(
        String name,
        String newName,
        String url,
        SupportTemplatesManager.ChangeCallback completion
    ) {
        manager.changeFile(name, newName, url, completion);
    }

    public String exportText(String fileName) {
        return fileName != null ? manager.exportText(fileName) : manager.ownExportText();
    }

    public void export(String fileName, Uri uri, Utilities.Callback<Boolean> done) {
        final ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
        final byte[] data = exportText(fileName).getBytes(StandardCharsets.UTF_8);
        Utilities.globalQueue.postRunnable(() -> {
            boolean saved = false;
            try (OutputStream output = resolver.openOutputStream(uri, EXPORT_MODE)) {
                if (output == null) {
                    throw new FileNotFoundException(uri.toString());
                }
                output.write(data);
                output.flush();
                saved = true;
            } catch (IOException | RuntimeException e) {
                FileLog.e(e);
            }
            final boolean result = saved;
            AndroidUtilities.runOnUIThread(() -> done.run(result));
        });
    }

    public List<SupportTemplatesListEntry> listEntries(String fileName) {
        return manager.listEntries(fileName);
    }

    public List<SupportTemplatesListEntry> ownEntries() {
        return manager.ownEntries();
    }

    public SupportOwnTemplate ownTemplate(String id) {
        return manager.ownTemplate(id);
    }

    public void setEdit(String fileName, String id, SupportTemplateEdit edit) {
        manager.setEdit(fileName, id, edit);
    }

    public void restoreDefaults(String fileName) {
        manager.restoreDefaults(fileName);
    }

    public void saveOwnTemplate(SupportOwnTemplate template) {
        manager.saveOwnTemplate(template);
    }

    public void removeOwnTemplate(String id) {
        manager.removeOwnTemplate(id);
    }

    void close(boolean deleteFiles) {
        if (deleteFiles) {
            repos.close();
        }
        manager.close(deleteFiles);
    }

    private static final class PickedFile implements SupportTemplatesManager.Source {
        private final ContentResolver resolver;
        private final Uri uri;

        PickedFile(ContentResolver resolver, Uri uri) {
            this.resolver = resolver;
            this.uri = uri;
        }

        @Override
        public String name() {
            try (Cursor cursor = resolver.query(
                uri, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null
            )) {
                if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) {
                    return cursor.getString(0);
                }
            } catch (RuntimeException e) {
                FileLog.e(e);
            }
            final String segment = uri.getLastPathSegment();
            return segment != null ? segment : "";
        }

        @Override
        public byte[] read() throws IOException {
            try (InputStream input = resolver.openInputStream(uri)) {
                if (input == null) {
                    throw new FileNotFoundException(uri.toString());
                }
                return SupportTemplatesLoad.readCapped(input);
            }
        }
    }
}
