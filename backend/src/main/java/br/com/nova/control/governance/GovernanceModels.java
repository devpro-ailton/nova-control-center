package br.com.nova.control.governance;

import java.util.List;

public final class GovernanceModels {
    private GovernanceModels(){}
    public record Thresholds(int cpu,int memory,int disk,int gpuTemp,int vram,int dailyBeta,int monthlyTokens){
        public static Thresholds defaults(){return new Thresholds(90,90,85,80,90,80,80);}
        public boolean valid(){return pct(cpu)&&pct(memory)&&pct(disk)&&gpuTemp>=30&&gpuTemp<=100&&pct(vram)&&pct(dailyBeta)&&pct(monthlyTokens);}
        private static boolean pct(int v){return v>=1&&v<=100;}
    }
    public record Settings(Thresholds thresholds,long revision,long updatedAt,String updatedBy){}
    public record Observation(String code,String level,String message,boolean triggered,long observedAt){}
    public record Incident(long id,String code,String level,String message,long openedAt,long lastSeenAt,
                           Long acknowledgedAt,String acknowledgedBy,Long resolvedAt,String state){}
    public record Review(String reference,String displayName,String planCode,long betaAcceptedToday,Integer dailyLimit,
                         String observedTokens,Long monthlyLimit,List<String> reasons){}
    public record PlanReview(String code,long clients,long betaAcceptedToday,String observedTokens,long clientsWithTokenEvidence,long flagged){}
    public record Choice(String reference,String label){}
    public record Consumption(String sourceState,String collectedAt,String localDay,String monthStart,
                              long totalClients,int sampledClients,int flaggedCount,List<Review> flagged,
                              List<PlanReview> plans,List<Choice> clientChoices,List<Choice> planChoices){}
    public record Followup(long id,String subjectType,String reference,String planCode,String snapshotAt,
                           String note,String actor,long createdAt){}
    public record Overview(Settings settings,String evaluatorState,Long lastEvaluationAt,String hardwareState,
                           Consumption consumption,long openCount,long acknowledgedCount,List<Incident> incidents,List<Followup> followups){}
}
