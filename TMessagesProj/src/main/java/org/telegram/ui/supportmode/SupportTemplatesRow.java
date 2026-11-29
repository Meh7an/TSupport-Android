package org.telegram.ui.supportmode;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextDetailCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

final class SupportTemplatesRow {

    private static final int PADDING = 18;

    private SupportTemplatesRow() {
    }

    static final class Factory extends UItem.UItemFactory<TextDetailCell> {
        static {
            setup(new Factory());
        }

        @Override
        public TextDetailCell createView(
            Context context,
            RecyclerListView listView,
            int currentAccount,
            int classGuid,
            Theme.ResourcesProvider resourcesProvider
        ) {
            return new TextDetailCell(context, PADDING, resourcesProvider, false, false);
        }

        @Override
        public void bindView(
            View view,
            UItem item,
            boolean divider,
            UniversalAdapter adapter,
            UniversalRecyclerView listView
        ) {
            view.setId(item.id);
            final TextDetailCell cell = (TextDetailCell) view;
            if (TextUtils.isEmpty(item.textValue)) {
                cell.setTextAndValue(item.text, item.subtext, divider);
            } else {
                cell.setTextAndValue(item.text, item.subtext, item.textValue, divider);
            }
        }

        @Override
        public boolean contentsEquals(UItem a, UItem b) {
            return a.id == b.id && TextUtils.equals(a.text, b.text)
                && TextUtils.equals(a.subtext, b.subtext)
                && TextUtils.equals(a.textValue, b.textValue);
        }

        static UItem of(int id, CharSequence title, CharSequence detail, CharSequence label) {
            final UItem item = UItem.ofFactory(Factory.class);
            item.id = id;
            item.text = title;
            item.subtext = detail;
            item.textValue = label;
            return item;
        }
    }
}
