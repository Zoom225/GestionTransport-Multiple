import com.transport.gestiontransport.config.SecurityConfig;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.io.Console;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.Arrays;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;

/** Vérification interactive en lecture seule, sans affichage des secrets ou jetons. */
public class VerifyLogin {
    public static void main(String[] args) throws Exception {
        boolean stdin = args.length == 2 && "--stdin".equals(args[1]);
        Console console = System.console();
        if (!stdin && console == null) throw new IllegalStateException("Terminal interactif requis.");
        if (!stdin && args.length > 1) throw new IllegalArgumentException("Un seul identifiant est attendu.");
        String id = args.length > 0 ? args[0] : console.readLine("Matricule voyageur ou e-mail administrateur : ").trim();
        System.out.println("Compte : " + id);
        boolean admin = id.equals("admin@transport.com") || id.equals("admin.lyon@transport.com");
        if (!admin && !Arrays.asList("G1001", "S10001", "L10001", "F10002").contains(id)) throw new IllegalArgumentException("Compte hors périmètre.");
        char[] dbChars = null;
        String dbPassword = System.getenv("DB_PASSWORD");
        if (dbPassword == null) {
            if (stdin) throw new IllegalStateException("Configuration PostgreSQL indisponible.");
            dbChars = console.readPassword("Mot de passe PostgreSQL du rôle transport : ");
            if (dbChars == null) throw new IllegalStateException("Saisie annulée.");
            dbPassword = new String(dbChars); Arrays.fill(dbChars, '\0');
        }
        char[] password = stdin ? readPassword() : console.readPassword("Mot de passe du compte à vérifier : ");
        if (password == null) throw new IllegalStateException("Saisie annulée.");
        boolean verified;
        try (Connection db = DriverManager.getConnection("jdbc:postgresql://127.0.0.1:5440/transportService", "transport", dbPassword)) {
            db.setReadOnly(true);
            String table = admin ? "administrateurs" : "voyageurs";
            String field = admin ? "email" : "matricule";
            try (PreparedStatement ps = db.prepareStatement("SELECT password_hash FROM " + table + " WHERE " + field + " = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalStateException("Compte introuvable.");
                    String hash = rs.getString(1);
                    PasswordEncoder encoder = new SecurityConfig(null).passwordEncoder();
                    verified = hash != null && encoder.matches(new String(password), hash);
                    System.out.println("Correspondance BCrypt : " + (verified ? "oui" : "non"));
                }
            }
            ObjectMapper mapper = new ObjectMapper();
            String body = mapper.writeValueAsString(Map.of(admin ? "email" : "matricule", id, "password", new String(password)));
            String path = admin ? "/api/auth/login" : "/api/voyageurs/login";
            HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(java.time.Duration.ofSeconds(5)).build();
            for (int port : new int[]{8080, 4200}) {
                String origin = (port == 4200 ? "http://[::1]:" : "http://127.0.0.1:") + port;
                HttpResponse<String> response;
                try {
                    response = post(client, origin + path, body);
                } catch (ConnectException e) {
                    origin = (port == 4200 ? "http://127.0.0.1:" : "http://[::1]:") + port;
                    response = post(client, origin + path, body);
                }
                String wrongBody = mapper.writeValueAsString(Map.of(admin ? "email" : "matricule", id, "password", java.util.UUID.randomUUID().toString()));
                int rejected = post(client, origin + path, wrongBody).statusCode();
                var payload = response.statusCode() == 200 ? mapper.readTree(response.body()) : mapper.createObjectNode();
                String token = payload.path("token").asText("");
                boolean jwtPresent = !token.isBlank();
                System.out.println("Port " + port + " : connexion HTTP " + response.statusCode()
                        + ", mot de passe incorrect HTTP " + rejected + ", JWT présent : " + jwtPresent);
                verified &= response.statusCode() == 200 && rejected == 401 && jwtPresent;
                if (jwtPresent) {
                    int allowed = get(client, origin + (admin ? "/api/voyageurs" : "/api/voyageurs/me"), token);
                    int forbidden = get(client, origin + (admin ? "/api/voyageurs/me" : "/api/voyageurs"), token);
                    String category = payload.path(admin ? "role" : "typeVoyageur").asText("");
                    String expectedCategory = switch (id) {
                        case "G1001", "admin@transport.com" -> "GLOBAL";
                        case "S10001", "admin.lyon@transport.com" -> "AGENCE";
                        default -> "LIBRE";
                    };
                    boolean expectedRole = expectedCategory.equals(category);
                    System.out.println("Port " + port + " : catégorie attendue confirmée : " + expectedRole
                            + ", route autorisée HTTP " + allowed + ", route interdite HTTP " + forbidden);
                    verified &= allowed == 200 && forbidden == 403 && expectedRole;
                }
            }
            if (!verified) throw new IllegalStateException("Compte non validé.");
        } finally { Arrays.fill(password, '\0'); }
    }

    private static char[] readPassword() throws java.io.IOException {
        var reader = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, StandardCharsets.US_ASCII));
        String encoded = reader.readLine();
        if (encoded == null) throw new IllegalStateException("Saisie interrompue.");
        byte[] bytes = java.util.Base64.getDecoder().decode(encoded);
        try {
            return new String(bytes, StandardCharsets.UTF_8).toCharArray();
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }

    private static HttpResponse<String> post(HttpClient client, String url, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static int get(HttpClient client, String url, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
