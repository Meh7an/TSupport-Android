package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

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
import java.util.concurrent.atomic.AtomicReference;

public class SupportTemplateRepoImportTest {

    private static final String BASE = "https://templates.example.com/";
    private static final String EN_URL = BASE + "tl_general_en.txt";
    private static final String FA_URL = BASE + "tl_general_fa_IR.txt";
    private static final String PT_URL = BASE + "tl_general_pt_BR.txt";
    private static final String TEMPLATE = "{QUESTION}\nHi\n{KEYS}\nhi\n{VALUE}\nHello";
    private static final long WAIT_SECONDS = 10;

    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    private final Map<String, SupportTemplatesFetch.Result> responses = new ConcurrentHashMap<>();
    private final List<String> fetched = new CopyOnWriteArrayList<>();
    private final SupportTemplatesFetch fetch = (url, callback) -> {
        fetched.add(url);
        final SupportTemplatesFetch.Result response = responses.get(url);
        callback.done(response != null
            ? response
            : SupportTemplatesFetch.Result.network("no response"));
    };
    private ExecutorService queue;

    @Before
    public void setUp() {
        queue = Executors.newSingleThreadExecutor();
    }

    @After
    public void tearDown() {
        queue.shutdownNow();
    }

    private static SupportTemplatesFetch.Result text(String text) {
        return SupportTemplatesFetch.Result.success(text.getBytes(StandardCharsets.UTF_8));
    }

    private static SupportTemplateRepo repo() {
        return SupportTemplateRepoTest.parse(SupportTemplateRepoTest.LIST);
    }

    private static List<SupportTemplateRepo.Entry> entries(String... urls) {
        final List<SupportTemplateRepo.Entry> result = new ArrayList<>();
        for (String url : urls) {
            for (SupportTemplateRepo.Entry entry : repo().entries()) {
                if (entry.url.equals(url)) {
                    result.add(entry);
                }
            }
        }
        return result;
    }

    private SupportTemplateRepoImport.Opened open(String url) {
        final AtomicReference<SupportTemplateRepoImport.Opened> opened = new AtomicReference<>();
        SupportTemplateRepoImport.open(fetch, url, opened::set);
        return opened.get();
    }

    private static final class Downloads {
        List<SupportTemplatesManager.Source> sources;
        List<SupportTemplateRepoImport.Failure> failures;
    }

    private Downloads download(List<SupportTemplateRepo.Entry> entries) {
        final Downloads downloads = new Downloads();
        SupportTemplateRepoImport.download(fetch, entries, (sources, failures) -> {
            downloads.sources = sources;
            downloads.failures = failures;
        });
        return downloads;
    }

    @Test
    public void opensAList() {
        responses.put(SupportTemplateRepoTest.LIST_URL, text(SupportTemplateRepoTest.LIST));
        final SupportTemplateRepoImport.Opened opened =
            open("  " + SupportTemplateRepoTest.LIST_URL + "\n");
        assertNull(opened.problem);
        assertEquals(SupportTemplateRepoTest.LIST_URL, opened.repo.url);
        assertEquals(5, opened.repo.languages.size());
    }

    @Test
    public void refusesAUrlThatIsNotHttp() {
        final SupportTemplateRepoImport.Opened opened = open("ftp://x.org/list.txt");
        assertEquals(SupportTemplateRepoImport.Problem.INVALID_URL, opened.problem);
        assertNull(opened.repo);
        assertTrue(fetched.isEmpty());
        assertEquals(SupportTemplateRepoImport.Problem.INVALID_URL, open("").problem);
    }

    @Test
    public void reportsAFailedListDownload() {
        responses.put(SupportTemplateRepoTest.LIST_URL, SupportTemplatesFetch.Result.http(404));
        final SupportTemplateRepoImport.Opened opened = open(SupportTemplateRepoTest.LIST_URL);
        assertEquals(SupportTemplateRepoImport.Problem.FETCH, opened.problem);
        assertEquals(SupportTemplatesError.Kind.UPDATE_HTTP, opened.fetchError.fetchKind);
        assertEquals(404, opened.fetchError.status);
    }

    @Test
    public void reportsAFileThatIsNotAList() {
        responses.put(SupportTemplateRepoTest.LIST_URL, text(TEMPLATE));
        final SupportTemplateRepoImport.Opened opened = open(SupportTemplateRepoTest.LIST_URL);
        assertEquals(SupportTemplateRepoImport.Problem.NOT_A_LIST, opened.problem);
        assertNull(opened.fetchError);
    }

