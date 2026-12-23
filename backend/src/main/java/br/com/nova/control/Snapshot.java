package br.com.nova.control;
import java.util.List;

public record Snapshot(int schemaVersion, String collectedAt, String mode, Host host,
                       Gpu gpu, Docker docker, Ollama ollama) {
    public record Host(Double cpuPercent, Integer logicalCpus, Long memoryTotalBytes, Long memoryUsedBytes,
                       Long diskTotalBytes, Long diskUsedBytes, Long uptimeSeconds, Double load1) {}
    public record Gpu(boolean available, List<Device> devices) {}
    public record Device(String index, String name, Double utilizationPercent,
                         Double memoryUsedMiB, Double memoryTotalMiB, Double temperatureC) {}
    public record Docker(boolean available, List<Service> services) {}
    public record Service(String name, boolean expected, String status, String health,
                          Double cpuPercent, Double memoryPercent) {}
    public record Ollama(boolean available, Integer installedCount, Integer loadedCount,
                         List<String> loadedModels) {}
}
