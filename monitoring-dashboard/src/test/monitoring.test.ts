import { describe, expect, it } from "vitest";
import { displayStatus, formatPercent, metricState } from "../monitoring";

describe("monitoring presentation utilities", () => {
  it("maps backend and metric states to consistent display states", () => {
    expect(displayStatus("DOWN")).toBe("Offline");
    expect(displayStatus("UP", { serverId: "1", cpuUsage: 85, memoryUsage: 20, diskUsage: 30, recordedAt: "", receivedAt: "" })).toBe("Warning");
  });

  it("classifies centralized warning and critical thresholds", () => {
    expect(metricState(79.9)).toBe("Healthy");
    expect(metricState(80)).toBe("Warning");
    expect(metricState(90)).toBe("Critical");
  });

  it("renders missing metric values as an em dash", () => {
    expect(formatPercent(undefined)).toBe("—");
    expect(formatPercent(0)).toBe("0.0%");
  });
});
