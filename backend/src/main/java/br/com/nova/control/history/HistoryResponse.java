package br.com.nova.control.history;

import java.util.List;

public record HistoryResponse(String period, long from, long to, long bucketSeconds,
    int retentionDays, long sampleCount, Long latestTimestamp, List<HostPoint> host,
    List<GpuSeries> gpus, Observations observations, List<ServiceAvailability> services, List<AlertEpisode> alerts) {
    public record HostPoint(long timestamp, Double cpuPercent, Double memoryPercent, Double diskPercent, int samples) {}
    public record GpuPoint(long timestamp, Double utilizationPercent, Double vramPercent, Double temperatureC, int samples) {}
    public record GpuSeries(String key, String index, String name, List<GpuPoint> points) {}
    public record Observations(long dockerResponded, long ollamaResponded, long samples) {}
    public record ServiceAvailability(String name, boolean expected, long samples, long known, long running, long unknown,
                                      long unhealthy, Double runningPercent) {}
    public record AlertEpisode(long id, String code, String level, String message, long firstSeen,
                               long lastSeen, Long resolvedAt) {}
    public record Status(String state,long samples,Long latestTimestamp,int retentionDays) {}
}
