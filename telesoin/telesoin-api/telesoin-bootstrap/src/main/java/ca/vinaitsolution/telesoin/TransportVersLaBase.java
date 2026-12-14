package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Ce que la garde du transport vérifie, dans la langue du SGBD servi (Devis 16.9, ADR-0116; US-609-g, ADR-0230) :
 * l'adresse JDBC exige un certificat vérifié, nom d'hôte compris, et la connexion ouverte est chiffrée en TLS 1.2 ou
 * plus. Choisi par la configuration ({@code telesoin.persistance.sgbd}), comme le dialecte.
 */
public enum TransportVersLaBase {

    /**
     * {@code sslmode=verify-full}; protocole lu dans {@code pg_stat_ssl}. La connexion porte le rôle applicatif
     * (ADR-0090), qui ne voit pas la ligne de {@code pg_stat_ssl} de la session ouverte par le compte d'exécution
     * (ADR-0114) : la lecture se fait sous le compte de connexion, le temps d'une transaction annulée
     * ({@code set local role none}), et la connexion retrouve son rôle aussitôt.
     */
    POSTGRESQL("« sslmode=verify-full » et « sslrootcert »") {
        @Override
        boolean verifieLeNom(String adresse) {
            return adresse.toLowerCase(Locale.ROOT).matches(".*[?&]sslmode=verify-full(&.*)?");
        }

        @Override
        Optional<String> protocole(Connection connexion) throws SQLException {
            boolean validationAutomatique = connexion.getAutoCommit();
            connexion.setAutoCommit(false);
            try (Statement instruction = connexion.createStatement()) {
                instruction.execute("set local role none");
                try (ResultSet resultat = instruction.executeQuery(
                        "select ssl, version from pg_stat_ssl where pid = pg_backend_pid()")) {
                    return resultat.next() && resultat.getBoolean(1)
                            ? Optional.ofNullable(resultat.getString(2)).filter(PROTOCOLES_ADMIS::contains)
                            : Optional.empty();
                }
            } finally {
                connexion.rollback();
                connexion.setAutoCommit(validationAutomatique);
            }
        }
    },

    /**
     * {@code encrypt=true} (ou {@code strict}), sans {@code trustServerCertificate=true} : le pilote vérifie alors le
     * certificat contre l'autorité et le nom d'hôte. Le chiffrement effectif se lit dans les réglages que le pilote a
     * appliqués à la connexion ouverte ({@code DatabaseMetaData.getURL()}, {@code encrypt=True}) : avec ce réglage,
     * {@code mssql-jdbc} refuse d'ouvrir une connexion que le serveur ne chiffrerait pas. Aucune lecture côté serveur
     * n'est possible sans droit serveur : {@code sys.dm_exec_connections} exige {@code VIEW SERVER STATE}, et
     * {@code CONNECTIONPROPERTY('encrypt_option')} rend nul sur SQL Server 2022 (ADR-0230). La version de TLS est celle
     * que négocie le pilote : la machine virtuelle Java n'en offre pas d'antérieure à 1.2 (sécurité de la JVM), et
     * l'adresse ne peut en demander une ({@code sslProtocol} refusé).
     */
    SQL_SERVER("« encrypt=true » sans « trustServerCertificate=true »") {
        private static final Pattern CHIFFREE = Pattern.compile(".*;encrypt=(true|strict|mandatory)(;.*)?");
        private static final Pattern SANS_VERIFICATION = Pattern.compile(".*;(trustservercertificate=true|"
                + "sslprotocol=tlsv1(\\.1)?)(;.*)?");

        @Override
        boolean verifieLeNom(String adresse) {
            String texte = adresse.toLowerCase(Locale.ROOT);
            return CHIFFREE.matcher(texte).matches() && !SANS_VERIFICATION.matcher(texte).matches();
        }

        @Override
        Optional<String> protocole(Connection connexion) throws SQLException {
            String reglages = connexion.getMetaData().getURL();
            return reglages != null && CHIFFREE.matcher(reglages.toLowerCase(Locale.ROOT)).matches()
                    ? Optional.of(TLS_DU_PILOTE) : Optional.empty();
        }
    },

    /**
     * Protocole {@code tcps} dans l'adresse ({@code @tcps://} ou {@code (protocol=tcps)}), sans
     * {@code ssl_server_dn_match=false} : le pilote {@code ojdbc11} 23 vérifie par défaut le nom du serveur contre son
     * certificat en {@code tcps}, et seul ce réglage le désactive (US-609-i-1, ADR-0260). Le chiffrement effectif se lit
     * côté serveur, sans droit particulier, par {@code sys_context('USERENV', 'NETWORK_PROTOCOL')}, qui vaut
     * {@code tcps} pour une session chiffrée. La version de TLS est celle que négocie le pilote, comme sur SQL Server.
     */
    ORACLE("le protocole « tcps » sans « ssl_server_dn_match=false »") {
        private static final Pattern CHIFFREE = Pattern.compile(".*(@tcps://|\\(protocol\\s*=\\s*tcps\\)).*");
        private static final Pattern SANS_VERIFICATION = Pattern.compile(".*ssl_server_dn_match\\s*=\\s*(false|no|off).*");

        @Override
        boolean verifieLeNom(String adresse) {
            String texte = adresse.toLowerCase(Locale.ROOT);
            return CHIFFREE.matcher(texte).matches() && !SANS_VERIFICATION.matcher(texte).matches();
        }

        @Override
        Optional<String> protocole(Connection connexion) throws SQLException {
            try (Statement instruction = connexion.createStatement();
                    ResultSet resultat = instruction.executeQuery(
                            "select sys_context('USERENV', 'NETWORK_PROTOCOL') from dual")) {
                return resultat.next() && "tcps".equalsIgnoreCase(resultat.getString(1))
                        ? Optional.of(TLS_DU_PILOTE) : Optional.empty();
            }
        }
    };

    static final List<String> PROTOCOLES_ADMIS = List.of("TLSv1.2", "TLSv1.3");
    static final String TLS_DU_PILOTE = "TLS 1.2 ou plus, négocié par le pilote";

    private final String consigne;

    TransportVersLaBase(String consigne) {
        this.consigne = consigne;
    }

    /** Ce qu'il faut ajouter à l'adresse JDBC refusée, pour le message de refus. */
    String consigne() {
        return consigne;
    }

    /** Vrai si cette adresse JDBC exige un certificat vérifié contre l'autorité, nom d'hôte compris. */
    abstract boolean verifieLeNom(String adresse);

    /** Le protocole admis de cette connexion; vide si elle est en clair, ou d'un protocole antérieur à TLS 1.2. */
    abstract Optional<String> protocole(Connection connexion) throws SQLException;

    /** Le transport du SGBD servi : même nom que sa constante de {@link Sgbd}. */
    public static TransportVersLaBase pour(Sgbd sgbd) {
        return valueOf(sgbd.name());
    }
}
