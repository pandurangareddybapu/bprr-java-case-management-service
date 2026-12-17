package com.bprr.casemanagement.notifications.application;

import com.bprr.casemanagement.notifications.application.NotificationViews.PreferenceView;
import com.bprr.casemanagement.notifications.application.NotificationViews.SavePreference;
import com.bprr.casemanagement.notifications.domain.NotificationChannel;
import com.bprr.casemanagement.notifications.domain.NotificationPreference;
import com.bprr.casemanagement.notifications.domain.NotificationType;
import com.bprr.casemanagement.notifications.infrastructure.NotificationPreferenceRepository;
import com.bprr.casemanagement.shared.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Per-user, per-type, per-channel opt-outs. Everything is on unless the user turned it off. */
@Service
@Transactional
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferences;
    private final CurrentUser currentUser;

    public NotificationPreferenceService(NotificationPreferenceRepository preferences, CurrentUser currentUser) {
        this.preferences = preferences;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public boolean allows(String username, NotificationType type, NotificationChannel channel) {
        return preferences.findByUsernameAndTypeAndChannel(username, type, channel)
                .map(NotificationPreference::isEnabled).orElse(true);
    }

    /** Every type and channel for the current user, with the effective setting. */
    @Transactional(readOnly = true)
    public List<PreferenceView> mine() {
        String me = currentUser.username();
        var stored = preferences.findByUsername(me);
        var result = new ArrayList<PreferenceView>();
        for (NotificationType type : NotificationType.values()) {
            for (NotificationChannel channel : NotificationChannel.values()) {
                boolean enabled = stored.stream()
                        .filter(p -> p.getType() == type && p.getChannel() == channel)
                        .findFirst().map(NotificationPreference::isEnabled).orElse(true);
                result.add(new PreferenceView(type, channel, enabled));
            }
        }
        return result;
    }

    public List<PreferenceView> update(List<SavePreference> changes) {
        String me = currentUser.username();
        for (SavePreference change : changes) {
            preferences.findByUsernameAndTypeAndChannel(me, change.type(), change.channel())
                    .ifPresentOrElse(p -> p.setEnabled(change.enabled()),
                            () -> preferences.save(new NotificationPreference(me, change.type(), change.channel(),
                                    change.enabled())));
        }
        return mine();
    }
}
