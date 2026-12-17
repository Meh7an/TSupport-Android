package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.telegram.messenger.supportmode.SupportTemplateRepoChoice.Status;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportTemplateRepoChoiceTest {

    private static final String BASE = "https://templates.example.com/";
    private static final String EN_URL = BASE + "tl_general_en.txt";
    private static final String FA_URL = BASE + "tl_general_fa_IR.txt";
    private static final String PT_URL = BASE + "tl_general_pt_BR.txt";
    private static final String ES_URL = BASE + "tl_general_es.txt";
    private static final List<SupportTemplatesManager.FileInfo> NO_FILES =
        Collections.emptyList();

    private static final SupportTemplateRepo REPO =
        SupportTemplateRepoTest.parse(SupportTemplateRepoTest.LIST);

    private static SupportTemplatesManager.FileInfo file(String name, String url) {
        return new SupportTemplatesManager.FileInfo(name, 3, url, 0);
    }

    private static SupportTemplateRepo.Entry entry(String url) {
        for (SupportTemplateRepo.Entry entry : REPO.entries()) {
            if (entry.url.equals(url)) {
                return entry;
            }
        }
        throw new AssertionError(url);
    }

    @Test
    public void marksAFileWithTheSameUrlAsImported() {
        final List<SupportTemplatesManager.FileInfo> files =
            Arrays.asList(file("tl_renamed.txt", FA_URL));
        assertEquals(Status.IMPORTED, SupportTemplateRepoChoice.status(entry(FA_URL), files));
    }

    @Test
    public void marksATakenNameWithAnotherUrl() {
        final List<SupportTemplatesManager.FileInfo> files = Arrays.asList(
            file("TL_General_EN.txt", "https://elsewhere.org/tl_general_en.txt"),
            file("tl_general_fa_IR.txt", "")
        );
        assertEquals(Status.NAME_IN_USE, SupportTemplateRepoChoice.status(entry(EN_URL), files));
        assertEquals(Status.NAME_IN_USE, SupportTemplateRepoChoice.status(entry(FA_URL), files));
    }

    @Test
    public void prefersImportedOverATakenName() {
        final List<SupportTemplatesManager.FileInfo> files =
            Arrays.asList(file("tl_general_en.txt", EN_URL));
        assertEquals(Status.IMPORTED, SupportTemplateRepoChoice.status(entry(EN_URL), files));
    }

    @Test
    public void leavesOtherFilesAvailable() {
        final List<SupportTemplatesManager.FileInfo> files =
            Arrays.asList(file("tl_own.txt", ""), file("tl_general_de.txt", BASE + "x"));
        assertEquals(Status.AVAILABLE, SupportTemplateRepoChoice.status(entry(EN_URL), files));
    }

    @Test
    public void preselectsTheAppLanguage() {
        assertEquals(FA_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "fa", NO_FILES));
        assertEquals(PT_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "pt_BR", NO_FILES));
        assertEquals(PT_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "pt-br", NO_FILES));
        assertEquals(EN_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "en", NO_FILES));
    }

    @Test
    public void prefersAnExactCodeOverTheSameLanguage() {
        assertEquals(ES_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "es", NO_FILES));
        assertEquals(
            BASE + "tl_general_es_419.txt",
            SupportTemplateRepoChoice.preselectedUrl(REPO, "es_419", NO_FILES)
        );
        assertEquals(ES_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "es-MX", NO_FILES));
    }

    @Test
    public void fallsBackToTheDefaultLocale() {
        assertEquals(EN_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "ja", NO_FILES));
        assertEquals(EN_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, "", NO_FILES));
        assertEquals(EN_URL, SupportTemplateRepoChoice.preselectedUrl(REPO, null, NO_FILES));
    }

    @Test
    public void preselectsNothingWhenTheMatchIsNotAvailable() {
        assertNull(SupportTemplateRepoChoice.preselectedUrl(
            REPO, "fa", Arrays.asList(file("tl_fa.txt", FA_URL))
        ));
        assertNull(SupportTemplateRepoChoice.preselectedUrl(
            REPO, "ja", Arrays.asList(file("tl_general_en.txt", ""))
        ));
    }

    @Test
    public void preselectsNothingWithoutAnyMatch() {
        final SupportTemplateRepo repo = SupportTemplateRepoTest.parse(
            "{\"default_locale\": \"xx\", \"languages\": "
                + "[{\"code\": \"de\", \"url\": \"https://x.org/tl_de.txt\"}]}"
        );
        assertNull(SupportTemplateRepoChoice.preselectedUrl(repo, "ja", NO_FILES));
    }

    @Test
    public void countsImportedRepoFiles() {
        final List<String> urls = Arrays.asList(EN_URL, FA_URL, PT_URL);
        assertEquals(0, SupportTemplateRepoChoice.importedCount(urls, NO_FILES));
        assertEquals(2, SupportTemplateRepoChoice.importedCount(urls, Arrays.asList(
            file("tl_a.txt", EN_URL),
            file("tl_b.txt", EN_URL),
            file("tl_c.txt", PT_URL),
            file("tl_d.txt", "")
        )));
    }
}
