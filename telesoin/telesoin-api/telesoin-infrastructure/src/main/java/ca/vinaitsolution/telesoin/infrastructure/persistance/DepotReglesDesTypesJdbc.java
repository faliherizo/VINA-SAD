package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.PlageDAcces;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondFacteurExige;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les versions des règles par type de prestataire (critère 8.3; ADR-0141, Liquibase 191), en ajout seul. Les règles
 * d'une version sont figées en JSON trié : elles se relisent telles qu'elles ont été publiées.
 */
@Repository
public class DepotReglesDesTypesJdbc implements DepotReglesDesTypes {

    private static final String COLONNES = "select etablissement, type_valeur_id, version, regles, motif, signe_par, "
            + "signe_le from regles_type_partenaire ";

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;
    private final DialecteSql dialecte;

    public DepotReglesDesTypesJdbc(NamedParameterJdbcTemplate jdbc, ObjectMapper json, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Une plage telle que le JSON la fige. */
    record PlageFigee(List<String> jours, String debut, String fin) {
    }

    /**
     * Les règles telles que le JSON les fige : listes triées, limites nulles quand il n'y en a pas.
     *
     * <p>Les versions publiées avant US-624 portent {@code secondFacteurExige} (vrai ou faux) et aucun
     * {@code secondFacteur} : elles se relisent avec le facteur de la plateforme, puisque tout compte de partenaire en
     * exige un désormais (ADR-0234). Leur texte reste tel qu'il a été publié; la migration 350 a publié par-dessus
     * une version qui le dit pour chaque type qui n'en exigeait aucun.
     */
    @JsonIgnoreProperties("secondFacteurExige")
    record ReglesFigees(List<String> fonctions, List<String> renseignements, List<String> piecesVisibles,
                        List<String> piecesDeposables, Integer dureeMaximaleDuMandat, String secondFacteur,
                        List<PlageFigee> plages, Integer comptesMaximum, boolean approbationDesServicesDeclares) {
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VersionDesReglesDuType> enVigueur(ContexteAutorisation contexte, IdentifiantValeur type) {
        return versions(contexte, type).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDesReglesDuType> enVigueurDeLEtablissement(ContexteAutorisation contexte) {
        return jdbc.query(COLONNES + "r where etablissement = :etab and version = (select max(version) from "
                        + "regles_type_partenaire d where d.etablissement = r.etablissement "
                        + "and d.type_valeur_id = r.type_valeur_id) order by type_valeur_id",
                new MapSqlParameterSource("etab", contexte.etablissement().code()), (ligne, rang) -> lire(ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDesReglesDuType> versions(ContexteAutorisation contexte, IdentifiantValeur type) {
        return jdbc.query(COLONNES + "where etablissement = :etab and type_valeur_id = :type order by version desc",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("type", type.valeur()),
                (ligne, rang) -> lire(ligne));
    }

    @Override
    @Transactional
    public boolean publier(VersionDesReglesDuType version) {
        try {
            jdbc.update("insert into regles_type_partenaire (etablissement, type_valeur_id, version, regles, motif, "
                            + "signe_par, signe_le) values (:etab, :type, :version, :regles, :motif, :par, :le)",
                    new MapSqlParameterSource("etab", version.etablissement().code())
                            .addValue("type", version.type().valeur()).addValue("version", version.numero())
                            .addValue("regles", figer(version.regles()))
                            .addValue("motif", version.signature().motif())
                            .addValue("par", version.signature().par())
                            .addValue("le", LocalDateTime.ofInstant(version.signature().le(), ZoneOffset.UTC)));
            return true;
        } catch (DuplicateKeyException devancee) {
            return false;
        }
    }

    String figer(ReglesDuTypeDePartenaire regles) {
        try {
            return json.writeValueAsString(new ReglesFigees(noms(regles.fonctions()), noms(regles.renseignements()),
                    ids(regles.piecesVisibles()), ids(regles.piecesDeposables()),
                    regles.dureeMaximaleDuMandat().orElse(null), regles.secondFacteur().name(),
                    regles.plages().stream().map(plage -> new PlageFigee(noms(plage.jours()), plage.debut().toString(),
                            plage.fin().toString())).toList(),
                    regles.comptesMaximum().orElse(null), regles.approbationDesServicesDeclares()));
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException("Règles d'un type non sérialisables.", impossible);
        }
    }

    ReglesDuTypeDePartenaire degeler(String texte) {
        try {
            ReglesFigees figees = json.readValue(texte, ReglesFigees.class);
            return new ReglesDuTypeDePartenaire(
                    enums(figees.fonctions(), FonctionDuPortail.class),
                    enums(figees.renseignements(), RenseignementDuDossier.class),
                    valeurs(figees.piecesVisibles()), valeurs(figees.piecesDeposables()),
                    Optional.ofNullable(figees.dureeMaximaleDuMandat()),
                    Optional.ofNullable(figees.secondFacteur()).map(SecondFacteurExige::valueOf).orElse(null),
                    Optional.ofNullable(figees.plages()).orElse(List.of()).stream()
                            .map(plage -> new PlageDAcces(enums(plage.jours(), DayOfWeek.class),
                                    LocalTime.parse(plage.debut()), LocalTime.parse(plage.fin()))).toList(),
                    Optional.ofNullable(figees.comptesMaximum()), figees.approbationDesServicesDeclares());
        } catch (JsonProcessingException illisible) {
            throw new IllegalStateException("Règles d'un type illisibles en base.", illisible);
        }
    }

    private VersionDesReglesDuType lire(ResultSet ligne) throws SQLException {
        return new VersionDesReglesDuType(new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "type_valeur_id")), ligne.getInt("version"),
                degeler(ligne.getString("regles")), new VersionDesReglesDuType.Signature(ligne.getString("signe_par"),
                ligne.getObject("signe_le", LocalDateTime.class).toInstant(ZoneOffset.UTC), ligne.getString("motif")));
    }

    private static <E extends Enum<E>> List<String> noms(Collection<E> valeurs) {
        return valeurs.stream().sorted().map(Enum::name).toList();
    }

    private static List<String> ids(Collection<IdentifiantValeur> valeurs) {
        return valeurs.stream().map(valeur -> valeur.valeur().toString()).sorted().toList();
    }

    private static <E extends Enum<E>> Set<E> enums(List<String> noms, Class<E> type) {
        return Optional.ofNullable(noms).orElse(List.of()).stream().map(nom -> Enum.valueOf(type, nom))
                .collect(Collectors.toSet());
    }

    private static Set<IdentifiantValeur> valeurs(List<String> ids) {
        return Optional.ofNullable(ids).orElse(List.of()).stream().map(id -> new IdentifiantValeur(UUID.fromString(id)))
                .collect(Collectors.toSet());
    }
}
