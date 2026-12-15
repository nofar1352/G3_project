package server.control;

import common.entity.*;
import java.util.*;

/** Strategy: how to choose resources for a task. A new criterion is a new subclass. */
public abstract class AllocationStrategy {

    public abstract List<Integer> selectResources(Task task, List<Resource> candidates);
}
