package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Revocation;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Trace;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des clients de l'API d'échange externe (ADR-0096, Liquibase 137) : l'enregistrement et sa
 * révocation, en ajout seul, que la base garantit.
 *
 * <p>Deux lectures traversent les établissements, chacune sous un contournement nommé (ADR-0090) : la recherche par
 * identifiant de client, qui fait connaître l'établissement d'un jeton ({@code authentification}), et la
 * vérification d'unicité, qui ne rend qu'un booléen ({@code verification-d-unicite}).
 */
@Repository
public class DepotClientsExternesJdbc implements DepotClientsExternes {

    private static final String LIRE = """
            select c.identifiant, c.etablissement, c.identifiant_de_client, c.compte, c.scopes, c.liaison_au_certificat,
                   c.enregistre_par, c.enregistre_le, r.revoque_par, r.revoque_le, r.motif
            from client_externe c left join revocation_client_externe r on r.client_id = c.identifiant
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final CloisonnementDeLaBase cloisonnement;
    private final DialecteSql dialecte;

    public DepotClientsExternesJdbc(NamedParameterJdbcTemplate jdbc, CloisonnementDeLaBase cloisonnement,
            DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.cloisonnement = cloisonnement;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClientExterne> deLEtablissement(ContexteAutorisation contexte) {
        return jdbc.query(LIRE + "where c.etablissement = :etablissement order by c.enregistre_le desc, c.rang desc",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()), this::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ClientExterne> client(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(LIRE + "where c.etablissement = :etablissement and c.identifiant = :identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("identifiant", identifiant), this::versDomaine).stream().findFirst();
    }

    @Override
    public Optional<ClientExterne> parIdentifiantDeClient(IdentifiantDeClient client) {
        return cloisonnement.contourner(MotifDeContournement.AUTHENTIFICATION, () -> jdbc.query(
                LIRE + "where c.identifiant_de_client = :client",
                new MapSqlParameterSource("client", client.valeur()), this::versDomaine).stream().findFirst());
    }

    @Override
    public boolean identifiantPris(IdentifiantDeClient client) {
        return cloisonnement.contourner(MotifDeContournement.VERIFICATION_D_UNICITE, () -> Boolean.TRUE.equals(
                jdbc.queryForObject("select exists (select 1 from client_externe where identifiant_de_client = :client)",
                        new MapSqlParameterSource("client", client.valeur()), Boolean.class)));
    }

    @Override
    @Transactional
    public void enregistrer(ClientExterne client) {
        jdbc.update("""
                        insert into client_externe (identifiant, etablissement, identifiant_de_client, compte, scopes,
                            liaison_au_certificat, enregistre_par, enregistre_le)
                        values (:identifiant, :etablissement, :client, :compte, :scopes, :liaison, :par, :le)""",
                new MapSqlParameterSource("identifiant", client.identifiant())
                        .addValue("etablissement", client.etablissement().code())
                        .addValue("client", client.client().valeur())
                        .addValue("compte", client.compte())
                        .addValue("scopes", client.scopes().stream().sorted().map(ScopeDEchange::code)
                                .collect(Collectors.joining(" ")))
                        .addValue("liaison", client.liaisonAuCertificat())
                        .addValue("par", client.enregistrement().par())
                        .addValue("le", horodatage(client.enregistrement().le())));
    }

    @Override
    @Transactional
    public boolean revoquer(ClientExterne revoque) {
        Revocation revocation = revoque.revocation().orElseThrow();
        return jdbc.update("""
                        insert into revocation_client_externe (client_id, etablissement, revoque_par, revoque_le, motif)
                        select :client, :etablissement, :par, :le, :motif
                        where not exists (select 1 from revocation_client_externe where client_id = :client)""",
                new MapSqlParameterSource("client", revoque.identifiant())
                        .addValue("etablissement", revoque.etablissement().code())
                        .addValue("par", revocation.trace().par())
                        .addValue("le", horodatage(revocation.trace().le()))
                        .addValue("motif", revocation.motif())) == 1;
    }

    private ClientExterne versDomaine(ResultSet ligne, int rang) throws SQLException {
        Optional<Revocation> revocation = ligne.getString("revoque_par") == null ? Optional.empty()
                : Optional.of(new Revocation(new Trace(ligne.getString("revoque_par"), instant(ligne, "revoque_le")),
                        ligne.getString("motif")));
        return new ClientExterne(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantDeClient(ligne.getString("identifiant_de_client")), ligne.getString("compte"),
                Arrays.stream(ligne.getString("scopes").split(" ")).map(ScopeDEchange::deCode)
                        .flatMap(Optional::stream).collect(Collectors.toSet()),
                ligne.getBoolean("liaison_au_certificat"),
                new Trace(ligne.getString("enregistre_par"), instant(ligne, "enregistre_le")), revocation);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime horodatage(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
