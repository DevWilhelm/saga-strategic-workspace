package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.work.ImportPreviewResponse;
import com.rin.sagasia.dto.work.ImportResultResponse;
import com.rin.sagasia.entity.DailyUpdate;
import com.rin.sagasia.entity.DailyUpdateItem;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.entity.WorkProject;
import com.rin.sagasia.enums.UpdateItemKind;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.repository.DailyUpdateRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.repository.WorkProjectRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.WorkImportService;
import com.rin.sagasia.util.XlsxWorkbook;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the daily-call tracker: one sheet per month; a row of dates above a row of "Completed Tasks" /
 * "Current and Upcoming Tasks" headers; one row per person with the name in column A (SPEC.md, 12.2 W17).
 */
@Service
@RequiredArgsConstructor
public class WorkImportServiceImpl implements WorkImportService {

    private static final String DONE_HEADER = "completed tasks";
    private static final String NEXT_HEADER = "current and upcoming tasks";
    private static final Pattern US_DATE = Pattern.compile("(\\d{1,2})/(\\d{1,2})/(\\d{4})");
    private static final Pattern ISO_DATE = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");
    private static final Pattern SHEET_MONTH = Pattern.compile("(?i)(january|february|march|april|may|june|july|august|september|october|november|december)\\s+(\\d{4})");
    private static final Pattern PLACEHOLDER = Pattern.compile("(?i)x+|[a-z]");

    private final DailyUpdateRepository updateRepository;
    private final UserRepository userRepository;
    private final WorkProjectRepository projectRepository;

    /** Text of one person's two cells on one day. */
    private static final class Cells {
        final StringBuilder done = new StringBuilder();
        final StringBuilder next = new StringBuilder();
    }

    private record Parsed(List<String> sheets, Map<String, SortedMap<LocalDate, Cells>> people, int days) {
    }

    // ------------------------------------------------------------------ preview

    @Override
    @Transactional(readOnly = true)
    public ImportPreviewResponse preview(byte[] file, UserPrincipal actor) {
        requireSuper(actor);
        Parsed p = parse(file);
        List<User> users = userRepository.findAll();
        LocalDate from = null;
        LocalDate to = null;
        int cells = 0;
        List<ImportPreviewResponse.ImportPerson> people = new ArrayList<>();
        for (Map.Entry<String, SortedMap<LocalDate, Cells>> e : p.people().entrySet()) {
            SortedMap<LocalDate, Cells> days = e.getValue();
            if (days.isEmpty()) continue;
            from = from == null || days.firstKey().isBefore(from) ? days.firstKey() : from;
            to = to == null || days.lastKey().isAfter(to) ? days.lastKey() : to;
            cells += days.size();
            User match = suggest(e.getKey(), users);
            people.add(new ImportPreviewResponse.ImportPerson(e.getKey(), days.size(),
                    match == null ? null : match.getId(), match == null ? null : WorkPlanSupport.displayName(match)));
        }
        return new ImportPreviewResponse(p.sheets(), from, to, p.days(), cells, people);
    }

    /** A user whose name, display name, username, email name or first name equals one part of "A / B" — if only one does. */
    static User suggest(String name, List<User> users) {
        Set<String> tokens = new HashSet<>();
        for (String t : name.split("/")) {
            if (!t.isBlank()) tokens.add(t.trim().toLowerCase(Locale.ROOT));
        }
        User found = null;
        for (User u : users) {
            Set<String> keys = new HashSet<>();
            addKeys(keys, u.getName());
            addKeys(keys, u.getDisplayName());
            addKeys(keys, u.getUsername());
            if (u.getEmail() != null) addKeys(keys, u.getEmail().split("@")[0]);
            if (keys.stream().anyMatch(tokens::contains)) {
                if (found != null) return null;   // more than one: let the person choose
                found = u;
            }
        }
        return found;
    }

    private static void addKeys(Set<String> keys, String value) {
        if (value == null || value.isBlank()) return;
        String v = value.trim().toLowerCase(Locale.ROOT);
        keys.add(v);
        keys.add(v.split("[\\s.]+")[0]);   // first name, or "pim" of "pim.w"
    }

    // ------------------------------------------------------------------ import

