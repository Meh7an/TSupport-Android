package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportChatPeriod;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportSettings;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplatesManager;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Cells.TextDetailCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;

public class SupportSettingsActivity extends UniversalFragment
    implements NotificationCenter.NotificationCenterDelegate {

    public static final int ID_SEND_SILENTLY = 1;
    public static final int ID_CHATS_PERIOD = 2;
    public static final int ID_LOAD_MORE = 3;
    public static final int ID_FIX_CHATS_ORDER = 4;
    public static final int ID_SWITCHING = 6;
    public static final int ID_HIDE_KEYBOARD = 7;
    public static final int ID_SWIPE_NEXT = 8;
    public static final int ID_TEMPLATES_AUTOCOMPLETE = 9;
    public static final int ID_TEMPLATES_IMPORT = 10;
    public static final int ID_TEMPLATES_RELOAD = 11;
    private static final int ID_TEMPLATES_OWN = 12;
    public static final int ID_HIDE_OUTGOING_ONLY = 13;
    public static final int ID_TRAILING_TAGS = 14;
    public static final int ID_COLLAPSE_TAGS = 15;
    public static final int ID_AUTO_DOWNLOAD = 16;
    public static final int ID_IN_APP_NOTIFICATIONS = 17;
    private static final int ID_HIDE_PROFILE_PHOTOS = 18;
    private static final int ID_SHORTCUTS = 19;
    public static final int ID_TEMPLATES_REPOS = 20;
    private static final int ID_PERIOD_FIRST = 100;
    private static final int ID_SWITCH_FIRST = 200;
    private static final int ID_TEMPLATE_FILE_FIRST = 1000;
    private static final int REQUEST_IMPORT_TEMPLATES = 4250;
    private static final String TEMPLATE_MIME_TYPE = "text/plain";
    private static final SupportSettings.SwitchBehavior[] SWITCH_BEHAVIORS = {
        SupportSettings.SwitchBehavior.NONE,
        SupportSettings.SwitchBehavior.NEXT,
        SupportSettings.SwitchBehavior.PREVIOUS
    };

    private int highlightItemId;
    private final List<String> templateFileNames = new ArrayList<>();

    public SupportSettingsActivity highlight(int itemId) {
        highlightItemId = itemId;
        return this;
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        getNotificationCenter().addObserver(this, NotificationCenter.dialogsNeedReload);
        getNotificationCenter().addObserver(this, NotificationCenter.supportTemplatesDidChange);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        getNotificationCenter().removeObserver(this, NotificationCenter.dialogsNeedReload);
        getNotificationCenter().removeObserver(this, NotificationCenter.supportTemplatesDidChange);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        final boolean reloads = id == NotificationCenter.dialogsNeedReload
            || id == NotificationCenter.supportTemplatesDidChange;
        if (reloads && listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        if (highlightItemId != 0) {
            final int itemId = highlightItemId;
            highlightItemId = 0;
            listView.highlightRow(() -> listView.findPositionByItemId(itemId));
        }
        return fragmentView;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.SupportSettingsTitle);
    }

    private SupportController getSupport() {
        return SupportController.getInstance(currentAccount);
    }

    private SupportSettings getSettings() {
        return getSupport().getSettings();
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final SupportSettings settings = getSettings();
        if (settings == null) {
            return;
        }
        items.add(UItem.asHeader(ID_SWITCHING, getString(R.string.SupportSwitchingHeader)));
        final SupportSettings.SwitchBehavior behavior = settings.getSwitchBehavior();
        for (int i = 0; i < SWITCH_BEHAVIORS.length; i++) {
            items.add(UItem.asRadio(ID_SWITCH_FIRST + i, switchTitle(SWITCH_BEHAVIORS[i])).setChecked(SWITCH_BEHAVIORS[i] == behavior));
        }
        items.add(UItem.asShadow(null));

        items.add(UItem.asCheck(ID_SEND_SILENTLY, getString(R.string.SupportSettingsSendSilently)).setChecked(settings.isSendAllSilently()));
        items.add(UItem.asCheck(ID_HIDE_KEYBOARD, getString(R.string.SupportHideKeyboardTitle)).setChecked(settings.isHideKeyboardOnSwitch()));
        items.add(UItem.asShadow(getString(R.string.SupportHideKeyboardInfo)));

        items.add(UItem.asCheck(ID_SWIPE_NEXT, getString(R.string.SupportSwipeNextTitle)).setChecked(settings.isSwipeToNextChat()));
        items.add(UItem.asShadow(getString(R.string.SupportSwipeNextInfo)));

        items.add(UItem.asCheck(ID_FIX_CHATS_ORDER, getString(R.string.SupportFixOrderTitle)).setChecked(settings.isFixChatsOrder()));
        items.add(UItem.asShadow(getString(R.string.SupportFixOrderInfo)));

        items.add(UItem.asCheck(ID_HIDE_OUTGOING_ONLY, getString(R.string.SupportHideOutgoingOnlyTitle)).setChecked(settings.isHideChatsWithoutIncomingMessages()));
        items.add(UItem.asShadow(getString(R.string.SupportHideOutgoingOnlyInfo)));

        items.add(UItem.asCheck(ID_AUTO_DOWNLOAD, getString(R.string.SupportQuietAutoDownload)).setChecked(settings.isAutomaticMediaDownload()));
        items.add(UItem.asCheck(ID_HIDE_PROFILE_PHOTOS, getString(R.string.SupportQuietHideProfilePhotos)).setChecked(settings.isHideProfilePhotos()));
        items.add(UItem.asCheck(ID_IN_APP_NOTIFICATIONS, getString(R.string.SupportQuietInAppNotifications)).setChecked(settings.isInAppNotifications()));
        items.add(UItem.asShadow(getString(R.string.SupportQuietInfo)));

        final boolean trailingTags = settings.isTrailingTags();
        items.add(UItem.asCheck(ID_TRAILING_TAGS, getString(R.string.SupportTagsShow)).setChecked(trailingTags));
        if (trailingTags) {
            items.add(UItem.asCheck(ID_COLLAPSE_TAGS, getString(R.string.SupportTagsCollapse)).setChecked(settings.isCollapseMiddleTags()));
        }
        items.add(UItem.asShadow(getString(trailingTags ? R.string.SupportTagsInfo : R.string.SupportTagsInfoOff)));

        items.add(UItem.asHeader(ID_CHATS_PERIOD, getString(R.string.SupportChatLoadingHeader)));
        final int selected = settings.getChatLoadPeriod();
        for (int i = 0; i < SupportChatPeriod.PERIODS.length; i++) {
            final int period = SupportChatPeriod.PERIODS[i];
            items.add(UItem.asRadio(ID_PERIOD_FIRST + i, periodTitle(period)).setChecked(period == selected));
        }
        items.add(UItem.asShadow(getString(R.string.SupportChatLoadingInfo)));

        final SupportChatPeriod.State state = getSupport().storedChatsState();
        if (state.kind == SupportChatPeriod.Kind.LOADING) {
            items.add(UItem.asButton(ID_LOAD_MORE, getString(R.string.SupportChatLoadingLoading)).setEnabled(false));
            items.add(UItem.asShadow(null));
        } else if (state.isHeld()) {
            final String date = LocaleController.getInstance().getChatFullDate().format(state.holeTimestamp * 1000L);
            items.add(UItem.asButton(ID_LOAD_MORE, getString(R.string.SupportChatLoadingLoadMore)).accent());
            items.add(UItem.asShadow(formatString(R.string.SupportChatLoadingLoadedBackTo, date)));
        }
        if (AndroidUtilities.usingHardwareInput) {
            items.add(UItem.asButton(ID_SHORTCUTS, getString(R.string.SupportShortcutsTitle)));
            items.add(UItem.asShadow(null));
        }
        fillTemplateItems(items, settings);
    }

    private void fillTemplateItems(ArrayList<UItem> items, SupportSettings settings) {
        templateFileNames.clear();
        final SupportTemplateFiles templates = getSupport().getTemplateFiles();
        if (templates == null) {
            return;
        }
        final SupportTemplatesManager.State state = templates.state();
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesHeader)));
        items.add(UItem.asCheck(
            ID_TEMPLATES_AUTOCOMPLETE, getString(R.string.SupportTemplatesAutocomplete)
        ).setChecked(settings.isTemplatesAutocomplete()));
        items.add(UItem.asButton(
            ID_TEMPLATES_OWN,
            getString(R.string.SupportTemplatesMyTemplates),
            state.ownTemplateCount == 0 ? "" : String.valueOf(state.ownTemplateCount)
        ));
        items.add(UItem.asButton(
            ID_TEMPLATES_IMPORT, getString(R.string.SupportTemplatesImport)
        ).accent());
        final int repoCount = templates.repos().size();
        items.add(UItem.asButton(
            ID_TEMPLATES_REPOS,
            getString(R.string.SupportTemplatesRepos),
            repoCount == 0 ? "" : String.valueOf(repoCount)
        ).accent());
        final int reloadTitle = state.isReloading
            ? R.string.SupportTemplatesReloading
            : R.string.SupportTemplatesReload;
        items.add(UItem.asButton(ID_TEMPLATES_RELOAD, getString(reloadTitle))
            .accent()
            .setEnabled(!state.isReloading));
        for (SupportTemplatesManager.FileInfo file : state.files) {
            items.add(TextDetailCell.Factory.of(
                ID_TEMPLATE_FILE_FIRST + templateFileNames.size(),
                file.name,
                SupportTemplatesTexts.fileInfo(file)
            ));
            templateFileNames.add(file.name);
        }
        items.add(UItem.asShadow(SupportTemplatesTexts.footer(state.errors)));
    }

    private static String switchTitle(SupportSettings.SwitchBehavior behavior) {
        switch (behavior) {
            case NEXT:
                return getString(R.string.SupportSwitchingNext);
            case PREVIOUS:
                return getString(R.string.SupportSwitchingPrevious);
            default:
                return getString(R.string.SupportSwitchingJustSend);
        }
    }

    private static String periodTitle(int period) {
        switch (period) {
            case SupportChatPeriod.DAY:
                return formatPluralString("Days", 1);
            case SupportChatPeriod.WEEK:
                return formatPluralString("Weeks", 1);
            case SupportChatPeriod.MONTH:
                return formatPluralString("Months", 1);
            case SupportChatPeriod.YEAR:
                return formatPluralString("Years", 1);
            default:
                return getString(R.string.SupportChatLoadingAll);
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final SupportSettings settings = getSettings();
        if (settings == null) {
            return;
        }
        if (item.id == ID_SEND_SILENTLY) {
            settings.setSendAllSilently(!settings.isSendAllSilently());
            listView.adapter.update(true);
        } else if (item.id == ID_HIDE_KEYBOARD) {
            settings.setHideKeyboardOnSwitch(!settings.isHideKeyboardOnSwitch());
            listView.adapter.update(true);
        } else if (item.id == ID_SWIPE_NEXT) {
            settings.setSwipeToNextChat(!settings.isSwipeToNextChat());
            listView.adapter.update(true);
        } else if (item.id == ID_FIX_CHATS_ORDER) {
            getSupport().setFixChatsOrder(!settings.isFixChatsOrder());
            listView.adapter.update(true);
        } else if (item.id == ID_HIDE_OUTGOING_ONLY) {
            getSupport().setHideChatsWithoutIncomingMessages(!settings.isHideChatsWithoutIncomingMessages());
            listView.adapter.update(true);
        } else if (item.id == ID_AUTO_DOWNLOAD) {
            getSupport().setAutomaticMediaDownload(!settings.isAutomaticMediaDownload());
            listView.adapter.update(true);
        } else if (item.id == ID_HIDE_PROFILE_PHOTOS) {
            getSupport().setHideProfilePhotos(!settings.isHideProfilePhotos());
            listView.adapter.update(true);
        } else if (item.id == ID_IN_APP_NOTIFICATIONS) {
            settings.setInAppNotifications(!settings.isInAppNotifications());
            listView.adapter.update(true);
        } else if (item.id == ID_TRAILING_TAGS) {
            settings.setTrailingTags(!settings.isTrailingTags());
            listView.adapter.update(true);
        } else if (item.id == ID_COLLAPSE_TAGS) {
            settings.setCollapseMiddleTags(!settings.isCollapseMiddleTags());
            listView.adapter.update(true);
        } else if (item.id == ID_TEMPLATES_AUTOCOMPLETE) {
            settings.setTemplatesAutocomplete(!settings.isTemplatesAutocomplete());
            listView.adapter.update(true);
        } else if (item.id == ID_TEMPLATES_IMPORT) {
            pickTemplateFiles();
        } else if (item.id == ID_TEMPLATES_RELOAD) {
            reloadTemplates();
        } else if (item.id == ID_TEMPLATES_REPOS) {
            presentFragment(new SupportTemplateReposActivity());
        } else if (item.id == ID_SHORTCUTS) {
            presentFragment(new SupportShortcutsActivity());
        } else if (item.id == ID_TEMPLATES_OWN) {
            presentFragment(SupportTemplatesListActivity.forOwn());
        } else if (item.id >= ID_TEMPLATE_FILE_FIRST
            && item.id - ID_TEMPLATE_FILE_FIRST < templateFileNames.size()) {
            presentFragment(SupportTemplatesListActivity.forFile(
                templateFileNames.get(item.id - ID_TEMPLATE_FILE_FIRST)
            ));
        } else if (item.id == ID_LOAD_MORE) {
            final SupportChatPeriod.State state = getSupport().storedChatsState();
            if (state.isHeld()) {
                getSupport().loadMoreChats(state.holeTimestamp);
            }
        } else if (item.id >= ID_SWITCH_FIRST && item.id < ID_SWITCH_FIRST + SWITCH_BEHAVIORS.length) {
            settings.setSwitchBehavior(SWITCH_BEHAVIORS[item.id - ID_SWITCH_FIRST]);
            listView.adapter.update(true);
        } else if (item.id >= ID_PERIOD_FIRST && item.id < ID_PERIOD_FIRST + SupportChatPeriod.PERIODS.length) {
            selectPeriod(settings, SupportChatPeriod.PERIODS[item.id - ID_PERIOD_FIRST]);
        }
    }

    private void selectPeriod(SupportSettings settings, int period) {
        if (period == settings.getChatLoadPeriod()) {
            return;
        }
        final int title;
        final int text;
        final int action;
        switch (SupportChatPeriod.confirmation(period)) {
            case ALL:
                title = R.string.SupportChatLoadingAllTitle;
                text = R.string.SupportChatLoadingAllText;
                action = R.string.SupportChatLoadingAllAction;
                break;
            case YEAR:
                title = R.string.SupportChatLoadingYearTitle;
                text = R.string.SupportChatLoadingYearText;
                action = R.string.SupportChatLoadingLoadAction;
                break;
            case MONTH:
                title = R.string.SupportChatLoadingMonthTitle;
                text = R.string.SupportChatLoadingMonthText;
                action = R.string.SupportChatLoadingLoadAction;
                break;
            default:
                applyPeriod(period);
                return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(getContext())
            .setTitle(getString(title))
            .setMessage(getString(text))
            .setPositiveButton(getString(action), (dialog, which) -> applyPeriod(period))
            .setNegativeButton(getString(R.string.Cancel), null);
        if (period == SupportSettings.ALL_CHATS_LOAD_PERIOD) {
            builder.makeRed(AlertDialog.BUTTON_POSITIVE);
        }
        builder.show();
    }

    private void applyPeriod(int period) {
        getSupport().setChatLoadPeriod(period);
        listView.adapter.update(true);
    }

    private void pickTemplateFiles() {
        try {
            final Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            intent.setType(TEMPLATE_MIME_TYPE);
            startActivityForResult(intent, REQUEST_IMPORT_TEMPLATES);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_IMPORT_TEMPLATES || resultCode != Activity.RESULT_OK) {
            return;
        }
        if (data == null) {
            return;
        }
        final List<Uri> uris = new ArrayList<>();
        final ClipData clipData = data.getClipData();
        if (clipData != null) {
            for (int i = 0; i < clipData.getItemCount(); i++) {
                final Uri uri = clipData.getItemAt(i).getUri();
                if (uri != null) {
                    uris.add(uri);
                }
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        final SupportTemplateFiles templates = getSupport().getTemplateFiles();
        if (uris.isEmpty() || templates == null) {
            return;
        }
        templates.importFiles(uris, result -> SupportTemplatesTexts.showResult(
            this, result, getString(R.string.SupportTemplatesImported)
        ));
    }

    private void reloadTemplates() {
        final SupportTemplateFiles templates = getSupport().getTemplateFiles();
        if (templates == null || templates.state().isReloading) {
            return;
        }
        templates.reload(result -> SupportTemplatesTexts.showResult(
            this, result, getString(R.string.SupportTemplatesReloaded)
        ));
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        final int index = item.id - ID_TEMPLATE_FILE_FIRST;
        if (index < 0 || index >= templateFileNames.size()) {
            return false;
        }
        final String name = templateFileNames.get(index);
        final AlertDialog.Builder builder = new AlertDialog.Builder(getContext())
            .setMessage(formatString(R.string.SupportTemplatesRemoveFileText, name))
            .setPositiveButton(
                getString(R.string.SupportTemplatesRemoveFileAction),
                (dialog, which) -> removeTemplateFile(name)
            )
            .setNegativeButton(getString(R.string.Cancel), null);
        builder.makeRed(AlertDialog.BUTTON_POSITIVE);
        builder.show();
        return true;
    }

    private void removeTemplateFile(String name) {
        final SupportTemplateFiles templates = getSupport().getTemplateFiles();
        if (templates != null) {
            templates.removeFile(name);
        }
    }
}
