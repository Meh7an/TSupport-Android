package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportTemplateRepoImport;
import org.telegram.messenger.supportmode.SupportTemplatesError;
import org.telegram.messenger.supportmode.SupportTemplatesFileChangeError;
import org.telegram.messenger.supportmode.SupportTemplatesLoad;
import org.telegram.messenger.supportmode.SupportTemplatesManager;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;

import java.util.ArrayList;
import java.util.List;

final class SupportTemplatesTexts {

    private static final String ERROR_SEPARATOR = "\n\n";
    private static final String NAME_SEPARATOR = ", ";

    private SupportTemplatesTexts() {
    }

    static String fileInfo(SupportTemplatesManager.FileInfo file) {
        final String templates = templateCount(file.templateCount);
        if (file.editCount == 0) {
            return file.hasUrl
                ? formatString(R.string.SupportTemplatesFileInfoUrl, templates)
                : templates;
        }
        final String edited = formatPluralString("SupportTemplatesFileEdited", file.editCount);
        return formatString(file.hasUrl
            ? R.string.SupportTemplatesFileInfoEditedUrl
            : R.string.SupportTemplatesFileInfoEdited, templates, edited);
    }

    static String templateCount(int count) {
        return formatPluralString("SupportTemplatesFileTemplates", count);
    }

    static String listInfo(int templateCount, int editCount) {
        final String templates = templateCount(templateCount);
        if (editCount == 0) {
            return formatString(R.string.SupportTemplatesListInfo, templates);
        }
        return formatString(
            R.string.SupportTemplatesListInfoEdited,
            templates,
            formatPluralString("SupportTemplatesFileEdited", editCount)
        );
    }

    static String footer(List<SupportTemplatesError> errors) {
        if (errors.isEmpty()) {
            return getString(R.string.SupportTemplatesSettingsInfo);
        }
        return formatString(R.string.SupportTemplatesLastReload, joined(errors));
    }

    static void showResult(
        BaseFragment fragment,
        SupportTemplatesManager.ReloadResult result,
        String successText
    ) {
        showResult(fragment, new ArrayList<>(), result, successText);
    }

    static void showRepoResult(
        BaseFragment fragment,
        List<SupportTemplateRepoImport.Failure> failures,
        SupportTemplatesManager.ReloadResult result
    ) {
        final List<String> lines = new ArrayList<>();
        for (SupportTemplateRepoImport.Failure failure : failures) {
            lines.add(formatString(
                R.string.SupportTemplatesRepoFileError,
                failure.fileName,
                fileChangeErrorText(failure.error)
            ));
        }
        showResult(fragment, lines, result, getString(R.string.SupportTemplatesImported));
    }

    static String repoErrorText(SupportTemplateRepoImport.Opened opened) {
        switch (opened.problem) {
            case INVALID_URL:
                return getString(R.string.SupportTemplatesFileErrorInvalidUrl);
            case FETCH:
                return fileChangeErrorText(opened.fetchError);
            default:
                return getString(R.string.SupportTemplatesRepoErrorNotList);
        }
    }

