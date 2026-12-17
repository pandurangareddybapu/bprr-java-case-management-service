package com.bprr.casemanagement.sla.application;

import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import com.bprr.casemanagement.sla.api.SlaKind;
import com.bprr.casemanagement.sla.application.SlaCommands.SaveCalendar;
import com.bprr.casemanagement.sla.application.SlaCommands.SaveLevel;
import com.bprr.casemanagement.sla.application.SlaCommands.SavePolicy;
import com.bprr.casemanagement.sla.application.SlaViews.CalendarView;
import com.bprr.casemanagement.sla.application.SlaViews.HolidayView;
import com.bprr.casemanagement.sla.application.SlaViews.HoursView;
import com.bprr.casemanagement.sla.application.SlaViews.LevelView;
import com.bprr.casemanagement.sla.application.SlaViews.PolicyView;
import com.bprr.casemanagement.sla.domain.BusinessCalendar;
import com.bprr.casemanagement.sla.domain.SlaEscalationLevel;
import com.bprr.casemanagement.sla.domain.SlaPolicy;
import com.bprr.casemanagement.sla.domain.WorkingCalendar;
import com.bprr.casemanagement.sla.infrastructure.BusinessCalendarRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaPolicyRepository;
import com.bprr.casemanagement.sla.infrastructure.SlaTrackingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * SLA policies and business calendars. Changes apply to clocks started afterwards, and to open clocks
 * when their case is reclassified; running clocks keep their deadline.
 */
@Service
@Transactional
public class SlaAdminService {

    private final SlaPolicyRepository policies;
    private final BusinessCalendarRepository calendars;
    private final SlaTrackingRepository trackings;

    public SlaAdminService(SlaPolicyRepository policies, BusinessCalendarRepository calendars,
                           SlaTrackingRepository trackings) {
        this.policies = policies;
        this.calendars = calendars;
        this.trackings = trackings;
    }

