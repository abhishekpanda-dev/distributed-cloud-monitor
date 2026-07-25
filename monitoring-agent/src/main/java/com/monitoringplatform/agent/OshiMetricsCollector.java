package com.monitoringplatform.agent;

import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;

import java.util.List;

public final class OshiMetricsCollector implements MetricsCollector {
    private final OperatingSystem operatingSystem;
    private final CentralProcessor processor;
    private final GlobalMemory memory;
    private long[] previousCpuTicks;

    public OshiMetricsCollector() {
        SystemInfo systemInfo = new SystemInfo();
        this.operatingSystem = systemInfo.getOperatingSystem();
        this.processor = systemInfo.getHardware().getProcessor();
        this.memory = systemInfo.getHardware().getMemory();
        this.previousCpuTicks = processor.getSystemCpuLoadTicks();
    }

    @Override
    public synchronized SystemMetrics collect() {
        double cpuUsage = percentage(
                processor.getSystemCpuLoadBetweenTicks(previousCpuTicks));
        previousCpuTicks = processor.getSystemCpuLoadTicks();

        long totalMemory = memory.getTotal();
        double memoryUsage = totalMemory == 0
                ? 0
                : percentage((double) (totalMemory - memory.getAvailable()) / totalMemory);

        List<OSFileStore> fileStores = operatingSystem.getFileSystem().getFileStores();
        long totalDisk = fileStores.stream().mapToLong(OSFileStore::getTotalSpace).sum();
        long usableDisk = fileStores.stream().mapToLong(OSFileStore::getUsableSpace).sum();
        double diskUsage = totalDisk == 0
                ? 0
                : percentage((double) (totalDisk - usableDisk) / totalDisk);

        return new SystemMetrics(
                operatingSystem.toString(),
                cpuUsage,
                memoryUsage,
                diskUsage
        );
    }

    private static double percentage(double fraction) {
        return Math.clamp(fraction * 100.0, 0.0, 100.0);
    }
}
