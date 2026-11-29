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
    private static final String TWO_TEMPLATES =
        "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB\n{QUESTION}\nC\n{KEYS}\nkc\n{VALUE}\nD";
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
            Collections.singletonList(
                new SupportTemplatesManager.FileInfo("TL_one.TXT", 1, "", 0)
            ),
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

    @Test
    public void editOverridesTheFileAndSurvivesARelaunch() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(
            manager, picked("tl_one.txt", "{QUESTION}\nHello\n{KEYS}\nhi\n{VALUE}\nOld answer")
        );
        manager.setEdit("tl_one.txt", "hello", new SupportTemplateEdit(
            null, "New answer\n", Collections.singletonList("hey"),
            Collections.singletonList("hi"), false
        ));
        reload(manager);
        assertNull(valueOf(manager, "hi"));
        assertEquals("New answer", valueOf(manager, "hey"));
        assertEquals(1, manager.state().files.get(0).editCount);
        assertEquals(
            Collections.singletonList(SupportTemplatesListEntry.Status.EDITED),
            statuses(manager.listEntries("tl_one.txt"))
        );
        assertEquals("Old answer", stored("tl_one.txt").questions.get("hello").value);

        final SupportTemplatesManager relaunched = makeManager();
        reload(relaunched);
        assertEquals("New answer", valueOf(relaunched, "hey"));
    }

    @Test
    public void anEditEqualToTheFileIsDroppedAndRestoreDefaultsDropsAll() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", TWO_TEMPLATES));
        final SupportTemplatesQuestion original = SupportTemplatesEdits.question(
            "A", Collections.singletonList("ka"), "B"
        );
        manager.setEdit("tl_one.txt", "a", SupportTemplateEdit.of(
            original, "A", Collections.singletonList("ka"), "B"
        ));
        manager.setEdit("tl_one.txt", "c", SupportTemplateEdit.REMOVAL);
        reload(manager);
        assertEquals(1, manager.state().files.get(0).editCount);
        assertNull(valueOf(manager, "kc"));
        assertEquals(
            Arrays.asList(
                SupportTemplatesListEntry.Status.REMOVED, SupportTemplatesListEntry.Status.ORIGINAL
            ),
            statuses(manager.listEntries("tl_one.txt"))
        );

        manager.restoreDefaults("tl_one.txt");
        reload(manager);
        assertEquals(0, manager.state().files.get(0).editCount);
        assertEquals("D", valueOf(manager, "kc"));
        assertFalse(fileExists(SupportTemplatesLocal.EDITS_FILE_NAME));
    }

    @Test
    public void editSurvivesAUrlUpdate() throws Exception {
        final String url = "https://example.com/one.txt";
        responses.put(url, success("{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nServer two"));
        final SupportTemplatesManager manager = makeManager();
        place("tl_one.txt", "{URL}\n" + url + "\n{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nServer one");
        reload(manager);
        manager.setEdit("tl_one.txt", "a", valueEdit("Mine"));
        reload(manager);
        assertEquals("Server two", stored("tl_one.txt").questions.get("a").value);
        assertEquals("Mine", valueOf(manager, "ka"));
        assertEquals("Server two", manager.listEntries("tl_one.txt").get(0).original.value);
    }

    @Test
    public void removingAFileDropsItsEdits() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nB"));
        manager.setEdit("tl_one.txt", "a", valueEdit("C"));
        manager.removeFile("tl_one.txt");
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nB"));
        assertEquals(
            Collections.singletonList(SupportTemplatesListEntry.Status.ORIGINAL),
            statuses(manager.listEntries("tl_one.txt"))
        );
    }

    @Test
    public void ownTemplatesExpandAndAreListedInOrder() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        manager.saveOwnTemplate(new SupportOwnTemplate(
            "2", "Second", Collections.singletonList(" two "), "Answer two"
        ));
        manager.saveOwnTemplate(new SupportOwnTemplate(
            "1", "First", Collections.singletonList("one"), "Answer one"
        ));
        reload(manager);
        assertEquals("Answer two", valueOf(manager, "two"));
        assertEquals(Arrays.asList("2", "1"), ids(manager.ownEntries()));
        assertEquals(2, manager.state().ownTemplateCount);
        assertEquals(Collections.emptyList(), manager.state().files);

        manager.saveOwnTemplate(new SupportOwnTemplate(
            "2", "Second", Collections.singletonList("two"), "Changed"
        ));
        manager.removeOwnTemplate("1");
        reload(manager);
        assertEquals("Changed", valueOf(manager, "two"));
        assertNull(valueOf(manager, "one"));

        final SupportTemplatesManager relaunched = makeManager();
        reload(relaunched);
        final List<String> values = new ArrayList<>();
        for (SupportTemplatesListEntry entry : relaunched.ownEntries()) {
            values.add(entry.template.value);
        }
        assertEquals(Collections.singletonList("Changed"), values);
    }

    @Test
    public void anEditOfAVanishedQuestionWaitsForItsReturn() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        place("tl_one.txt", TWO_TEMPLATES);
        reload(manager);
        manager.setEdit("tl_one.txt", "a", valueEdit("Mine"));
        reload(manager);
        assertEquals(1, manager.state().files.get(0).editCount);

        place("tl_one.txt", "{QUESTION}\nC\n{KEYS}\nkc\n{VALUE}\nD");
        reload(manager);
        assertEquals(0, manager.state().files.get(0).editCount);
        assertNull(valueOf(manager, "ka"));
        assertEquals(
            Collections.singletonList(SupportTemplatesListEntry.Status.ORIGINAL),
            statuses(manager.listEntries("tl_one.txt"))
        );
        assertTrue(fileExists(SupportTemplatesLocal.EDITS_FILE_NAME));

        place("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB2");
        reload(manager);
        assertEquals(1, manager.state().files.get(0).editCount);
        assertEquals("Mine", valueOf(manager, "ka"));
        assertEquals("B2", manager.listEntries("tl_one.txt").get(0).original.value);
    }

    @Test
    public void editsOfAFileGoneFromTheFolderStayUnderItsName() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        place("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB");
        reload(manager);
        manager.setEdit("tl_one.txt", "a", valueEdit("Mine"));
        reload(manager);

        assertTrue(new File(folder, "tl_one.txt").renameTo(new File(folder, "tl_two.txt")));
        reload(manager);
        assertEquals(Collections.singletonList("tl_two.txt"), names(manager.state().files));
        assertEquals(0, manager.state().files.get(0).editCount);
        assertEquals("B", valueOf(manager, "ka"));
        assertTrue(fileExists(SupportTemplatesLocal.EDITS_FILE_NAME));

        assertTrue(new File(folder, "tl_two.txt").renameTo(new File(folder, "tl_one.txt")));
        reload(manager);
        assertEquals(1, manager.state().files.get(0).editCount);
        assertEquals("Mine", valueOf(manager, "ka"));
    }

    @Test
    public void aKeyOrTitleEditStillGetsAnswerUpdates() throws Exception {
        final String url = "https://example.com/one.txt";
        final String text = "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nOld A\n{QUESTION}\nC\n{KEYS}\nkc\n"
            + "{VALUE}\nOld C";
        responses.put(url, success(text));
        place("tl_one.txt", "{URL}\n" + url + "\n" + text);
        final SupportTemplatesManager manager = makeManager();
        reload(manager);
        final SupportTemplatesQuestion a = entry(manager.listEntries("tl_one.txt"), "a").original;
        final SupportTemplatesQuestion c = entry(manager.listEntries("tl_one.txt"), "c").original;
        manager.setEdit("tl_one.txt", "a", SupportTemplateEdit.of(
            a, "A", Arrays.asList("ka", "mine"), "Old A"
        ));
        manager.setEdit("tl_one.txt", "c", SupportTemplateEdit.of(
            c, "Renamed C", Collections.singletonList("kc"), "Old C"
        ));
        responses.put(url, success(
            "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nNew A\n{QUESTION}\nC\n{KEYS}\nkc\n{VALUE}\nNew C"
        ));
        reload(manager);
        assertEquals("New A", valueOf(manager, "mine"));
        assertEquals("New A", valueOf(manager, "ka"));
        assertEquals("Renamed C", manager.templates().matchExact("kc").question.question);
        assertEquals("New C", valueOf(manager, "kc"));
    }

    @Test
    public void aRemovedKeyStaysRemovedAndOtherKeysStay() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\nkb\n{VALUE}\nB"));
        final SupportTemplatesQuestion original = manager.listEntries("tl_one.txt").get(0).original;
        manager.setEdit("tl_one.txt", "a", SupportTemplateEdit.of(
            original, "A", Arrays.asList("kb", "kc"), "B"
        ));
        importFiles(
            manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\nkb\nkd\n{VALUE}\nB2")
        );
        assertNull(valueOf(manager, "ka"));
        assertEquals(
            Arrays.asList("kb", "kd", "kc"),
            manager.listEntries("tl_one.txt").get(0).template.originalKeys
        );
        assertEquals("B2", valueOf(manager, "kd"));
    }

    @Test
    public void editedTemplatesAreListedFirstAndRestoreTakesThemBack() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked(
            "tl_one.txt",
            "{QUESTION}\nA\n{VALUE}\n1\n{QUESTION}\nB\n{VALUE}\n2\n{QUESTION}\nC\n{VALUE}\n3"
        ));
        manager.setEdit("tl_one.txt", "c", valueEdit("edited"));
        manager.setEdit("tl_one.txt", "b", SupportTemplateEdit.REMOVAL);
        reload(manager);
        assertEquals(Arrays.asList("b", "c", "a"), ids(manager.listEntries("tl_one.txt")));
        manager.setEdit("tl_one.txt", "c", null);
        reload(manager);
        assertEquals(Arrays.asList("b", "a", "c"), ids(manager.listEntries("tl_one.txt")));
        manager.restoreDefaults("tl_one.txt");
        reload(manager);
        assertEquals(Arrays.asList("a", "b", "c"), ids(manager.listEntries("tl_one.txt")));
    }

    @Test
    public void aCorruptEditsFileIsIgnored() throws Exception {
        place("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB");
        place(SupportTemplatesLocal.EDITS_FILE_NAME, "{\"tl_one.txt\": [1]}");
        final SupportTemplatesManager manager = makeManager();
        reload(manager);
        assertEquals("B", valueOf(manager, "ka"));
        assertEquals(0, manager.state().files.get(0).editCount);
    }

    private static SupportTemplatesFileChangeError changeFile(
        SupportTemplatesManager manager,
        String name,
        String newName,
        String url
    ) throws InterruptedException {
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<SupportTemplatesFileChangeError> error = new AtomicReference<>();
        manager.changeFile(name, newName, url, value -> {
            error.set(value);
            done.countDown();
        });
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS));
        return error.get();
    }

    private static SupportTemplatesFileChangeError problem(
        SupportTemplatesFileChangeError.Problem problem
    ) {
        return SupportTemplatesFileChangeError.of(problem);
    }

    @Test
    public void renameMovesTheFileItsOldCopyAndItsEdits() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB"));
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB2"));
        manager.setEdit("tl_one.txt", "a", valueEdit("Mine"));
        assertNull(changeFile(manager, "tl_one.txt", "tl_two.txt", ""));
        assertFalse(fileExists("tl_one.txt"));
        assertFalse(fileExists("tl_one.txt.old"));
        assertTrue(fileExists("tl_two.txt.old"));
        assertEquals(Collections.singletonList("tl_two.txt"), names(manager.state().files));
        assertEquals(
            Collections.singletonList(SupportTemplatesListEntry.Status.EDITED),
            statuses(manager.listEntries("tl_two.txt"))
        );
        assertEquals("Mine", valueOf(manager, "ka"));
    }

    @Test
    public void renameReplacesAnOldCopyAtTheNewName() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nB"));
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nB2"));
        place("tl_two.txt.old", "{QUESTION}\nX\n{VALUE}\nStale");
        assertNull(changeFile(manager, "tl_one.txt", "tl_two.txt", ""));
        assertEquals("B", stored("tl_two.txt.old").questions.get("a").value);
    }

    @Test
    public void renameRefusesATakenOrWrongName() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(
            manager,
            picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nB"),
            picked("tl_two.txt", "{QUESTION}\nC\n{VALUE}\nD")
        );
        final SupportTemplatesFileChangeError taken =
            problem(SupportTemplatesFileChangeError.Problem.NAME_TAKEN);
        final SupportTemplatesFileChangeError wrong =
            problem(SupportTemplatesFileChangeError.Problem.WRONG_NAME);
        assertEquals(taken, changeFile(manager, "tl_one.txt", "TL_Two.txt", ""));
        assertEquals(wrong, changeFile(manager, "tl_one.txt", "notes.txt", ""));
        assertEquals(wrong, changeFile(manager, "tl_one.txt", "tl_a/b.txt", ""));
        assertEquals(wrong, changeFile(manager, "tl_one.txt", "TL_.TXT", ""));
        assertEquals(Arrays.asList("tl_one.txt", "tl_two.txt"), names(manager.state().files));
    }

    @Test
    public void renameRefusesAFileOnDiskThatDidNotLoad() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nB"));
        place("tl_broken.txt", "no templates here");
        assertEquals(
            problem(SupportTemplatesFileChangeError.Problem.NAME_TAKEN),
            changeFile(manager, "tl_one.txt", "TL_Broken.txt", "")
        );
        assertTrue(fileExists("tl_one.txt"));
    }

    @Test
    public void aCaseChangeOfTheSameFileIsAllowed() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB"));
        manager.setEdit("tl_one.txt", "a", valueEdit("Mine"));
        assertNull(changeFile(manager, "tl_one.txt", "TL_One.txt", ""));
        assertEquals(Collections.singletonList("TL_One.txt"), names(manager.state().files));
        assertEquals("Mine", valueOf(manager, "ka"));
    }

    @Test
    public void aMissingFileIsReported() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        reload(manager);
        assertEquals(
            problem(SupportTemplatesFileChangeError.Problem.FILE_MISSING),
            changeFile(manager, "tl_gone.txt", "tl_new.txt", "")
        );
    }

    @Test
    public void aNewUrlIsVerifiedAndItsContentBecomesTheDefault() throws Exception {
        final String url = "https://example.com/new.txt";
        responses.put(url, success("{QUESTION}\nA\n{KEYS}\nserverkey\n{VALUE}\nFrom the server"));
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{KEYS}\nmykey\n{VALUE}\nLocal"));
        manager.setEdit("tl_one.txt", "a", new SupportTemplateEdit(
            null, "Edited", Collections.singletonList("extra"), Collections.emptyList(), false
        ));
        assertNull(changeFile(manager, "tl_one.txt", "tl_one.txt", " " + url + " "));
        assertEquals(url, stored("tl_one.txt").url);
        assertEquals("From the server", stored("tl_one.txt").questions.get("a").value);
        assertEquals("Local", stored("tl_one.txt.old").questions.get("a").value);
        assertEquals(url, manager.state().files.get(0).url);
        assertEquals("From the server", manager.listEntries("tl_one.txt").get(0).original.value);
        assertEquals("Edited", valueOf(manager, "extra"));
        assertEquals("Edited", valueOf(manager, "serverkey"));
        assertNull(valueOf(manager, "mykey"));
    }

    @Test
    public void aBrokenUrlChangesNothing() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        importFiles(manager, picked("tl_one.txt", "{QUESTION}\nA\n{VALUE}\nLocal"));
        responses.put(
            "https://example.com/missing.txt", SupportTemplatesFetch.Result.http(404)
        );
        responses.put("https://example.com/empty.txt", success("no templates here"));
        responses.put(
            "https://example.com/binary.txt",
            SupportTemplatesFetch.Result.success(new byte[] { (byte) 0xFF, (byte) 0xFE, 0x41 })
        );
        assertEquals(
            SupportTemplatesFileChangeError.fetch(SupportTemplatesFetch.Result.http(404)),
            changeFile(
                manager, "tl_one.txt", "tl_renamed.txt", "https://example.com/missing.txt"
            )
        );
        assertEquals(
            problem(SupportTemplatesFileChangeError.Problem.NO_TEMPLATES),
            changeFile(manager, "tl_one.txt", "tl_one.txt", "https://example.com/empty.txt")
        );
        assertEquals(
            problem(SupportTemplatesFileChangeError.Problem.NOT_TEXT),
            changeFile(manager, "tl_one.txt", "tl_one.txt", "https://example.com/binary.txt")
        );
        assertEquals(
            problem(SupportTemplatesFileChangeError.Problem.INVALID_URL),
            changeFile(manager, "tl_one.txt", "tl_one.txt", "ftp://example.com/x.txt")
        );
        assertEquals(Collections.singletonList("tl_one.txt"), names(manager.state().files));
        assertEquals("", stored("tl_one.txt").url);
        assertFalse(fileExists("tl_one.txt.old"));
    }

    @Test
    public void clearingTheUrlStopsUpdates() throws Exception {
        final String url = "https://example.com/one.txt";
        responses.put(url, success("{QUESTION}\nA\n{VALUE}\nServer"));
        place("tl_one.txt", "{URL}\n" + url + "\n{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nServer");
        final SupportTemplatesManager manager = makeManager();
        reload(manager);
        assertNull(changeFile(manager, "tl_one.txt", "tl_one.txt", ""));
        assertEquals("", stored("tl_one.txt").url);
        assertEquals(
            Collections.singletonList("ka"), stored("tl_one.txt").questions.get("a").originalKeys
        );
        assertFalse(manager.state().files.get(0).hasUrl);
        fetched.clear();
        reload(manager);
        assertEquals(Collections.emptyList(), fetched);
    }

    @Test
    public void exportHasTheEditsWithoutTheUrlAndParsesBack() throws Exception {
        final String url = "https://example.com/one.txt";
        final String text = "{QUESTION}\nA\n{KEYS}\nka\n{VALUE}\nB\n{QUESTION}\nC\n{VALUE}\nD";
        responses.put(url, success(text));
        place("tl_one.txt", "{URL}\n" + url + "\n" + text);
        final SupportTemplatesManager manager = makeManager();
        reload(manager);
        manager.setEdit("tl_one.txt", "a", new SupportTemplateEdit(
            null,
            "First line\n\nThird line  ",
            Collections.singletonList("kb"),
            Collections.emptyList(),
            false
        ));
        manager.setEdit("tl_one.txt", "c", SupportTemplateEdit.REMOVAL);
        reload(manager);
        final SupportTemplatesFile exported = SupportTemplatesFile.parse(
            manager.exportText("tl_one.txt").getBytes(StandardCharsets.UTF_8)
        );
        assertEquals("", exported.url);
        assertEquals(Collections.singletonList("a"), new ArrayList<>(exported.questions.keySet()));
        assertEquals(Arrays.asList("ka", "kb"), exported.questions.get("a").originalKeys);
        assertEquals("First line\n\nThird line  ", exported.questions.get("a").value);
    }

    @Test
    public void exportOfOwnTemplatesKeepsTheirOrder() throws Exception {
        final SupportTemplatesManager manager = makeManager();
        manager.saveOwnTemplate(new SupportOwnTemplate(
            "2", "Second", Collections.singletonList("two"), "Answer two"
        ));
        manager.saveOwnTemplate(new SupportOwnTemplate(
            "1", "First", Collections.emptyList(), "Answer one"
        ));
        reload(manager);
        assertEquals(
            "{QUESTION}\nSecond\n{KEYS}\ntwo\n{VALUE}\nAnswer two\n\n"
                + "{QUESTION}\nFirst\n{VALUE}\nAnswer one\n\n",
            manager.ownExportText()
        );
    }

    private void place(String name, String text) throws IOException {
        assertTrue(folder.isDirectory() || folder.mkdirs());
        Files.write(new File(folder, name).toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static SupportTemplateEdit valueEdit(String value) {
        return new SupportTemplateEdit(
            null, value, Collections.emptyList(), Collections.emptyList(), false
        );
    }

    private static SupportTemplatesListEntry entry(
        List<SupportTemplatesListEntry> entries,
        String id
    ) {
        for (SupportTemplatesListEntry entry : entries) {
            if (entry.id.equals(id)) {
                return entry;
            }
        }
        throw new AssertionError("no entry " + id);
    }

    private static List<SupportTemplatesListEntry.Status> statuses(
        List<SupportTemplatesListEntry> entries
    ) {
        final List<SupportTemplatesListEntry.Status> result = new ArrayList<>();
        for (SupportTemplatesListEntry entry : entries) {
            result.add(entry.status);
        }
        return result;
    }

    private static List<String> ids(List<SupportTemplatesListEntry> entries) {
        final List<String> result = new ArrayList<>();
        for (SupportTemplatesListEntry entry : entries) {
            result.add(entry.id);
        }
        return result;
    }

    private static SupportTemplatesFetch.Result success(String text) {
        return SupportTemplatesFetch.Result.success(text.getBytes(StandardCharsets.UTF_8));
    }
}
