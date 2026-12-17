package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportTemplateReposTest {

    private static final SupportTemplateRepos.Saved FIRST = new SupportTemplateRepos.Saved(
        "https://a.org/list.txt", "1", Arrays.asList("https://a.org/tl_en.txt")
    );
    private static final SupportTemplateRepos.Saved SECOND = new SupportTemplateRepos.Saved(
        "https://b.org/list.txt", "", Collections.emptyList()
    );

    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    private File folder() {
        return new File(temporary.getRoot(), "TEMPLATES");
    }

    @Test
    public void savesTheListUrlVersionAndFileUrls() {
        final SupportTemplateRepo repo =
            SupportTemplateRepoTest.parse(SupportTemplateRepoTest.LIST);
        final SupportTemplateRepos.Saved saved = SupportTemplateRepos.Saved.of(repo);
        assertEquals(SupportTemplateRepoTest.LIST_URL, saved.url);
        assertEquals("2026-12-15", saved.version);
        assertEquals(7, saved.fileUrls.size());
        assertEquals("https://templates.example.com/tl_general_en.txt", saved.fileUrls.get(0));
        assertEquals("https://templates.example.com/tl_redirect.txt", saved.fileUrls.get(6));
    }

    @Test
    public void encodesAndDecodes() {
        final List<SupportTemplateRepos.Saved> repos = Arrays.asList(FIRST, SECOND);
        assertEquals(repos, SupportTemplateRepos.decode(SupportTemplateRepos.encode(repos)));
    }

    @Test
    public void decodesBrokenDataAsNoRepos() {
        assertTrue(SupportTemplateRepos.decode(bytes("not json {")).isEmpty());
        assertTrue(SupportTemplateRepos.decode(bytes("{\"url\": \"x\"}")).isEmpty());
        assertTrue(SupportTemplateRepos.decode(new byte[0]).isEmpty());
    }

    @Test
    public void skipsDecodedReposWithoutAUrl() {
        final List<SupportTemplateRepos.Saved> repos = SupportTemplateRepos.decode(bytes(
            "[{\"version\": \"1\"}, 3, {\"url\": \"https://c.org/l\", \"files\": [\"u\", 4, \"\"]}]"
        ));
        assertEquals(Arrays.asList(new SupportTemplateRepos.Saved(
            "https://c.org/l", "", Arrays.asList("u")
        )), repos);
    }

    @Test
    public void addsANewRepoAtTheEndAndReplacesAKnownOneInPlace() {
        final SupportTemplateRepos.Saved updated = new SupportTemplateRepos.Saved(
            FIRST.url, "2", Collections.emptyList()
        );
        final List<SupportTemplateRepos.Saved> added =
            SupportTemplateRepos.added(Arrays.asList(FIRST), SECOND);
        assertEquals(Arrays.asList(FIRST, SECOND), added);
        assertEquals(Arrays.asList(updated, SECOND), SupportTemplateRepos.added(added, updated));
    }

    @Test
    public void removesARepoByUrl() {
        assertEquals(
            Arrays.asList(SECOND),
            SupportTemplateRepos.removed(Arrays.asList(FIRST, SECOND), FIRST.url)
        );
        assertEquals(
            Arrays.asList(SECOND),
            SupportTemplateRepos.removed(Arrays.asList(SECOND), "https://none.org")
        );
    }

    @Test
    public void storesReposInTheTemplatesFolder() throws IOException {
        final SupportTemplateRepos store = new SupportTemplateRepos(folder());
        assertTrue(store.list().isEmpty());
        store.save(FIRST);
        store.save(SECOND);
        assertTrue(new File(folder(), SupportTemplateRepos.FILE_NAME).isFile());
        assertFalse(new File(folder(), SupportTemplateRepos.FILE_NAME + ".tmp").exists());

        final SupportTemplateRepos reread = new SupportTemplateRepos(folder());
        assertEquals(Arrays.asList(FIRST, SECOND), reread.list());
        assertTrue(reread.contains(SECOND.url));
        assertFalse(reread.contains("https://none.org"));
    }

    @Test
    public void deletesTheFileWithTheLastRepo() throws IOException {
        final SupportTemplateRepos store = new SupportTemplateRepos(folder());
        store.save(FIRST);
        store.remove(FIRST.url);
        assertFalse(new File(folder(), SupportTemplateRepos.FILE_NAME).exists());
        assertTrue(new SupportTemplateRepos(folder()).list().isEmpty());
    }

    @Test
    public void readsABrokenFileAsNoRepos() throws IOException {
        assertTrue(folder().mkdirs());
        Files.write(new File(folder(), SupportTemplateRepos.FILE_NAME).toPath(), bytes("{"));
        assertTrue(new SupportTemplateRepos(folder()).list().isEmpty());
    }

    @Test
    public void writesNothingAfterClose() throws IOException {
        final SupportTemplateRepos store = new SupportTemplateRepos(folder());
        store.save(FIRST);
        store.close();
        assertTrue(store.list().isEmpty());
        store.save(SECOND);
        assertEquals(Arrays.asList(FIRST), new SupportTemplateRepos(folder()).list());
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
