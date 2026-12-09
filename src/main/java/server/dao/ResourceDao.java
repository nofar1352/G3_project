package server.dao;
import common.entity.*;
import java.sql.*;
import java.util.*;
public class ResourceDao {
    private final Connection connection;
    public ResourceDao(Connection connection){this.connection=Objects.requireNonNull(connection);}
    private static final String SELECT="SELECT r.*, e.equipmentType,e.engineHours,c.fullName,c.crewRole,c.availability FROM resources r LEFT JOIN equipment e ON e.id=r.id LEFT JOIN crew_members c ON c.id=r.id";
    private Resource read(ResultSet r)throws SQLException{
        int id=r.getInt("id"),station=r.getInt("currentStationId"),version=r.getInt("version"); ResourceStatus status=ResourceStatus.valueOf(r.getString("status"));
        if(r.getString("equipmentType")!=null)return new Equipment(id,station,status,version,EquipmentType.valueOf(r.getString("equipmentType")),r.getDouble("engineHours"));
        if(r.getString("crewRole")!=null)return new CrewMember(id,station,status,version,r.getString("fullName"),CrewRole.valueOf(r.getString("crewRole")),ResourceStatus.valueOf(r.getString("availability")));
        throw new IllegalStateException("Resource subtype missing: "+id);
    }
    public List<Resource> lockResources(Connection tx,List<Integer> resourceIds){
        List<Resource> list=new ArrayList<>();
        try(PreparedStatement p=tx.prepareStatement(SELECT+" WHERE r.id=? FOR UPDATE")){
            for(int id:new TreeSet<>(resourceIds)){p.setInt(1,id);try(ResultSet r=p.executeQuery()){if(r.next())list.add(read(r));}}return list;
        }catch(SQLException e){throw new IllegalStateException(e);}
    }
    public void reserveAll(Connection tx,int taskId,List<Integer> resourceIds){
        List<Resource> locked=lockResources(tx,resourceIds);
        if(locked.size()!=resourceIds.size()||locked.stream().anyMatch(r->!r.isAvailable()))throw new IllegalStateException("Resource conflict");
        try(PreparedStatement p=tx.prepareStatement("UPDATE resources SET status='Reserved',version=version+1 WHERE id=? AND status='Available'"); PreparedStatement q=tx.prepareStatement("INSERT INTO task_resources(resourceId,taskId) VALUES (?,?)")){
            for(Resource r:locked){p.setInt(1,r.getId());if(p.executeUpdate()!=1)throw new IllegalStateException("Resource conflict");q.setInt(1,r.getId());q.setInt(2,taskId);q.executeUpdate();}
        }catch(SQLException e){throw new IllegalStateException(e);}
    }
    public void releaseAll(Connection tx,int taskId){
        try(PreparedStatement p=tx.prepareStatement("UPDATE resources r JOIN task_resources tr ON r.id=tr.resourceId SET r.status='Available',r.version=r.version+1 WHERE tr.taskId=? AND r.status='Reserved'");PreparedStatement q=tx.prepareStatement("DELETE FROM task_resources WHERE taskId=?")){p.setInt(1,taskId);p.executeUpdate();q.setInt(1,taskId);q.executeUpdate();}catch(SQLException e){throw new IllegalStateException(e);}
    }
    public List<Resource> findAvailable(){try(PreparedStatement p=connection.prepareStatement(SELECT+" WHERE r.status='Available' AND (c.id IS NULL OR c.availability='Available') ORDER BY r.id");ResultSet r=p.executeQuery()){List<Resource> list=new ArrayList<>();while(r.next())list.add(read(r));return list;}catch(SQLException e){throw new IllegalStateException(e);}}
}
