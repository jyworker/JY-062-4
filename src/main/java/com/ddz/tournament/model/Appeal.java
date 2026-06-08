package com.ddz.tournament.model;

public class Appeal {
    private String id;
    private String matchId;
    private String appellantId;
    private String reason;
    private AppealStatus status = AppealStatus.PENDING;
    private long submitTime;
    private long deadlineTime;
    private String reviewerId;
    private String reviewComment;
    private long reviewTime;

    public Appeal() {}

    public Appeal(String matchId, String appellantId, String reason, int appealWindowMinutes) {
        this.id = "APL-" + System.currentTimeMillis();
        this.matchId = matchId;
        this.appellantId = appellantId;
        this.reason = reason;
        this.submitTime = System.currentTimeMillis();
        this.deadlineTime = submitTime + (long) appealWindowMinutes * 60 * 1000;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public String getAppellantId() { return appellantId; }
    public void setAppellantId(String appellantId) { this.appellantId = appellantId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public AppealStatus getStatus() { return status; }
    public void setStatus(AppealStatus status) { this.status = status; }
    public long getSubmitTime() { return submitTime; }
    public void setSubmitTime(long submitTime) { this.submitTime = submitTime; }
    public long getDeadlineTime() { return deadlineTime; }
    public void setDeadlineTime(long deadlineTime) { this.deadlineTime = deadlineTime; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public long getReviewTime() { return reviewTime; }
    public void setReviewTime(long reviewTime) { this.reviewTime = reviewTime; }

    public boolean isExpired() {
        return status == AppealStatus.PENDING && System.currentTimeMillis() > deadlineTime;
    }
}
