package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Pause;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des versions d'horaire type (critère 5.1, Liquibase 080). Une version s'écrit d'un
 * bloc — elle, ses quarts, leurs pauses, ses secteurs — et ne se réécrit jamais : la base, sur
 * PostgreSQL, refuse toute autre écriture.
 *
 * <p>Les lignes filles reçoivent un identifiant dérivé de la version et de leur rang : la même version
 * produit toujours les mêmes identifiants, sans source d'aléa à injecter.
 */
@Repository
public class DepotHorairesTypesJdbc implements DepotHorairesTypes {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotHorairesTypesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(HoraireType version) {
        String etablissement = version.etablissement().code();
        jdbc.update("insert into horaire_type (identifiant, etablissement, intervenant, version, date_effet, auteur, "
                + "consigne_a) values (:identifiant, :etablissement, :intervenant, :version, :dateEffet, :auteur, "
                + ":consigneA)", new MapSqlParameterSource("identifiant", version.identifiant())
                .addValue("etablissement", etablissement).addValue("intervenant", version.intervenant())
                .addValue("version", version.version()).addValue("dateEffet", version.dateEffet())
                .addValue("auteur", version.auteur())
                .addValue("consigneA", InstantsEnBase.versBase(version.consigneA())));
        for (int rang = 1; rang <= version.quarts().size(); rang++) {
            Quart quart = version.quarts().get(rang - 1);
            UUID quartId = derive(version.identifiant(), "quart", rang);
            jdbc.update("insert into horaire_type_quart (identifiant, horaire_id, etablissement, rang, jour, debut, fin) "
                    + "values (:identifiant, :horaire, :etablissement, :rang, :jour, :debut, :fin)",
                    new MapSqlParameterSource("identifiant", quartId).addValue("horaire", version.identifiant())
                            .addValue("etablissement", etablissement).addValue("rang", rang)
                            .addValue("jour", quart.jour().getValue()).addValue("debut", quart.plage().debut())
                            .addValue("fin", quart.plage().fin()));
            List<Pause> pauses = quart.plage().pauses();
            for (int rangDePause = 1; rangDePause <= pauses.size(); rangDePause++) {
                jdbc.update("insert into horaire_type_pause (identifiant, quart_id, etablissement, rang, debut, fin) "
                        + "values (:identifiant, :quart, :etablissement, :rang, :debut, :fin)",
                        new MapSqlParameterSource("identifiant", derive(quartId, "pause", rangDePause))
                                .addValue("quart", quartId).addValue("etablissement", etablissement)
                                .addValue("rang", rangDePause).addValue("debut", pauses.get(rangDePause - 1).debut())
                                .addValue("fin", pauses.get(rangDePause - 1).fin()));
            }
        }
        for (String secteur : version.secteurs()) {
            jdbc.update("insert into horaire_type_secteur (identifiant, horaire_id, etablissement, code_territoire) "
                    + "values (:identifiant, :horaire, :etablissement, :territoire)",
                    new MapSqlParameterSource("identifiant", derive(version.identifiant(), "secteur:" + secteur, 0))
                            .addValue("horaire", version.identifiant()).addValue("etablissement", etablissement)
                            .addValue("territoire", secteur));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<HoraireType> versionsDe(ContexteAutorisation contexte, String intervenant) {
        return versionsDe(contexte, List.of(intervenant)).getOrDefault(intervenant, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<HoraireType>> versionsDe(ContexteAutorisation contexte, Collection<String> intervenants) {
        if (intervenants.isEmpty()) {
            return Map.of();
        }
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("intervenants", intervenants);
        String filtre = " where h.etablissement = :etablissement and h.intervenant in (:intervenants)";
        Map<UUID, List<String>> secteurs = new HashMap<>();
        jdbc.query("select s.horaire_id, s.code_territoire from horaire_type_secteur s join horaire_type h on "
                + "h.identifiant = s.horaire_id" + filtre + " order by s.code_territoire", parametres, ligne -> {
                    secteurs.computeIfAbsent(dialecte.lireUuid(ligne, "horaire_id"), cle -> new ArrayList<>())
                            .add(ligne.getString("code_territoire"));
                });
        Map<UUID, List<Pause>> pauses = new HashMap<>();
        jdbc.query("select p.quart_id, p.debut, p.fin from horaire_type_pause p join horaire_type_quart q on "
                + "q.identifiant = p.quart_id join horaire_type h on h.identifiant = q.horaire_id" + filtre
                + " order by p.quart_id, p.rang", parametres, ligne -> {
                    pauses.computeIfAbsent(dialecte.lireUuid(ligne, "quart_id"), cle -> new ArrayList<>())
                            .add(new Pause(ligne.getObject("debut", LocalTime.class), ligne.getObject("fin", LocalTime.class)));
                });
        Map<UUID, List<Quart>> quarts = new HashMap<>();
        jdbc.query("select q.identifiant, q.horaire_id, q.jour, q.debut, q.fin from horaire_type_quart q join "
                + "horaire_type h on h.identifiant = q.horaire_id" + filtre + " order by q.horaire_id, q.rang",
                parametres, ligne -> {
                    UUID quart = dialecte.lireUuid(ligne, "identifiant");
                    quarts.computeIfAbsent(dialecte.lireUuid(ligne, "horaire_id"), cle -> new ArrayList<>())
                            .add(new Quart(DayOfWeek.of(ligne.getInt("jour")), new PlageDuJour(
                                    ligne.getObject("debut", LocalTime.class), ligne.getObject("fin", LocalTime.class),
                                    pauses.getOrDefault(quart, List.of()))));
                });
        Map<String, List<HoraireType>> versions = new LinkedHashMap<>();
        jdbc.query("select h.identifiant, h.intervenant, h.version, h.date_effet, h.auteur, h.consigne_a from "
                + "horaire_type h" + filtre + " order by h.intervenant, h.version", parametres, ligne -> {
                    UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
                    HoraireType version = new HoraireType(identifiant, contexte.etablissement(),
                            ligne.getString("intervenant"), ligne.getInt("version"),
                            ligne.getObject("date_effet", LocalDate.class), quarts.getOrDefault(identifiant, List.of()),
                            secteurs.getOrDefault(identifiant, List.of()), ligne.getString("auteur"),
                            InstantsEnBase.lire(ligne, "consigne_a"));
                    versions.computeIfAbsent(version.intervenant(), cle -> new ArrayList<>()).add(version);
                });
        return versions;
    }

    /** Identifiant stable d'une ligne fille, dérivé de son parent, de sa nature et de son rang. */
    static UUID derive(UUID parent, String nature, int rang) {
        return UUID.nameUUIDFromBytes((parent + ":" + nature + ":" + rang).getBytes(StandardCharsets.UTF_8));
    }
}
