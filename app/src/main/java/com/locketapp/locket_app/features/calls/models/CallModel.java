package com.locketapp.locket_app.features.calls.models;

import com.google.firebase.firestore.ServerTimestamp;
import java.util.Date;

public class CallModel {
    private String callId;
    private String chatId;
    private String callerUid;
    private String calleeUid;
    private String callerName;
    private boolean isVideo;
    private String status;
    private String offerSdp;
    private String answerSdp;
    
    @ServerTimestamp
    private Date createdAt;
    @ServerTimestamp
    private Date acceptedAt;
    @ServerTimestamp
    private Date endedAt;

    public CallModel() {}

    public String getCallId() { return callId; }
    public void setCallId(String callId) { this.callId = callId; }

    public String getChatId() { return chatId; }
    public void setChatId(String chatId) { this.chatId = chatId; }

    public String getCallerUid() { return callerUid; }
    public void setCallerUid(String callerUid) { this.callerUid = callerUid; }

    public String getCalleeUid() { return calleeUid; }
    public void setCalleeUid(String calleeUid) { this.calleeUid = calleeUid; }

    public String getCallerName() { return callerName; }
    public void setCallerName(String callerName) { this.callerName = callerName; }

    public boolean isVideo() { return isVideo; }
    public void setVideo(boolean video) { isVideo = video; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getOfferSdp() { return offerSdp; }
    public void setOfferSdp(String offerSdp) { this.offerSdp = offerSdp; }

    public String getAnswerSdp() { return answerSdp; }
    public void setAnswerSdp(String answerSdp) { this.answerSdp = answerSdp; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    public Date getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(Date acceptedAt) { this.acceptedAt = acceptedAt; }

    public Date getEndedAt() { return endedAt; }
    public void setEndedAt(Date endedAt) { this.endedAt = endedAt; }
}
