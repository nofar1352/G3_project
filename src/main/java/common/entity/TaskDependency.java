package common.entity;

public class TaskDependency {
    private int predecessorTaskId;
    private int successorTaskId;

    public TaskDependency(int predecessorTaskId, int successorTaskId) {
        if (predecessorTaskId == successorTaskId) {
            throw new IllegalArgumentException("Self dependency");
        }
        this.predecessorTaskId = predecessorTaskId;
        this.successorTaskId = successorTaskId;
    }

    public int getPredecessorTaskId() {
        return predecessorTaskId;
    }

    public void setPredecessorTaskId(int value) {
        if (value == successorTaskId) {
            throw new IllegalArgumentException("Self dependency");
        }
        this.predecessorTaskId = value;
    }

    public int getSuccessorTaskId() {
        return successorTaskId;
    }

    public void setSuccessorTaskId(int value) {
        if (value == predecessorTaskId) {
            throw new IllegalArgumentException("Self dependency");
        }
        this.successorTaskId = value;
    }
}
