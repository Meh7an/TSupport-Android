package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SupportTemplateRepoTest {

    static final String LIST_URL = "https://templates.example.com/template_list.txt";
    static final String PERSIAN = codePoints(0x0641, 0x0627, 0x0631, 0x0633, 0x06CC);
    static final String PORTUGUESE = "Portugu" + codePoints(0x00EA) + "s (Brasil)";

    static final String LIST = String.join("\n",
        "{",
        "  \"version\": \"2026-12-15\",",
        "  \"base_url\": \"https://templates.example.com/\",",
        "  \"default_locale\": \"en\",",
        "  \"meta\": {",
        "    \"tutorial\": { \"name\": \"Tutorial\",",
        "      \"url\": \"https://templates.example.com/tl_about_templates.txt\" },",
        "    \"redirect\": { \"name\": \"Redirect\",",
        "      \"url\": \"https://templates.example.com/tl_redirect.txt\" }",
        "  },",
        "  \"languages\": [",
        "    { \"code\": \"en\", \"name\": \"English\", \"native_name\": \"English\",",
        "      \"rtl\": false, \"url\": \"https://templates.example.com/tl_general_en.txt\" },",
        "    { \"code\": \"pt-BR\", \"name\": \"Portuguese (Brazil)\",",
        "      \"native_name\": \"" + PORTUGUESE + "\", \"rtl\": false,",
        "      \"url\": \"https://templates.example.com/tl_general_pt_BR.txt\" },",
        "    { \"code\": \"es\", \"name\": \"Spanish (Spain)\", \"native_name\": \"Espanol\",",
        "      \"rtl\": false, \"url\": \"https://templates.example.com/tl_general_es.txt\" },",
        "    { \"code\": \"es-419\", \"name\": \"Spanish (Latin America)\",",
        "      \"native_name\": \"Espanol (Latinoamerica)\", \"rtl\": false,",
        "      \"url\": \"https://templates.example.com/tl_general_es_419.txt\" },",
        "    { \"code\": \"fa-IR\", \"name\": \"Persian (Farsi)\",",
        "      \"native_name\": \"" + PERSIAN + "\", \"rtl\": true,",
        "      \"url\": \"https://templates.example.com/tl_general_fa_IR.txt\" }",
        "  ]",
        "}"
    );

    static String codePoints(int... points) {
        return new String(points, 0, points.length);
    }

    static SupportTemplateRepo parse(String text) {
        return SupportTemplateRepo.parse(LIST_URL, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String list(String rootFields, String... languages) {
        return "{" + rootFields + "\"languages\": [" + String.join(",", languages) + "]}";
    }

    private static String language(String code, String url) {
        return "{\"code\": \"" + code + "\", \"url\": \"" + url + "\"}";
    }

    private static List<String> fileNames(List<SupportTemplateRepo.Entry> entries) {
        final List<String> names = new ArrayList<>();
        for (SupportTemplateRepo.Entry entry : entries) {
            names.add(entry.fileName);
        }
        return names;
    }

    @Test
    public void parsesTheListFields() {
        final SupportTemplateRepo repo = parse(LIST);
        assertEquals(LIST_URL, repo.url);
        assertEquals("2026-12-15", repo.version);
        assertEquals("en", repo.defaultLocale);
        assertEquals(Arrays.asList(
            "tl_general_en.txt", "tl_general_pt_BR.txt", "tl_general_es.txt",
            "tl_general_es_419.txt", "tl_general_fa_IR.txt"
        ), fileNames(repo.languages));
        assertEquals(
            Arrays.asList("tl_about_templates.txt", "tl_redirect.txt"),
            fileNames(repo.extras)
        );
        assertEquals(7, repo.entries().size());
        assertEquals("tl_redirect.txt", repo.entries().get(6).fileName);
    }

    @Test
    public void keepsLanguageNamesAndDirection() {
        final SupportTemplateRepo.Entry persian = parse(LIST).languages.get(4);
        assertEquals(SupportTemplateRepo.Kind.LANGUAGE, persian.kind);
        assertEquals("fa-IR", persian.code);
        assertEquals("Persian (Farsi)", persian.name);
        assertEquals(PERSIAN, persian.nativeName);
        assertTrue(persian.rtl);
        assertEquals("https://templates.example.com/tl_general_fa_IR.txt", persian.url);
        assertEquals(PORTUGUESE, parse(LIST).languages.get(1).nativeName);
        assertFalse(parse(LIST).languages.get(0).rtl);
    }

    @Test
    public void namesExtrasByTheirMetaKey() {
        final SupportTemplateRepo.Entry tutorial = parse(LIST).extras.get(0);
        assertEquals(SupportTemplateRepo.Kind.EXTRA, tutorial.kind);
        assertEquals("tutorial", tutorial.code);
        assertEquals("Tutorial", tutorial.name);
        assertEquals("Tutorial", tutorial.nativeName);
    }

    @Test
    public void fallsBackForMissingNames() {
        final SupportTemplateRepo repo = parse(list("",
            "{\"code\": \"de\", \"name\": \"German\", \"url\": \"https://x.org/tl_de.txt\"}",
            language("nl", "https://x.org/tl_nl.txt"),
            "{\"url\": \"https://x.org/tl_plain.txt\"}"
        ));
        assertEquals("German", repo.languages.get(0).nativeName);
        assertEquals("nl", repo.languages.get(1).name);
        assertEquals("nl", repo.languages.get(1).nativeName);
        assertEquals("tl_plain.txt", repo.languages.get(2).name);
    }

    @Test
    public void resolvesRelativeUrlsAgainstTheBaseUrl() {
        final SupportTemplateRepo repo = parse(list(
            "\"base_url\": \"https://cdn.example.org/files/\",",
            language("en", "tl_en.txt"),
            language("de", "/root/tl_de.txt"),
            language("nl", "https://other.org/tl_nl.txt")
        ));
        assertEquals("https://cdn.example.org/files/tl_en.txt", repo.languages.get(0).url);
        assertEquals("https://cdn.example.org/root/tl_de.txt", repo.languages.get(1).url);
        assertEquals("https://other.org/tl_nl.txt", repo.languages.get(2).url);
    }

    @Test
    public void resolvesAgainstTheListUrlWithoutAUsableBaseUrl() {
        final String reference = language("en", "tl_en.txt");
        assertEquals(
            "https://templates.example.com/tl_en.txt",
            parse(list("", reference)).languages.get(0).url
        );
        assertEquals(
            "https://templates.example.com/tl_en.txt",
            parse(list("\"base_url\": \"ftp://example.org/\",", reference)).languages.get(0).url
        );
        assertEquals(
            "https://templates.example.com/tl_en.txt",
            parse(list("\"base_url\": 5,", reference)).languages.get(0).url
        );
    }

    @Test
    public void resolvesAgainstABaseUrlWithoutAPath() {
        assertEquals(
            "https://example.org/tl_en.txt",
            SupportTemplateRepo.resolvedUrl("https://example.org", "tl_en.txt")
        );
    }

    @Test
    public void skipsEntriesWithoutAFetchableUrl() {
        final SupportTemplateRepo repo = parse(list("",
            language("en", "ftp://x.org/tl_en.txt"),
            language("de", "javascript:alert(1)"),
            language("fr", ""),
            "{\"code\": \"it\"}",
            "{\"code\": \"es\", \"url\": 7}",
            language("nl", "https://x.org/tl_nl.txt"),
            "\"not an object\""
        ));
        assertEquals(Arrays.asList("tl_nl.txt"), fileNames(repo.languages));
    }

    @Test
    public void namesAFileFromItsCodeWhenTheUrlHasNoTemplateName() {
        final SupportTemplateRepo repo = parse(list("",
            language("fa-IR", "https://x.org/get?lang=fa"),
            language("a/b", "https://x.org/"),
            language("", "https://x.org/list.json")
        ));
        assertEquals(Arrays.asList("tl_fa-IR.txt", "tl_a_b.txt"), fileNames(repo.languages));
    }

    @Test
    public void skipsRepeatedUrlsAndFileNames() {
        final SupportTemplateRepo repo = parse(list("",
            language("en", "https://x.org/tl_en.txt"),
            language("en-GB", "https://x.org/tl_en.txt"),
            language("en-US", "https://y.org/TL_EN.TXT"),
            language("de", "https://x.org/tl_de.txt")
        ));
        assertEquals(Arrays.asList("tl_en.txt", "tl_de.txt"), fileNames(repo.languages));
    }

    @Test
    public void readsOnlyABooleanAsRtl() {
        final SupportTemplateRepo repo = parse(list("",
            "{\"code\": \"ar\", \"rtl\": \"true\", \"url\": \"https://x.org/tl_ar.txt\"}"
        ));
        assertFalse(repo.languages.get(0).rtl);
    }

    @Test
    public void refusesWhatIsNotATemplateList() {
        assertNull(parse("not json at all {"));
        assertNull(parse("[1, 2]"));
        assertNull(parse("\"text\""));
        assertNull(parse(""));
        assertNull(parse("{\"version\": \"1\"}"));
        assertNull(parse("{\"languages\": {}}"));
        assertNull(parse(list("", language("en", "ftp://x.org/tl_en.txt"))));
        assertNull(parse("{URL}\nhttps://x.org/tl_en.txt\n\n{QUESTION}\nHi\n{VALUE}\nHello"));
        assertNull(SupportTemplateRepo.parse(LIST_URL, new byte[] { (byte) 0xC3, (byte) 0x28 }));
    }

    @Test
    public void ignoresAMetaThatIsNotAnObject() {
        final SupportTemplateRepo repo = parse(list(
            "\"meta\": [1],",
            language("en", "https://x.org/tl_en.txt")
        ));
        assertTrue(repo.extras.isEmpty());
        assertEquals("", repo.version);
        assertEquals("", repo.defaultLocale);
    }
}