    @Test
    public void setsEachDownloadedFileUrlToItsListUrl() throws IOException {
        responses.put(EN_URL, text(TEMPLATE));
        responses.put(FA_URL, text("{URL}\nhttps://old.org/tl_fa.txt\n\n" + TEMPLATE));
        final Downloads downloads = download(entries(EN_URL, FA_URL));
        assertTrue(downloads.failures.isEmpty());
        assertEquals(2, downloads.sources.size());
        assertEquals("tl_general_en.txt", downloads.sources.get(0).name());
        assertEquals("tl_general_fa_IR.txt", downloads.sources.get(1).name());
        final SupportTemplatesFile english =
            SupportTemplatesFile.parse(downloads.sources.get(0).read());
        assertEquals(EN_URL, english.url);
        assertEquals(1, english.questions.size());
        assertEquals(FA_URL, SupportTemplatesFile.parse(downloads.sources.get(1).read()).url);
    }

    @Test
    public void keepsGoingWhenOneFileFails() throws IOException {
        responses.put(EN_URL, text(TEMPLATE));
        responses.put(FA_URL, SupportTemplatesFetch.Result.http(500));
        final Downloads downloads = download(entries(FA_URL, EN_URL, PT_URL));
        assertEquals(1, downloads.sources.size());
        assertEquals("tl_general_en.txt", downloads.sources.get(0).name());
        assertEquals(2, downloads.failures.size());
        final SupportTemplateRepoImport.Failure first = downloads.failures.get(0);
        assertEquals("tl_general_fa_IR.txt", first.fileName);
        assertEquals(FA_URL, first.url);
        assertEquals(SupportTemplatesError.Kind.UPDATE_HTTP, first.error.fetchKind);
        assertEquals(500, first.error.status);
        assertEquals(SupportTemplatesError.Kind.UPDATE_NETWORK,
            downloads.failures.get(1).error.fetchKind);
    }

    @Test
    public void refusesFilesWithoutTemplates() {
        responses.put(EN_URL, SupportTemplatesFetch.Result.success(
            new byte[] { (byte) 0xC3, (byte) 0x28 }
        ));
        responses.put(FA_URL, text("{COMMENT}\nnothing here"));
        responses.put(PT_URL, text("{URL}\n" + PT_URL));
        final Downloads downloads = download(entries(EN_URL, FA_URL, PT_URL));
        assertTrue(downloads.sources.isEmpty());
        assertEquals(Arrays.asList(
            SupportTemplatesFileChangeError.Problem.NOT_TEXT,
            SupportTemplatesFileChangeError.Problem.NO_TEMPLATES,
            SupportTemplatesFileChangeError.Problem.NO_TEMPLATES
        ), Arrays.asList(
            downloads.failures.get(0).error.problem,
            downloads.failures.get(1).error.problem,
            downloads.failures.get(2).error.problem
        ));
    }

    @Test
    public void finishesAtOnceWithNothingToDownload() {
        final Downloads downloads = download(Collections.emptyList());
        assertTrue(downloads.sources.isEmpty());
        assertTrue(downloads.failures.isEmpty());
        assertTrue(fetched.isEmpty());
    }

    @Test
    public void importsDownloadedFilesThatUpdateFromTheirUrl() throws Exception {
        responses.put(EN_URL, text(TEMPLATE));
        responses.put(FA_URL, SupportTemplatesFetch.Result.http(404));
        responses.put(PT_URL, text("{COMMENT}\nnothing here"));
        final File folder = new File(temporary.getRoot(), "TEMPLATES");
        final SupportTemplatesManager manager = new SupportTemplatesManager(
            folder, fetch, (name, delta) -> { }, text -> { }, queue, Runnable::run
        );
        final Downloads downloads = download(entries(EN_URL, FA_URL, PT_URL));
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<SupportTemplatesManager.ReloadResult> result =
            new AtomicReference<>();
        manager.importFiles(downloads.sources, reloaded -> {
            result.set(reloaded);
            done.countDown();
        });
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS));

        assertEquals(2, downloads.failures.size());
        assertEquals("tl_general_pt_BR.txt", downloads.failures.get(1).fileName);
        assertTrue(result.get().errors.isEmpty());
        final List<SupportTemplatesManager.FileInfo> files = manager.state().files;
        assertEquals(1, files.size());
        assertEquals("tl_general_en.txt", files.get(0).name);
        assertEquals(EN_URL, files.get(0).url);
        final String stored = new String(
            Files.readAllBytes(new File(folder, "tl_general_en.txt").toPath()),
            StandardCharsets.UTF_8
        );
        assertTrue(stored.startsWith("{URL}\n" + EN_URL + "\n"));
        assertNotNull(manager.templates());
        assertEquals(2, fetched.stream().filter(EN_URL::equals).count());
    }
}
