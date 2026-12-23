package br.com.nova.control.clients;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

public record NovaSnapshot(int schemaVersion,String collectedAt,String localDay,String monthStart,
                           Summary summary,List<Client> users,List<Plan> plans,List<Group> channels,List<Group> models) {
    public record Summary(long userCount,long planCount,long activePlanCount,long monthRecords,long monthRequests,
                          long monthSuccessRecords,long todayRequests,long betaAcceptedToday,
                          BigInteger inputTokens,BigInteger outputTokens,long completeTokenRecords) {}
    public record Client(String reference,String displayName,String status,String subscriptionStatus,String planCode,
                         Boolean planActive,Integer dailyLimit,Long monthlyLimit,long todayRequests,long betaAcceptedToday,
                         long monthRequests,long monthRecords,BigInteger inputTokens,BigInteger outputTokens) {}
    public record Plan(String code,String name,Boolean active,BigDecimal price,String currency,Integer dailyLimit,
                       Long monthlyLimit,Long storageMb,List<Permission> permissions,long permissionCount) {}
    public record Permission(String code,Boolean allowed) {}
    public record Group(String label,long records) {}
}