    @Override
    @Transactional
    public ImportResultResponse run(byte[] file, Map<String, UUID> mapping, UserPrincipal actor) {
        requireSuper(actor);
        if (mapping == null || mapping.values().stream().allMatch(Objects::isNull)) {
            throw new FieldValidationException("mapping", "Match at least one name to a user.");
        }
        Parsed p = parse(file);
        Map<UUID, User> users = new HashMap<>();
        for (UUID id : new HashSet<>(mapping.values())) {
            if (id == null) continue;
            users.put(id, userRepository.findById(id)
                    .orElseThrow(() -> new FieldValidationException("mapping", "A matched user doesn't exist any more.")));
        }
        Map<String, WorkProject> projectKeys = new HashMap<>();
        for (WorkProject wp : projectRepository.findAll()) {   // closed projects too: this is history
            projectKeys.putIfAbsent(wp.getCode().toLowerCase(Locale.ROOT), wp);
            projectKeys.putIfAbsent(wp.getName().toLowerCase(Locale.ROOT), wp);
        }

        // Several names may point at one user (e.g. a row repeated in a sheet): their cells are joined.
        Map<UUID, SortedMap<LocalDate, Cells>> byUser = new HashMap<>();
        int skippedUnmapped = 0;
        for (Map.Entry<String, SortedMap<LocalDate, Cells>> e : p.people().entrySet()) {
            UUID userId = mapping.get(e.getKey());
            if (userId == null) {
                skippedUnmapped += e.getValue().size();
                continue;
            }
            SortedMap<LocalDate, Cells> target = byUser.computeIfAbsent(userId, k -> new TreeMap<>());
            e.getValue().forEach((date, c) -> {
                Cells t = target.computeIfAbsent(date, k -> new Cells());
                join(t.done, c.done);
                join(t.next, c.next);
            });
        }

        int created = 0;
        int lines = 0;
        int skippedExisting = 0;
        List<DailyUpdate> batch = new ArrayList<>();
        for (Map.Entry<UUID, SortedMap<LocalDate, Cells>> e : byUser.entrySet()) {
            SortedMap<LocalDate, Cells> days = e.getValue();
            Set<LocalDate> existing = new HashSet<>();
            for (Object[] key : updateRepository.findKeysBetween(List.of(e.getKey()), days.firstKey(), days.lastKey())) {
                existing.add((LocalDate) key[1]);
            }
            for (Map.Entry<LocalDate, Cells> d : days.entrySet()) {
                if (existing.contains(d.getKey())) {
                    skippedExisting++;   // never overwrite what someone wrote in the system
                    continue;
                }
                DailyUpdate u = DailyUpdate.builder().user(users.get(e.getKey())).workDate(d.getKey()).imported(true).build();
                addLines(u, UpdateItemKind.DONE, d.getValue().done.toString(), projectKeys);
                addLines(u, UpdateItemKind.NEXT, d.getValue().next.toString(), projectKeys);
                if (u.getItems().isEmpty()) continue;
                lines += u.getItems().size();
                created++;
                batch.add(u);
                if (batch.size() >= 200) {
                    updateRepository.saveAll(batch);
                    updateRepository.flush();
                    batch.clear();
                }
            }
        }
        updateRepository.saveAll(batch);
        updateRepository.flush();
        return new ImportResultResponse(created, lines, skippedExisting, skippedUnmapped);
    }

    private static void join(StringBuilder into, StringBuilder more) {
        if (more.isEmpty()) return;
        if (!into.isEmpty()) into.append('\n');
        into.append(more);
    }

    /**
     * Splits a cell into lines. "AB: text" or a line that is only a project name ("Artbox", then lines under it) sets
     * the project; bullets are dropped; one-letter and "xxx" placeholders are skipped.
     */
    static void addLines(DailyUpdate u, UpdateItemKind kind, String cell, Map<String, WorkProject> projectKeys) {
        WorkProject heading = null;
        int position = 0;
        for (String raw : cell.split("\\r?\\n")) {
            String trimmed = raw.trim().replaceFirst("^'", "");   // a text-marker apostrophe, as some writers add
            boolean bullet = trimmed.matches("^[\\-•*].*");
            String text = trimmed.replaceFirst("^[\\-•*\\s]+", "").trim();
            if (text.isEmpty() || PLACEHOLDER.matcher(text).matches()) continue;
            WorkProject asHeading = projectKeys.get(text.replaceFirst(":$", "").trim().toLowerCase(Locale.ROOT));
            if (asHeading != null && !bullet) {
                heading = asHeading;
                continue;
            }
            WorkProject project = heading;
            WorkPlanSupport.Recognised r = WorkPlanSupport.recognise(text, projectKeys);
            if (r != null) {
                project = r.project();
                text = r.text();
            }
            if (position >= DailyUpdateServiceImpl.LINES_MAX) break;
            if (text.length() > DailyUpdateServiceImpl.LINE_MAX) text = text.substring(0, DailyUpdateServiceImpl.LINE_MAX - 1) + "…";
            u.getItems().add(DailyUpdateItem.builder().update(u).kind(kind).text(text).project(project).position(position++).build());
        }
    }

