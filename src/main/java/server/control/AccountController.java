package server.control;

import common.entity.UserRole;
import common.protocol.Messages;
import server.dao.AuditLogDao;
import server.dao.TaskDao;
import server.dao.UserAccountDao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;

/** User accounts and permissions: System Administrator only. */
public class AccountController {

    private final UserAccountDao dao;
    private final TaskDao transactions;
    private final AuditController auditController;

    public AccountController(Connection connection) {
        this.dao = new UserAccountDao(connection);
        this.transactions = new TaskDao(connection);
        this.auditController = new AuditController(new AuditLogDao(connection), user -> false);
    }

    private void authorize(UserRole role) {
        if (role != UserRole.Administrator) {
            throw new SecurityException("Administrator required");
        }
    }

    public ArrayList<Messages.AccountSummary> listAccounts(UserRole role) throws SQLException {
        authorize(role);
        return dao.findAll();
    }

    /** Creates an account (id is null) or updates an existing one. Returns the account id. */
    public int saveAccount(UserRole role, int administratorId, Messages.AccountRequest account) {
        authorize(role);
        validate(administratorId, account);
        boolean create = account.id() == null;
        String passwordHash = isBlank(account.password())
                ? null : AuthenticationController.sha256(account.password());

        Connection tx = transactions.begin();
        try {
            int id = create ? dao.nextId() : account.id();
            String username = account.username().trim();
            if (create) {
                if (dao.findByUsername(username) != null) {
                    throw new IllegalArgumentException("The username is taken");
                }
                dao.insert(id, username, passwordHash, account.role().name());
            }
            if (!dao.updateDetails(id, username, passwordHash, account.role(), account.crewMemberId())) {
                throw new IllegalArgumentException("Account " + id + " not found");
            }
            auditController.record(tx, administratorId,
                    create ? AuditController.CREATE : AuditController.UPDATE_ACCOUNT,
                    AuditController.ACCOUNT, id);
            transactions.commit(tx);
            return id;
        } catch (RuntimeException e) {
            transactions.rollback(tx);
            throw e;
        }
    }

    private static void validate(int administratorId, Messages.AccountRequest account) {
        if (isBlank(account.username()) || account.role() == null) {
            throw new IllegalArgumentException("Username and role are required");
        }
        if (account.id() == null && isBlank(account.password())) {
            throw new IllegalArgumentException("A new account needs a password");
        }
        boolean fieldRole = account.role() == UserRole.FieldCommander
                || account.role() == UserRole.FieldCrewMember;
        if (fieldRole != (account.crewMemberId() != null)) {
            throw new IllegalArgumentException(fieldRole
                    ? "This role must be linked to a crew member ID"
                    : "Only a Field Commander or Field Crew Member is linked to a crew member");
        }
        // Otherwise the system could be left without an administrator.
        if (account.id() != null && account.id() == administratorId
                && account.role() != UserRole.Administrator) {
            throw new IllegalArgumentException("You cannot remove your own Administrator role");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
