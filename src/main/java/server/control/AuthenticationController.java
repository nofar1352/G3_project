package server.control;

import server.dao.UserAccountDao;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.HexFormat;

/** Checks a username and a password. The database keeps only the hash of the password. */
public class AuthenticationController {

    private final UserAccountDao accounts;

    public AuthenticationController(UserAccountDao accounts) {
        this.accounts = accounts;
    }

    public boolean authenticate(String username, String password) throws SQLException {
        return sha256(password).equalsIgnoreCase(accounts.findPasswordHash(username));
    }

    private static String sha256(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
