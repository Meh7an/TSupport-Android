package org.telegram.messenger.supportmode;

public final class SupportClaimText {

    public static final int CLAIM_SECONDS = 60;
    public static final int EXPIRY_DELAY_SECONDS = 2;
    public static final long RECLAIM_MS = 30_000;
    public static final long RELEASE_DELAY_MS = 1_000;

    private static final String TILL = "t:";
    private static final String TAG = "u:";
    private static final String NAME = "n:";
    private static final String FALLBACK_PREFIX = "[rand^";
    private static final long UINT32_MASK = 0xFFFFFFFFL;

    public static final class Claim {
        public final int till;
        public final String name;

        public Claim(int till, String name) {
            this.till = till;
            this.name = name;
        }

        public boolean showsName() {
            return !name.isEmpty() && !name.startsWith(FALLBACK_PREFIX);
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Claim)) {
                return false;
            }
            final Claim claim = (Claim) other;
            return till == claim.till && name.equals(claim.name);
        }

        @Override
        public int hashCode() {
            return 31 * till + name.hashCode();
        }

        @Override
        public String toString() {
            return "Claim(" + till + ", " + name + ")";
        }
    }

    private SupportClaimText() {
    }

    public static long ownTag(long installationTag) {
        return installationTag & UINT32_MASK;
    }

    public static String fallbackName(long installationTag) {
        return FALLBACK_PREFIX + unsignedDecimal(installationTag) + "]";
    }

    public static String normalizedName(String name) {
        return name.replace(':', '_').replace(';', '_');
    }

    public static String format(int now, long tag, String normalizedName) {
        return TILL + (now + CLAIM_SECONDS) + ";" + TAG + tag + ";" + NAME + normalizedName;
    }

    public static long parseTag(String text, int now) {
        boolean valid = false;
        long result = 0;
        for (String part : text.split(";", -1)) {
            if (part.startsWith(TILL)) {
                if (parseInt32(part) < now) {
                    return 0;
                }
                valid = true;
            } else if (part.startsWith(TAG)) {
                result = parseUInt32(part);
            }
        }
        return valid ? result : 0;
    }

    public static String parseName(String text, int now) {
        boolean valid = false;
        String result = "";
        for (String part : text.split(";", -1)) {
            if (part.startsWith(TILL)) {
                if (parseInt32(part) < now) {
                    return "";
                }
                valid = true;
            } else if (part.startsWith(NAME)) {
                result = part.substring(NAME.length());
            }
        }
        return valid ? result : "";
    }

    public static int heldBySomeoneTill(String text, int now, long ownTag) {
        boolean valid = false;
        int result = 0;
        for (String part : text.split(";", -1)) {
            if (part.startsWith(TILL)) {
                final int till = parseInt32(part);
                if (till < now) {
                    return 0;
                }
                result = till;
            } else if (part.startsWith(TAG)) {
                if (parseUInt32(part) == ownTag) {
                    return 0;
                }
                valid = true;
            }
        }
        return valid ? result : 0;
    }

    public static Claim bySomeone(String text, int now, long ownTag) {
        if (text == null) {
            return null;
        }
        final int till = heldBySomeoneTill(text, now, ownTag);
        if (till == 0) {
            return null;
        }
        return new Claim(till, parseName(text, now));
    }

    public static boolean isMine(String text, int now, long ownTag) {
        if (text == null) {
            return false;
        }
        final long tag = parseTag(text, now);
        return tag != 0 && tag == ownTag;
    }

    public static boolean tracks(long dialogId, long selfId, boolean isBot) {
        return dialogId > 0
            && dialogId != selfId
            && !isBot
            && dialogId != 777000
            && dialogId != 333000;
    }

    private static int parseInt32(String part) {
        try {
            return Integer.parseInt(part.substring(2));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long parseUInt32(String part) {
        try {
            final long value = Long.parseLong(part.substring(2));
            return value < 0 || value > UINT32_MASK ? 0 : value;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String unsignedDecimal(long value) {
        if (value >= 0) {
            return Long.toString(value);
        }
        final long quotient = (value >>> 1) / 5;
        final long remainder = value - quotient * 10;
        return Long.toString(quotient) + remainder;
    }
}
