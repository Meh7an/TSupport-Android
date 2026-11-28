package org.telegram.messenger.supportmode;

public interface SupportTemplatesFetch {

    void fetch(String url, Callback callback);

    interface Callback {
        void done(Result result);
    }

    final class Result {
        public final byte[] data;
        public final SupportTemplatesError.Kind problem;
        public final String reason;
        public final int status;

        private Result(byte[] data, SupportTemplatesError.Kind problem, String reason, int status) {
            this.data = data;
            this.problem = problem;
            this.reason = reason;
            this.status = status;
        }

        public static Result success(byte[] data) {
            return new Result(data, null, "", 0);
        }

        public static Result network(String reason) {
            return new Result(null, SupportTemplatesError.Kind.UPDATE_NETWORK, reason, 0);
        }

        public static Result noData() {
            return new Result(null, SupportTemplatesError.Kind.UPDATE_NO_DATA, "", 0);
        }

        public static Result http(int status) {
            return new Result(null, SupportTemplatesError.Kind.UPDATE_HTTP, "", status);
        }

        public static Result tooLarge() {
            return new Result(null, SupportTemplatesError.Kind.UPDATE_TOO_LARGE, "", 0);
        }
    }
}
