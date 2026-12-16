package com.locketapp.locket_app.core.services;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Pure transition rules. Call inside a transaction against a trusted clock. */
final class StreakPolicy {
    static final class Result {
        final long count;
        final boolean active, expired;
        final List<String> participants;
        Result(long count, boolean active, boolean expired, List<String> participants) {
            this.count = count; this.active = active; this.expired = expired; this.participants = participants;
        }
    }
    static long dayGap(String earlier, String later) {
        if (earlier == null || later == null) return 0;
        try {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("UTC"));
            format.setLenient(false);
            return (format.parse(later).getTime() - format.parse(earlier).getTime()) / 86400000L;
        } catch (Exception e) { throw new IllegalArgumentException("Ngày chuỗi không hợp lệ", e); }
    }
    static long remainingAfterRelight(boolean exists, long count, boolean active, String usedMonth, long used, String currentMonth) {
        if (!exists || count <= 0 || active) throw new IllegalStateException("Không có chuỗi đã tắt để thắp lại.");
        long currentUsed = currentMonth.equals(usedMonth) ? used : 0;
        if (currentUsed >= 5) throw new IllegalStateException("Đã hết 5 lần thắp lại trong tháng này.");
        return 4 - currentUsed;
    }
    static Result onMessage(long count, boolean active, String lastDate, String today,
                            List<String> previous, String sender, String peer) {
        List<String> participants = previous == null ? new ArrayList<>() : new ArrayList<>(previous);
        long gap = dayGap(lastDate, today);
        if (gap < 0) throw new IllegalArgumentException("Ngày thiết bị không hợp lệ");
        boolean expired = active && count > 0 && (gap > 1 || (gap == 1 && participants.size() < 2));
        if (gap > 0) participants.clear();
        if (!participants.contains(sender)) {
            participants.add(sender);
            if (participants.contains(peer)) {
                if (active && !expired) count++;
                else if (count == 0) { count = 1; active = true; }
            }
        }
        return new Result(count, active && !expired, expired, participants);
    }
}
