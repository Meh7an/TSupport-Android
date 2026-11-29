package org.telegram.messenger.supportmode;

import java.util.Objects;

public final class SupportTemplatesFileChangeError {

    public enum Problem {
        WRONG_NAME,
        NAME_TAKEN,
        FILE_MISSING,
        INVALID_URL,
        FETCH,
        NOT_TEXT,
        NO_TEMPLATES,
        SAVE_FAILED
    }

    public final Problem problem;
    public final SupportTemplatesError.Kind fetchKind;
    public final String reason;
    public final int status;

    private SupportTemplatesFileChangeError(
        Problem problem,
        SupportTemplatesError.Kind fetchKind,
        String reason,
        int status
    ) {
        this.problem = problem;
        this.fetchKind = fetchKind;
        this.reason = reason;
        this.status = status;
    }

    public static SupportTemplatesFileChangeError of(Problem problem) {
        return new SupportTemplatesFileChangeError(problem, null, "", 0);
    }

    public static SupportTemplatesFileChangeError fetch(SupportTemplatesFetch.Result result) {
        return new SupportTemplatesFileChangeError(
            Problem.FETCH, result.problem, result.reason, result.status
        );
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTemplatesFileChangeError)) {
            return false;
        }
        final SupportTemplatesFileChangeError error = (SupportTemplatesFileChangeError) other;
        return problem == error.problem
            && fetchKind == error.fetchKind
            && reason.equals(error.reason)
            && status == error.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(problem, fetchKind, reason, status);
    }

    @Override
    public String toString() {
        return "SupportTemplatesFileChangeError(" + problem + ", " + fetchKind + ", " + reason
            + ", " + status + ")";
    }
}
