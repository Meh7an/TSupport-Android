package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.parse;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.questions;
import static org.telegram.messenger.supportmode.SupportTemplatesUpdateTest.DOWNLOADED_FILE;
import static org.telegram.messenger.supportmode.SupportTemplatesUpdateTest.EXISTING_FILE;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.telegram.messenger.supportmode.SupportTemplatesError.Kind;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class SupportTemplatesManagerTest {

    private static final String MAIN_URL = "https://example.com/tl_main.txt";
    private static final long WAIT_SECONDS = 10;

    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    private File folder;
    private ExecutorService queue;
    private final Map<String, SupportTemplatesFetch.Result> responses = new ConcurrentHashMap<>();
    private final List<String> fetched = new CopyOnWriteArrayList<>();
    private final List<String> notifiedNames = new CopyOnWriteArrayList<>();
    private final List<SupportTemplatesDelta> notifiedDeltas = new CopyOnWriteArrayList<>();

    @Before
    public void setUp() {
        folder = new File(temporary.getRoot(), "TEMPLATES");
        queue = Executors.newSingleThreadExecutor();
    }

    @After
    public void tearDown() {
        queue.shutdownNow();
    }

    private SupportTemplatesManager makeManager() {
        return makeManager((url, callback) -> {
            fetched.add(url);
            final SupportTemplatesFetch.Result response = responses.get(url);
            callback.done(response != null
                ? response
                : SupportTemplatesFetch.Result.network("no response"));
        });
    }

    private SupportTemplatesManager makeManager(SupportTemplatesFetch fetch) {
        return new SupportTemplatesManager(
            folder,
            fetch,
            (name, delta) -> {
                notifiedNames.add(name);
                notifiedDeltas.add(delta);
            },
            text -> { },
            queue,
            Runnable::run
        );
    }

    private static SupportTemplatesManager.Source picked(String name, byte[] data) {
        return new SupportTemplatesManager.Source() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public byte[] read() {
                return data;
            }
        };
    }

    private static SupportTemplatesManager.Source picked(String name, String text) {
        return picked(name, text.getBytes(StandardCharsets.UTF_8));
    }

    private static SupportTemplatesManager.ReloadResult await(
        CountDownLatch done,
        AtomicReference<SupportTemplatesManager.ReloadResult> result
    ) throws InterruptedException {
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS));
        return result.get();
    }

    private static SupportTemplatesManager.ReloadResult importFiles(
        SupportTemplatesManager manager,
        SupportTemplatesManager.Source... sources
    ) throws InterruptedException {
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<SupportTemplatesManager.ReloadResult> result =
            new AtomicReference<>();
        manager.importFiles(Arrays.asList(sources), value -> {
            result.set(value);
            done.countDown();
        });
        return await(done, result);
    }

    private static SupportTemplatesManager.ReloadResult reload(SupportTemplatesManager manager)
        throws InterruptedException {
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<SupportTemplatesManager.ReloadResult> result =
            new AtomicReference<>();
        manager.reload(value -> {
            result.set(value);
            done.countDown();
        });
        return await(done, result);
    }

    private SupportTemplatesFile stored(String name) throws IOException {
        final File file = new File(folder, name);
        return file.exists() ? SupportTemplatesFile.parse(Files.readAllBytes(file.toPath())) : null;
    }

    private boolean fileExists(String name) {
        return new File(folder, name).exists();
    }

    private static List<String> names(List<SupportTemplatesManager.FileInfo> files) {
        final List<String> names = new ArrayList<>();
        for (SupportTemplatesManager.FileInfo file : files) {
            names.add(file.name);
        }
        return names;
    }

    private static String valueOf(SupportTemplatesManager manager, String key) {
        final SupportTemplates.KeyMatch match = manager.templates().matchExact(key);
        return match == null ? null : match.question.value;
    }

    @Test
    public void noFolderIsNoFilesNoErrorsAndNoFetch() throws InterruptedException {
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result = reload(manager);
        assertEquals(Collections.emptyList(), result.errors);
        assertEquals(Collections.emptyList(), manager.state().files);
        assertEquals(Collections.emptyList(), fetched);
    }

    @Test
    public void importLoadsTheFileAndAFileWithoutUrlFetchesNothing() throws InterruptedException {
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result = importFiles(
            manager, picked("TL_one.TXT", "{QUESTION}\nA\n{KEYS}\nkey\n{VALUE}\nB")
        );
        assertEquals(Collections.emptyList(), result.errors);
        assertEquals(
            Collections.singletonList(new SupportTemplatesManager.FileInfo("TL_one.TXT", 1, false)),
            manager.state().files
        );
        assertEquals("B", valueOf(manager, "key"));
        assertEquals(Collections.emptyList(), fetched);
    }

    @Test
    public void importRefusesWrongNameBrokenFilesAndKeepsTheGoodOne() throws InterruptedException {
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result = importFiles(
            manager,
            picked("notes.txt", "{QUESTION}\nA\n{VALUE}\nB"),
            picked("tl_garbage.txt", "just some words\nwith no tokens"),
            picked("tl_binary.txt", new byte[] { (byte) 0xFF, (byte) 0xFE, 0x00, 0x41 }),
            picked("tl_good.txt", "{QUESTION}\nA\n{VALUE}\nB")
        );
        assertEquals(Arrays.asList(
            SupportTemplatesError.file(Kind.WRONG_NAME, "notes.txt"),
            SupportTemplatesError.file(Kind.NO_TEMPLATES, "tl_garbage.txt"),
            SupportTemplatesError.file(Kind.NOT_TEXT, "tl_binary.txt")
        ), result.errors);
        assertEquals(Collections.singletonList("tl_good.txt"), names(manager.state().files));
        assertFalse(fileExists("tl_garbage.txt"));
        assertFalse(fileExists("notes.txt"));
    }

    @Test
    public void allRefusedStillCompletes() throws InterruptedException {
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result =
            importFiles(manager, picked("notes.txt", "x"));
        assertEquals(1, result.errors.size());
        assertEquals(Collections.emptyList(), manager.state().files);
    }

    @Test
    public void importOverSameNameKeepsAnOldCopy() throws InterruptedException, IOException {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nFirst\n{VALUE}\nB"));
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nSecond\n{VALUE}\nB"));
        assertNotNull(stored("tl_one.txt").questions.get("second"));
        assertNotNull(stored("tl_one.txt.old").questions.get("first"));
        assertEquals(Collections.singletonList("tl_one.txt"), names(manager.state().files));
    }

    @Test
    public void updateRewritesKeepsOldCopyNotifiesAndUpdatesSearch()
        throws InterruptedException, IOException {
        responses.put(MAIN_URL, success(DOWNLOADED_FILE));
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result =
            importFiles(manager, picked("tl_main.txt", EXISTING_FILE));
        assertEquals(Collections.emptyList(), result.errors);
        assertEquals(Collections.singletonList("tl_main.txt"), result.updatedFiles);
        assertEquals(Collections.singletonList(MAIN_URL), fetched);

        assertEquals(parse(EXISTING_FILE), stored("tl_main.txt.old"));
        final SupportTemplatesFile file = stored("tl_main.txt");
        assertEquals(MAIN_URL, file.url);
        assertEquals(
            Arrays.asList("own reset", "Own Pass"),
            file.questions.get("resetpassword").originalKeys
        );
        assertNull(file.questions.get("oldquestion"));

        assertEquals(Collections.singletonList("tl_main.txt"), notifiedNames);
        final SupportTemplatesDelta delta = notifiedDeltas.get(0);
        assertEquals(Collections.singletonList("New question"), questions(delta.added));
        assertEquals(Collections.singletonList("Reset password"), questions(delta.changed));
        assertEquals(Collections.singletonList("Old question"), questions(delta.removed));

        assertEquals("Open Settings, then Reset.", valueOf(manager, "own reset"));
        assertNull(valueOf(manager, "remote reset"));
        assertEquals("New answer.", valueOf(manager, "remote new"));
        assertNull(valueOf(manager, "own old"));
    }

    @Test
    public void secondUpdateWithSameContentChangesNothing()
        throws InterruptedException, IOException {
        responses.put(MAIN_URL, success(DOWNLOADED_FILE));
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_main.txt", EXISTING_FILE));
        final SupportTemplatesManager.ReloadResult result = reload(manager);
        assertEquals(Collections.emptyList(), result.errors);
        assertEquals(Collections.emptyList(), result.updatedFiles);
        assertEquals(1, notifiedNames.size());
        assertEquals(parse(EXISTING_FILE), stored("tl_main.txt.old"));
    }

    @Test
    public void failedFetchChangesNothingReportsAndDoesNotBlockTheNextReload()
        throws InterruptedException {
        responses.put(MAIN_URL, SupportTemplatesFetch.Result.http(404));
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result =
            importFiles(manager, picked("tl_main.txt", EXISTING_FILE));
        assertEquals(Collections.singletonList(SupportTemplatesError.fetch(
            "tl_main.txt", MAIN_URL, SupportTemplatesFetch.Result.http(404)
        )), result.errors);
        assertEquals(Kind.UPDATE_HTTP, result.errors.get(0).kind);
        assertEquals(404, result.errors.get(0).status);
        assertEquals(result.errors, manager.state().errors);
        assertEquals(0, notifiedNames.size());
        assertFalse(fileExists("tl_main.txt.old"));
        assertEquals("Open Settings.", valueOf(manager, "own reset"));

        responses.put(MAIN_URL, success(DOWNLOADED_FILE));
        final SupportTemplatesManager.ReloadResult second = reload(manager);
        assertEquals(Collections.emptyList(), second.errors);
        assertEquals(Collections.singletonList("tl_main.txt"), second.updatedFiles);
        assertEquals(Collections.emptyList(), manager.state().errors);
    }

    @Test
    public void downloadWithoutQuestionsIsAFailureAndKeepsTheFile()
        throws InterruptedException, IOException {
        responses.put(MAIN_URL, success("<html>Sign in to this network</html>"));
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result =
            importFiles(manager, picked("tl_main.txt", EXISTING_FILE));
        assertEquals(Collections.singletonList(SupportTemplatesError.url(
            Kind.UPDATE_NO_TEMPLATES, "tl_main.txt", MAIN_URL
        )), result.errors);
        assertEquals(parse(EXISTING_FILE), stored("tl_main.txt"));
        assertEquals(0, notifiedNames.size());
    }

    @Test
    public void unsupportedUrlSchemeIsNotFetched() throws InterruptedException {
        final SupportTemplatesManager manager = makeManager();
        final SupportTemplatesManager.ReloadResult result = importFiles(
            manager, picked("tl_one.txt", "{URL}\nfile:///etc/hosts\n{QUESTION}\nA\n{VALUE}\nB")
        );
        assertEquals(Collections.singletonList(SupportTemplatesError.url(
            Kind.INVALID_URL, "tl_one.txt", "file:///etc/hosts"
        )), result.errors);
        assertEquals(Collections.emptyList(), fetched);
    }

    @Test
    public void removingAFileDropsItsOldCopyAndItsTemplates() throws InterruptedException {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nkey\n{VALUE}\nB"));
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nkey\n{VALUE}\nC"));
        manager.removeFile("tl_one.txt");
        assertEquals(Collections.emptyList(), reload(manager).errors);
        assertFalse(fileExists("tl_one.txt"));
        assertFalse(fileExists("tl_one.txt.old"));
        assertNull(valueOf(manager, "key"));
        assertEquals(Collections.emptyList(), manager.state().files);
    }

    @Test
    public void reloadDuringAFetchWaitsAndRunsOnceMore() throws InterruptedException, IOException {
        final String url = "https://example.com/tl_one.txt";
        final AtomicReference<SupportTemplatesFetch.Callback> pending = new AtomicReference<>();
        final AtomicInteger fetchCount = new AtomicInteger();
        final CountDownLatch first = new CountDownLatch(1);
        final SupportTemplatesManager manager = makeManager((requested, callback) -> {
            if (fetchCount.incrementAndGet() == 1) {
                pending.set(callback);
                first.countDown();
            } else {
                callback.done(success("{QUESTION}\nA\n{VALUE}\nB"));
            }
        });
        assertTrue(folder.mkdirs());
        Files.write(
            new File(folder, "tl_one.txt").toPath(),
            ("{URL}\n" + url + "\n{QUESTION}\nA\n{VALUE}\nB").getBytes(StandardCharsets.UTF_8)
        );

        manager.reload(null);
        assertTrue(first.await(WAIT_SECONDS, TimeUnit.SECONDS));
        assertTrue(manager.state().isReloading);

        final CountDownLatch done = new CountDownLatch(1);
        manager.reload(result -> done.countDown());
        pending.get().done(success("{QUESTION}\nA\n{VALUE}\nB"));
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS));
        assertEquals(2, fetchCount.get());
        assertFalse(manager.state().isReloading);
    }

    @Test
    public void closingWithDeleteRemovesTheFolder() throws InterruptedException {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nB"));
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nC"));
        manager.close(true);
        final CountDownLatch done = new CountDownLatch(1);
        queue.execute(done::countDown);
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS));
        assertFalse(folder.exists());
    }

    private static SupportTemplatesFetch.Result success(String text) {
        return SupportTemplatesFetch.Result.success(text.getBytes(StandardCharsets.UTF_8));
    }
}
