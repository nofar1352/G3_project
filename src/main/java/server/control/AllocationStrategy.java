package server.control;

import common.entity.*;
import java.sql.*;
import java.time.*;
import java.util.*;

public abstract class AllocationStrategy {
    public abstract List<Integer> selectResources(Task task, List<Resource> candidates);
}
