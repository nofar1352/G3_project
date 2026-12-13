package server.control;
import common.entity.UserRole;
import common.protocol.Messages;
import server.dao.UserAccountDao;
import java.sql.SQLException;
import java.util.ArrayList;
public class AccountController {
    private final UserAccountDao dao;
    public AccountController(UserAccountDao dao) { this.dao = dao; }
    private void authorize(UserRole role) { if (role != UserRole.Administrator) throw new SecurityException("Administrator required"); }
    public ArrayList<Messages.AccountSummary> listAccounts(UserRole role) throws SQLException { authorize(role); return dao.findAll(); }
}
