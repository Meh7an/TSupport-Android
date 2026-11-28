package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class SupportTemplatesLoadTest {

    @Test
    public void fetchableUrlsNeedHttpOrHttpsAndAHost() {
        assertTrue(SupportTemplatesLoad.isFetchableUrl("https://example.com/tl_main.txt"));
        assertTrue(SupportTemplatesLoad.isFetchableUrl("HTTP://example.com/a.txt"));
        assertTrue(SupportTemplatesLoad.isFetchableUrl("http://10.0.2.2:8000/tl_test.txt"));
        assertFalse(SupportTemplatesLoad.isFetchableUrl("file:///etc/hosts"));
        assertFalse(SupportTemplatesLoad.isFetchableUrl("ftp://example.com/a.txt"));
        assertFalse(SupportTemplatesLoad.isFetchableUrl("https://"));
        assertFalse(SupportTemplatesLoad.isFetchableUrl("example.com/a.txt"));
    }

    @Test
    public void fileLargerThanTheLimitIsRefusedBeforeParsing() {
        final byte[] data = new byte[SupportTemplatesLoad.MAX_FILE_SIZE + 1];
        assertEquals(
            SupportTemplatesError.Kind.TOO_LARGE,
            SupportTemplatesLoad.parse(data).problem
        );
    }

    @Test
    public void fileWithOnlyAUrlIsAccepted() {
        final SupportTemplatesLoad.Parsed parsed = SupportTemplatesLoad.parse(
            "{URL}\nhttps://example.com/a.txt".getBytes(StandardCharsets.UTF_8)
        );
        assertNotNull(parsed.file);
        assertEquals(0, parsed.file.questions.size());
    }

    @Test
    public void invalidUtf8IsNotText() {
        assertFalse(SupportTemplatesLoad.isUtf8(new byte[] { (byte) 0xC3, 0x28 }));
        assertTrue(SupportTemplatesLoad.isUtf8("Grüße".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void cappedReadStopsJustPastTheLimit() throws IOException {
        final byte[] data = new byte[SupportTemplatesLoad.MAX_FILE_SIZE + 100_000];
        final byte[] read = SupportTemplatesLoad.readCapped(new ByteArrayInputStream(data));
        assertTrue(read.length > SupportTemplatesLoad.MAX_FILE_SIZE);
        assertTrue(read.length < data.length);
    }
}
