package org.telegram.messenger.supportmode;

import java.util.List;

public final class SupportTemplateRepoChoice {

    public enum Status {
        AVAILABLE,
        IMPORTED,
        NAME_IN_USE
    }

    private static final char SUBTAG_SEPARATOR = '-';
    private static final char LOCALE_SEPARATOR = '_';

    private SupportTemplateRepoChoice() {
    }

    public static Status status(
        SupportTemplateRepo.Entry entry,
        List<SupportTemplatesManager.FileInfo> files
    ) {
        for (SupportTemplatesManager.FileInfo file : files) {
            if (file.url.equals(entry.url)) {
                return Status.IMPORTED;
            }
        }
        final String name = SupportTemplatesText.lowercased(entry.fileName);
        for (SupportTemplatesManager.FileInfo file : files) {
            if (SupportTemplatesText.lowercased(file.name).equals(name)) {
                return Status.NAME_IN_USE;
            }
        }
        return Status.AVAILABLE;
    }

    public static String preselectedUrl(
        SupportTemplateRepo repo,
        String appLanguage,
        List<SupportTemplatesManager.FileInfo> files
    ) {
        SupportTemplateRepo.Entry entry = matching(repo.languages, appLanguage);
        if (entry == null) {
            entry = matching(repo.languages, repo.defaultLocale);
        }
        if (entry == null || status(entry, files) != Status.AVAILABLE) {
            return null;
        }
        return entry.url;
    }

    public static int importedCount(
        List<String> urls,
        List<SupportTemplatesManager.FileInfo> files
    ) {
        int count = 0;
        for (String url : urls) {
            for (SupportTemplatesManager.FileInfo file : files) {
                if (file.url.equals(url)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    static SupportTemplateRepo.Entry matching(List<SupportTemplateRepo.Entry> entries, String tag) {
        final String wanted = normalizedTag(tag);
        if (wanted.isEmpty()) {
            return null;
        }
        for (SupportTemplateRepo.Entry entry : entries) {
            if (normalizedTag(entry.code).equals(wanted)) {
                return entry;
            }
        }
        final String language = primary(wanted);
        for (SupportTemplateRepo.Entry entry : entries) {
            if (primary(normalizedTag(entry.code)).equals(language)) {
                return entry;
            }
        }
        return null;
    }

    private static String normalizedTag(String tag) {
        if (tag == null) {
            return "";
        }
        return SupportTemplatesText.lowercased(SupportTemplatesText.trimmed(tag))
            .replace(LOCALE_SEPARATOR, SUBTAG_SEPARATOR);
    }

    private static String primary(String tag) {
        final int separator = tag.indexOf(SUBTAG_SEPARATOR);
        return separator < 0 ? tag : tag.substring(0, separator);
    }
}
