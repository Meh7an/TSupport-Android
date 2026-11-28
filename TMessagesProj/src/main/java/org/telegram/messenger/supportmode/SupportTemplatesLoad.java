package org.telegram.messenger.supportmode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

public final class SupportTemplatesLoad {

    public static final int MAX_FILE_SIZE = 16 * 1024 * 1024;

    private static final int BUFFER_SIZE = 64 * 1024;

    private SupportTemplatesLoad() {
    }

    static final class Parsed {
        final SupportTemplatesFile file;
        final SupportTemplatesError.Kind problem;

        private Parsed(SupportTemplatesFile file, SupportTemplatesError.Kind problem) {
            this.file = file;
            this.problem = problem;
        }
    }

    static Parsed parse(byte[] data) {
        if (data.length > MAX_FILE_SIZE) {
            return new Parsed(null, SupportTemplatesError.Kind.TOO_LARGE);
        }
        if (!isUtf8(data)) {
            return new Parsed(null, SupportTemplatesError.Kind.NOT_TEXT);
        }
        final SupportTemplatesFile file = SupportTemplatesFile.parse(data);
        if (file.isEmpty()) {
            return new Parsed(null, SupportTemplatesError.Kind.NO_TEMPLATES);
        }
        return new Parsed(file, null);
    }

    static boolean isUtf8(byte[] data) {
        try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(data));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    public static byte[] readCapped(InputStream stream) throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[BUFFER_SIZE];
        int read;
        while ((read = stream.read(buffer)) != -1) {
            output.write(buffer, 0, read);
            if (output.size() > MAX_FILE_SIZE) {
                break;
            }
        }
        return output.toByteArray();
    }

    static boolean isFetchableUrl(String text) {
        try {
            final URI uri = new URI(text);
            final String scheme = uri.getScheme();
            if (scheme == null || uri.getHost() == null) {
                return false;
            }
            return scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https");
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
