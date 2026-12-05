import com.transport.gestiontransport.config.SecurityConfig;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.io.Console;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.Arrays;
import java.util.Base64;

/** Outil interactif local ; aucune valeur sensible n'est affichée. */
public class DemoPasswordReset {
    public static void main(String[] args) throws Exception {
        Console console = System.console();
        var options = java.util.Set.of(args);
        if (!java.util.Set.of("--stdin", "--include-penalise", "--voyageurs-only").containsAll(options))
            throw new IllegalArgumentException("Option inconnue.");
        boolean stdin = options.contains("--stdin");
        if (!stdin && console == null) throw new IllegalStateException("Exécutez cet outil dans un terminal interactif.");
        var input = stdin ? new BufferedReader(new InputStreamReader(System.in, StandardCharsets.US_ASCII)) : null;
        boolean includePenalise = options.contains("--include-penalise");
        String[] ids = includePenalise
                ? new String[]{"G1001", "S10001", "L10001", "F10002", "admin@transport.com", "admin.lyon@transport.com"}
                : new String[]{"G1001", "S10001", "L10001", "admin@transport.com", "admin.lyon@transport.com"};
        String[] types = includePenalise
                ? new String[]{"GLOBAL", "AGENCE", "LIBRE", "LIBRE", "GLOBAL", "AGENCE"}
                : new String[]{"GLOBAL", "AGENCE", "LIBRE", "GLOBAL", "AGENCE"};
        if (options.contains("--voyageurs-only")) {
            ids = Arrays.copyOf(ids, ids.length - 2);
            types = Arrays.copyOf(types, types.length - 2);
        }
        char[] dbChars = null;
        String dbPassword = System.getenv("DB_PASSWORD");
        if (dbPassword == null) {
            if (stdin) throw new IllegalStateException("Configuration PostgreSQL indisponible.");
            dbChars = console.readPassword("Mot de passe PostgreSQL du rôle transport : ");
            if (dbChars == null) throw new IllegalStateException("Saisie annulée.");
            dbPassword = new String(dbChars);
            Arrays.fill(dbChars, '\0');
        }
        try (Connection db = DriverManager.getConnection("jdbc:postgresql://127.0.0.1:5440/transportService", "transport", dbPassword)) {
            db.setAutoCommit(false);
            try {
                try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery("SELECT current_database(), current_user, current_setting('port'), current_setting('log_statement'), current_setting('log_min_duration_statement'), current_setting('log_parameter_max_length_on_error')")) {
                    if (!rs.next() || !"transportService".equals(rs.getString(1)) || !"transport".equals(rs.getString(2)) || !"5432".equals(rs.getString(3)) || !"none".equals(rs.getString(4)) || !"-1".equals(rs.getString(5)) || !"0".equals(rs.getString(6)))
                        throw new IllegalStateException("Base ou journalisation PostgreSQL non conforme ; aucune modification.");
                }
                PasswordEncoder encoder = new SecurityConfig(null).passwordEncoder();
                for (int i = 0; i < ids.length; i++) {
                    boolean voyageur = !ids[i].contains("@");
                    String table = voyageur ? "voyageurs" : "administrateurs";
                    String key = voyageur ? "matricule" : "email";
                    String category = voyageur ? "type_voyageur" : "type_administrateur";
                    try (PreparedStatement ps = db.prepareStatement("SELECT " + category + " FROM " + table + " WHERE " + key + " = ? FOR UPDATE")) {
                        ps.setString(1, ids[i]);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next() || !types[i].equals(rs.getString(1)) || rs.next()) throw new IllegalStateException("Compte ou catégorie incorrect : " + ids[i]);
                        }
                    }
                }
                int updated = 0;
                for (int i = 0; i < ids.length; i++) {
                    char[] first = stdin ? readPassword(input) : console.readPassword("Nouveau mot de passe pour %s : ", ids[i]);
                    char[] second = null;
                    try {
                        second = stdin ? readPassword(input) : console.readPassword("Confirmation pour %s : ", ids[i]);
                        if (first == null || second == null) throw new IllegalStateException("Saisie annulée.");
                        if (!Arrays.equals(first, second) || first.length < 10 || new String(first).getBytes(StandardCharsets.UTF_8).length > 72)
                            throw new IllegalArgumentException("Confirmation incorrecte ou longueur hors limites (10 caractères minimum, 72 octets maximum).");
                        String hash = encoder.encode(new String(first));
                        boolean voyageur = !ids[i].contains("@");
                        String table = voyageur ? "voyageurs" : "administrateurs";
                        String key = voyageur ? "matricule" : "email";
                        try (PreparedStatement ps = db.prepareStatement("UPDATE " + table + " SET password_hash = ? WHERE " + key + " = ?")) {
                            ps.setString(1, hash); ps.setString(2, ids[i]);
                            int count = ps.executeUpdate();
                            if (count != 1) throw new IllegalStateException("Nombre de lignes inattendu.");
                            updated += count;
                        }
                    } finally {
                        if (first != null) Arrays.fill(first, '\0');
                        if (second != null) Arrays.fill(second, '\0');
                    }
                }
                if (updated != ids.length) throw new IllegalStateException("Nombre total de lignes inattendu.");
                db.commit();
                System.out.println("Réinitialisation validée : " + updated + " comptes mis à jour.");
            } catch (Exception e) { db.rollback(); throw e; }
        }
    }

    private static char[] readPassword(BufferedReader input) throws java.io.IOException {
        String encoded = input.readLine();
        if (encoded == null) throw new IllegalStateException("Saisie interrompue.");
        byte[] bytes = Base64.getDecoder().decode(encoded);
        try {
            return new String(bytes, StandardCharsets.UTF_8).toCharArray();
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }
}
