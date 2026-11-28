package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SupportTemplatesDelta {

    public final List<SupportTemplatesQuestion> added = new ArrayList<>();
    public final List<SupportTemplatesQuestion> changed = new ArrayList<>();
    public final List<SupportTemplatesQuestion> removed = new ArrayList<>();
    final Map<String, List<String>> keys = new HashMap<>();

    public boolean isEmpty() {
        return added.isEmpty() && changed.isEmpty() && removed.isEmpty();
    }
}