    private static void showResult(
        BaseFragment fragment,
        List<String> failureLines,
        SupportTemplatesManager.ReloadResult result,
        String successText
    ) {
        if (fragment.getParentActivity() == null || fragment.getFragmentView() == null) {
            return;
        }
        final String updated = result.updatedFiles.isEmpty() ? null : formatString(
            R.string.SupportTemplatesUpdated, TextUtils.join(NAME_SEPARATOR, result.updatedFiles)
        );
        if (failureLines.isEmpty() && result.errors.isEmpty()) {
            final String text = updated == null ? successText : successText + " " + updated;
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.info, text).show();
            return;
        }
        final List<String> lines = new ArrayList<>(failureLines);
        lines.addAll(errorLines(result.errors));
        if (updated != null) {
            lines.add(updated);
        }
        new AlertDialog.Builder(fragment.getParentActivity())
            .setTitle(getString(R.string.SupportTemplatesErrorsTitle))
            .setMessage(TextUtils.join(ERROR_SEPARATOR, lines))
            .setPositiveButton(getString(R.string.OK), null)
            .show();
    }

    private static String joined(List<SupportTemplatesError> errors) {
        return TextUtils.join(ERROR_SEPARATOR, errorLines(errors));
    }

    private static List<String> errorLines(List<SupportTemplatesError> errors) {
        final List<String> lines = new ArrayList<>();
        for (SupportTemplatesError error : errors) {
            lines.add(errorText(error));
        }
        return lines;
    }

    static String errorText(SupportTemplatesError error) {
        switch (error.kind) {
            case WRONG_NAME:
                return formatString(R.string.SupportTemplatesErrorWrongName, error.name);
            case NOT_TEXT:
                return formatString(R.string.SupportTemplatesErrorNotText, error.name);
            case NO_TEMPLATES:
                return formatString(R.string.SupportTemplatesErrorNoTemplates, error.name);
            case TOO_LARGE:
                return formatString(R.string.SupportTemplatesErrorTooLarge, error.name, sizeText());
            case IMPORT_FAILED:
                return formatString(R.string.SupportTemplatesErrorImport, error.name);
            case UNREADABLE:
                return formatString(R.string.SupportTemplatesErrorUnreadable, error.name);
            case INVALID_URL:
                return urlText(R.string.SupportTemplatesErrorInvalidUrl, error);
            case UPDATE_NETWORK:
                return formatString(
                    R.string.SupportTemplatesErrorUpdateNetwork, error.name, error.url, error.reason
                );
            case UPDATE_NO_DATA:
                return urlText(R.string.SupportTemplatesErrorUpdateNoData, error);
            case UPDATE_HTTP:
                return formatString(
                    R.string.SupportTemplatesErrorUpdateHttp, error.name, error.url, error.status
                );
            case UPDATE_TOO_LARGE:
                return formatString(
                    R.string.SupportTemplatesErrorUpdateTooLarge, error.name, error.url, sizeText()
                );
            case UPDATE_NOT_TEXT:
                return urlText(R.string.SupportTemplatesErrorUpdateNotText, error);
            case UPDATE_NO_TEMPLATES:
                return urlText(R.string.SupportTemplatesErrorUpdateNoTemplates, error);
            default:
                return formatString(R.string.SupportTemplatesErrorSave, error.name);
        }
    }

    static String fileChangeErrorText(SupportTemplatesFileChangeError error) {
        switch (error.problem) {
            case WRONG_NAME:
                return getString(R.string.SupportTemplatesFileErrorWrongName);
            case NAME_TAKEN:
                return getString(R.string.SupportTemplatesFileErrorNameTaken);
            case FILE_MISSING:
                return getString(R.string.SupportTemplatesFileErrorMissing);
            case INVALID_URL:
                return getString(R.string.SupportTemplatesFileErrorInvalidUrl);
            case FETCH:
                return fetchErrorText(error);
            case NOT_TEXT:
                return getString(R.string.SupportTemplatesFileErrorNotText);
            case NO_TEMPLATES:
                return getString(R.string.SupportTemplatesFileErrorNoTemplates);
            default:
                return getString(R.string.SupportTemplatesFileErrorSave);
        }
    }

    private static String fetchErrorText(SupportTemplatesFileChangeError error) {
        switch (error.fetchKind) {
            case UPDATE_NETWORK:
                return formatString(R.string.SupportTemplatesFileErrorNetwork, error.reason);
            case UPDATE_HTTP:
                return formatString(R.string.SupportTemplatesFileErrorHttp, error.status);
            case UPDATE_TOO_LARGE:
                return formatString(R.string.SupportTemplatesFileErrorTooLarge, sizeText());
            default:
                return getString(R.string.SupportTemplatesFileErrorNoData);
        }
    }

    private static String urlText(int resId, SupportTemplatesError error) {
        return formatString(resId, error.name, error.url);
    }

    private static String sizeText() {
        return AndroidUtilities.formatFileSize(SupportTemplatesLoad.MAX_FILE_SIZE);
    }
}
