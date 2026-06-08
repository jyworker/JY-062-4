package com.ddz.tournament.engine;

import com.ddz.tournament.model.Appeal;
import com.ddz.tournament.model.AppealStatus;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class AppealManager {
    private final int appealWindowMinutes;
    private final Map<String, Appeal> appeals = new ConcurrentHashMap<>();
    private final Map<String, List<Appeal>> matchAppeals = new ConcurrentHashMap<>();
    private final Timer expiryTimer = new Timer("appeal-expiry", true);

    public AppealManager(int appealWindowMinutes) {
        this.appealWindowMinutes = appealWindowMinutes;
        scheduleExpiryCheck();
    }

    public boolean submitAppeal(String matchId, String appellantId, String reason) {
        List<Appeal> existing = matchAppeals.getOrDefault(matchId, Collections.emptyList());
        boolean alreadyAppealed = existing.stream()
                .anyMatch(a -> a.getAppellantId().equals(appellantId) && a.getStatus() == AppealStatus.PENDING);
        if (alreadyAppealed) return false;

        Appeal appeal = new Appeal(matchId, appellantId, reason, appealWindowMinutes);
        appeals.put(appeal.getId(), appeal);
        matchAppeals.computeIfAbsent(matchId, k -> new ArrayList<>()).add(appeal);

        scheduleAppealExpiry(appeal);
        return true;
    }

    public boolean reviewAppeal(String appealId, String reviewerId, boolean approved, String comment) {
        Appeal appeal = appeals.get(appealId);
        if (appeal == null || appeal.getStatus() != AppealStatus.PENDING) return false;

        if (appeal.isExpired()) {
            appeal.setStatus(AppealStatus.EXPIRED);
            return false;
        }

        appeal.setReviewerId(reviewerId);
        appeal.setReviewComment(comment);
        appeal.setReviewTime(System.currentTimeMillis());
        appeal.setStatus(approved ? AppealStatus.APPROVED : AppealStatus.REJECTED);

        return true;
    }

    public Appeal getAppeal(String appealId) {
        Appeal appeal = appeals.get(appealId);
        if (appeal != null && appeal.isExpired() && appeal.getStatus() == AppealStatus.PENDING) {
            appeal.setStatus(AppealStatus.EXPIRED);
        }
        return appeal;
    }

    public List<Appeal> getAppealsForMatch(String matchId) {
        return matchAppeals.getOrDefault(matchId, Collections.emptyList());
    }

    public List<Appeal> getPendingAppeals() {
        return appeals.values().stream()
                .filter(a -> a.getStatus() == AppealStatus.PENDING)
                .collect(Collectors.toList());
    }

    public List<Appeal> getAllAppeals() {
        return new ArrayList<>(appeals.values());
    }

    private void scheduleAppealExpiry(Appeal appeal) {
        long delay = (long) appealWindowMinutes * 60 * 1000;
        expiryTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                if (appeal.getStatus() == AppealStatus.PENDING && appeal.isExpired()) {
                    appeal.setStatus(AppealStatus.EXPIRED);
                }
            }
        }, delay);
    }

    private void scheduleExpiryCheck() {
        expiryTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                for (Appeal appeal : appeals.values()) {
                    if (appeal.getStatus() == AppealStatus.PENDING && appeal.isExpired()) {
                        appeal.setStatus(AppealStatus.EXPIRED);
                    }
                }
            }
        }, 60000, 60000);
    }

    public void shutdown() {
        expiryTimer.cancel();
    }
}