    // ---- policies ------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<PolicyView> policies() {
        return policies.findAllByOrderByIdAsc().stream().map(SlaAdminService::toView).toList();
    }

    @Transactional(readOnly = true)
    public PolicyView policy(Long id) {
        return toView(requirePolicy(id));
    }

    public PolicyView createPolicy(SavePolicy command) {
        if (policies.findByName(command.name()).isPresent()) {
            throw new BusinessRuleException("SLA policy %s already exists.".formatted(command.name()));
        }
        var policy = new SlaPolicy(command.name(), command.resolutionMinutes(), requireCalendar(command.calendarId()));
        apply(policy, command);
        return toView(policies.save(policy));
    }

    public PolicyView updatePolicy(Long id, SavePolicy command) {
        var policy = requirePolicy(id);
        policies.findByName(command.name()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new BusinessRuleException("SLA policy %s already exists.".formatted(command.name()));
        });
        apply(policy, command);
        return toView(policy);
    }

    public void deletePolicy(Long id) {
        var policy = requirePolicy(id);
        if (trackings.existsByPolicyId(id)) {
            throw new BusinessRuleException("SLA policy %s is used by case SLAs; deactivate it instead."
                    .formatted(policy.getName()));
        }
        policies.delete(policy);
    }

    private void apply(SlaPolicy policy, SavePolicy command) {
        var calendar = requireCalendar(command.calendarId());
        if (!calendar.isActive()) {
            throw new BusinessRuleException("Calendar %s is inactive.".formatted(calendar.getName()));
        }
        List<SaveLevel> levels = command.levels() == null ? List.of() : command.levels();
        validateLevels(levels, command.responseMinutes() != null);
        policy.setName(command.name());
        policy.setCaseType(command.caseType());
        policy.setPriority(command.priority());
        policy.setCategoryCode(command.category());
        policy.setSeverity(command.severity());
        policy.setResponseMinutes(command.responseMinutes());
        policy.setResolutionMinutes(command.resolutionMinutes());
        policy.setPauseStatusSet(command.pauseStatuses());
        policy.setCalendar(calendar);
        if (command.active() != null) {
            policy.setActive(command.active());
        }
        policy.replaceLevels(levels.stream().map(l -> new SlaEscalationLevel.Definition(l.kind(), l.level(),
                l.thresholdPercent(), l.notifyUsers(), l.escalateCase())).toList());
    }

    /** Per kind: level numbers unique, and a higher level has a higher threshold. */
    static void validateLevels(List<SaveLevel> levels, boolean hasResponseTarget) {
        for (SlaKind kind : SlaKind.values()) {
            var ofKind = levels.stream().filter(l -> l.kind() == kind)
                    .sorted(Comparator.comparingInt(SaveLevel::level)).toList();
            if (kind == SlaKind.RESPONSE && !ofKind.isEmpty() && !hasResponseTarget) {
                throw new BusinessRuleException("Response escalation levels need a response target (responseMinutes).");
            }
            for (int i = 1; i < ofKind.size(); i++) {
                var previous = ofKind.get(i - 1);
                var current = ofKind.get(i);
                if (previous.level().intValue() == current.level().intValue()) {
                    throw new BusinessRuleException("%s level %d is defined twice.".formatted(kind, current.level()));
                }
                if (current.thresholdPercent() <= previous.thresholdPercent()) {
                    throw new BusinessRuleException("%s level %d must have a higher threshold than level %d."
                            .formatted(kind, current.level(), previous.level()));
                }
            }
        }
    }

    // ---- calendars -----------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<CalendarView> calendars() {
        return calendars.findAllByOrderByNameAsc().stream().map(SlaAdminService::toView).toList();
    }

    @Transactional(readOnly = true)
    public CalendarView calendar(Long id) {
        return toView(requireCalendar(id));
    }

    public CalendarView createCalendar(SaveCalendar command) {
        if (calendars.findByName(command.name()).isPresent()) {
            throw new BusinessRuleException("Calendar %s already exists.".formatted(command.name()));
        }
        var calendar = new BusinessCalendar(command.name(), zone(command.timeZone()), command.twentyFourSeven());
        apply(calendar, command);
        return toView(calendars.save(calendar));
    }

    public CalendarView updateCalendar(Long id, SaveCalendar command) {
        var calendar = requireCalendar(id);
        calendars.findByName(command.name()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new BusinessRuleException("Calendar %s already exists.".formatted(command.name()));
        });
        if (Boolean.FALSE.equals(command.active()) && policies.existsByCalendarId(id)) {
            throw new BusinessRuleException("Calendar %s is used by SLA policies.".formatted(calendar.getName()));
        }
        apply(calendar, command);
        return toView(calendar);
    }

    private void apply(BusinessCalendar calendar, SaveCalendar command) {
        calendar.setName(command.name());
        calendar.setTimeZone(zone(command.timeZone()));
        calendar.setTwentyFourSeven(command.twentyFourSeven());
        if (command.active() != null) {
            calendar.setActive(command.active());
        }
        Map<DayOfWeek, WorkingCalendar.Window> hours = new EnumMap<>(DayOfWeek.class);
        if (command.hours() != null) {
            command.hours().forEach((day, h) -> {
                try {
                    hours.put(day, new WorkingCalendar.Window(h.start(), h.end()));
                } catch (IllegalArgumentException ex) {
                    throw new BusinessRuleException("%s: %s".formatted(day, ex.getMessage()));
                }
            });
        }
        Map<LocalDate, String> holidays = new TreeMap<>();
        if (command.holidays() != null) {
            command.holidays().forEach(h -> holidays.put(h.date(), h.name()));
        }
        try {
            calendar.replaceHours(hours);
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(ex.getMessage());
        }
        calendar.replaceHolidays(holidays);
    }

    private static String zone(String timeZone) {
        try {
            return ZoneId.of(timeZone).getId();
        } catch (DateTimeException ex) {
            throw new BusinessRuleException("Unknown time zone: %s".formatted(timeZone));
        }
    }

    private SlaPolicy requirePolicy(Long id) {
        return policies.findById(id).orElseThrow(() -> new ResourceNotFoundException("SLA policy", id));
    }

    private BusinessCalendar requireCalendar(Long id) {
        return calendars.findById(id).orElseThrow(() -> new ResourceNotFoundException("Calendar", id));
    }

    private static PolicyView toView(SlaPolicy p) {
        return new PolicyView(p.getId(), p.getName(), p.getCaseType(), p.getPriority(), p.getCategoryCode(),
                p.getSeverity(), p.getResponseMinutes(), p.getResolutionMinutes(), p.pauseStatusSet(),
                p.getCalendar().getId(), p.getCalendar().getName(), p.isActive(),
                p.getLevels().stream().map(l -> new LevelView(l.getSlaKind(), l.getLevel(), l.getThresholdPercent(),
                        l.notifyUserList(), l.isEscalateCase())).toList());
    }

    private static CalendarView toView(BusinessCalendar c) {
        Map<DayOfWeek, HoursView> hours = new LinkedHashMap<>();
        c.hoursByDay().forEach((day, h) -> hours.put(day, new HoursView(h[0], h[1])));
        return new CalendarView(c.getId(), c.getName(), c.getTimeZone(), c.isTwentyFourSeven(), c.isActive(), hours,
                new ArrayList<>(c.getHolidays().stream().map(h -> new HolidayView(h.getHolidayDate(), h.getName()))
                        .toList()));
    }
}