    // ------------------------------------------------------------------ reading the file

    private static Parsed parse(byte[] file) {
        List<XlsxWorkbook.Sheet> sheets;
        try {
            sheets = XlsxWorkbook.read(file);
        } catch (IOException e) {
            throw new FieldValidationException("file", e.getMessage());
        }
        List<String> used = new ArrayList<>();
        Map<String, SortedMap<LocalDate, Cells>> people = new LinkedHashMap<>();
        Set<LocalDate> allDays = new HashSet<>();
        for (XlsxWorkbook.Sheet s : sheets) {
            Integer headerRow = s.rows().entrySet().stream()
                    .filter(r -> r.getValue().values().stream().anyMatch(v -> DONE_HEADER.equals(v.trim().toLowerCase(Locale.ROOT))))
                    .map(Map.Entry::getKey).findFirst().orElse(null);
            if (headerRow == null || headerRow < 2) continue;
            YearMonth month = sheetMonth(s.name());
            Map<Integer, String> headers = s.rows().get(headerRow);
            Map<Integer, LocalDate> doneColumns = new TreeMap<>();
            headers.forEach((col, v) -> {
                if (!DONE_HEADER.equals(v.trim().toLowerCase(Locale.ROOT))) return;
                LocalDate d = date(s.cell(headerRow - 1, col));
                if (d == null || (month != null && !YearMonth.from(d).equals(month))) return;   // stale columns from a copied sheet
                doneColumns.put(col, d);
            });
            if (doneColumns.isEmpty()) continue;
            used.add(s.name());
            allDays.addAll(doneColumns.values());
            for (Map.Entry<Integer, SortedMap<Integer, String>> row : s.rows().tailMap(headerRow + 1).entrySet()) {
                String name = row.getValue().get(0);
                if (name == null || name.isBlank()) continue;
                String key = name.trim().replaceAll("\\s+", " ");
                for (Map.Entry<Integer, LocalDate> dc : doneColumns.entrySet()) {
                    String done = row.getValue().get(dc.getKey());
                    String nextHeader = headers.get(dc.getKey() + 1);
                    String next = nextHeader != null && NEXT_HEADER.equals(nextHeader.trim().toLowerCase(Locale.ROOT))
                            ? row.getValue().get(dc.getKey() + 1) : null;
                    if ((done == null || done.isBlank()) && (next == null || next.isBlank())) continue;
                    Cells c = people.computeIfAbsent(key, k -> new TreeMap<>()).computeIfAbsent(dc.getValue(), k -> new Cells());
                    if (done != null && !done.isBlank()) join(c.done, new StringBuilder(done));
                    if (next != null && !next.isBlank()) join(c.next, new StringBuilder(next));
                }
            }
        }
        if (used.isEmpty()) {
            throw new FieldValidationException("file",
                    "No daily-call sheets found. Each sheet needs a row of dates above \"Completed Tasks\" / \"Current and Upcoming Tasks\".");
        }
        return new Parsed(used, people, allDays.size());
    }

    private static YearMonth sheetMonth(String name) {
        Matcher m = SHEET_MONTH.matcher(name == null ? "" : name);
        return m.find() ? YearMonth.of(Integer.parseInt(m.group(2)), Month.valueOf(m.group(1).toUpperCase(Locale.ROOT))) : null;
    }

    /** An Excel date number, "7/1/2026 (Wednesday)" (month first) or "2026-07-01". */
    static LocalDate date(String v) {
        if (v == null || v.isBlank()) return null;
        String s = v.trim();
        try {
            double serial = Double.parseDouble(s);
            if (serial > 30000 && serial < 80000) return LocalDate.of(1899, 12, 30).plusDays((long) Math.floor(serial));
            return null;
        } catch (NumberFormatException ignored) {
            // not a number
        }
        try {
            Matcher m = US_DATE.matcher(s);
            if (m.find()) return LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
            m = ISO_DATE.matcher(s);
            if (m.find()) return LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        } catch (java.time.DateTimeException ignored) {
            // e.g. 2/30/2026
        }
        return null;
    }

    private static void requireSuper(UserPrincipal actor) {
        if (!WorkPlanSupport.isSuperAdmin(actor)) throw new AccessDeniedException("Only Super Admins can import the tracker.");
    }
}
