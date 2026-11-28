package org.telegram.messenger.supportmode;

import java.util.Objects;

public final class SupportTemplatesError {

    public enum Kind {
        WRONG_NAME,
        NOT_TEXT,
        NO_TEMPLATES,
        TOO_LARGE,
        IMPORT_FAILED,
        UNREADABLE,
        INVALID_URL,
        UPDATE_NETWORK,
        UPDATE_NO_DATA,
        UPDATE_HTTP,
        UPDATE_TOO_LARGE,
        UPDATE_NOT_TEXT,
        UPDATE_NO_TEMPLATES,
        SAVE_FAILED
    }

    public final Kind kind;
    public final String name;
    public final String url;
    public final String reason;
    public final int status;

    private SupportTemplatesError(Kind kind, String name, String url, String reason, int status) {
        this.kind = kind;
        this.name = name;
        this.url = url;
        this.reason = reason;
        this.status = status;
    }

    static SupportTemplatesError file(Kind kind, String name) {
        return new SupportTemplatesError(kind, name, "", "", 0);
    }

    static SupportTemplatesError url(Kind kind, String name, String url) {
        return new SupportTemplatesError(kind, name, url, "", 0);
    }

    static SupportTemplatesError fetch(
        String name,
        String url,
        SupportTemplatesFetch.Result result
    ) {
        return new SupportTemplatesError(result.problem, name, url, result.reason, result.status);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTemplatesError)) {
            return false;
        }
        final SupportTemplatesError error = (SupportTemplatesError) other;
        return kind == error.kind
            && name.equals(error.name)
            && url.equals(error.url)
            && reason.equals(error.reason)
            && status == error.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, name, url, reason, status);
    }

    @Override
    public String toString() {
        return "SupportTemplatesError(" + kind + ", " + name + ", " + url + ", " + reason + ", "
            + status + ")";
    }
}
