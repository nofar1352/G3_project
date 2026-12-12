package common.entity;
import java.io.Serializable;
public record UtilizationReport(long totalResources, long reservedResources) implements Serializable {
    public double utilizationPercent() { return totalResources == 0 ? 0 : 100.0 * reservedResources / totalResources; }
}
