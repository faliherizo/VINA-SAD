package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotSaisiesEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.StatutDeSaisie;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.fasterxml.jackson.core.type.TypeReference;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des saisies progressives (critère 4.5, Liquibase 079). Les réponses et leurs
 * provenances sont des documents JSON écrits par ce code; toute lecture est bornée à l'établissement
 * du contexte. Une saisie close ne se modifie plus : la base le garantit par déclencheur.
 */
@Repository
public class DepotSaisiesEnCoursJdbc implements DepotSaisiesEnCours {

    private static final TypeReference<Map<String, String>> REPONSES = new TypeReference<>() {
    };
    private static final TypeReference<Map<String, OrigineLue>> ORIGINES = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final Repositories.ReponseQuestionnaireRepository fiches;
    private final DialecteSql dialecte;

    public DepotSaisiesEnCoursJdbc(NamedParameterJdbcTemplate jdbc, Repositories.ReponseQuestionnaireRepository fiches,
            DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.fiches = fiches;
    }

    /** Provenance telle que conservée : l'instant s'écrit en texte ISO 8601. */
    record OrigineLue(String source, String libelle, String valeurLue, String dateDeLaDonnee) {
    }

    @Override
    @Transactional
    public void enregistrer(SaisieEnCours saisie) {
        MapSqlParameterSource parametres = parametres(saisie);
        int modifiees = jdbc.update("update formulaire_saisie set modifiee_a = :modifiee, statut = :statut, "
                + "reponses = :reponses, origines = :origines, fiche_id = :fiche, close_a = :close "
                + "where identifiant = :identifiant and etablissement = :etablissement", parametres);
        if (modifiees == 0) {
            jdbc.update("insert into formulaire_saisie (identifiant, etablissement, usager_id, code_formulaire, "
                    + "numero_version, auteur, contexte_intervention, ouverte_a, modifiee_a, statut, reponses, origines, "
                    + "fiche_id, close_a) values (:identifiant, :etablissement, :usager, :code, :numero, :auteur, "
                    + ":contexte, :ouverte, :modifiee, :statut, :reponses, :origines, :fiche, :close)", parametres);
        }
    }

    @Override
    @Transactional
    public void finaliser(SaisieEnCours saisie, ReponseQuestionnaire fiche) {
        fiches.save(DepotsEspaceUsagerJpa.versJpa(fiche));
        enregistrer(saisie);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SaisieEnCours> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query("select * from formulaire_saisie where identifiant = :identifiant "
                        + "and etablissement = :etablissement",
                new MapSqlParameterSource("identifiant", identifiant)
                        .addValue("etablissement", contexte.etablissement().code()),
                (ligne, rang) -> lire(ligne)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SaisieEnCours> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
        return jdbc.query("select * from formulaire_saisie where etablissement = :etablissement "
                        + "and usager_id = :usager order by modifiee_a desc " + dialecte.limiter(":limite"),
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()).addValue("limite", limite),
                (ligne, rang) -> lire(ligne));
    }

    private MapSqlParameterSource parametres(SaisieEnCours saisie) {
        Map<String, OrigineLue> origines = new LinkedHashMap<>();
        saisie.origines().forEach((code, origine) -> origines.put(code, new OrigineLue(origine.source(),
                origine.libelle(), origine.valeurLue(), origine.dateDeLaDonnee().toString())));
        return new MapSqlParameterSource("identifiant", saisie.identifiant())
                .addValue("etablissement", saisie.etablissement().code())
                .addValue("usager", saisie.usager().valeur())
                .addValue("code", saisie.codeFormulaire())
                .addValue("numero", saisie.numeroVersion())
                .addValue("auteur", saisie.auteur())
                .addValue("contexte", saisie.contexte().orElse(null), java.sql.Types.VARCHAR)
                .addValue("ouverte", InstantsEnBase.versBase(saisie.ouverteA()))
                .addValue("modifiee", InstantsEnBase.versBase(saisie.modifieeA()))
                .addValue("statut", saisie.statut().name())
                .addValue("reponses", DocumentsJson.ecrire(saisie.reponses()))
                .addValue("origines", DocumentsJson.ecrire(origines))
                .addValue("fiche", dialecte.versBase(saisie.fiche().orElse(null)), dialecte.typeUuid())
                .addValue("close", saisie.closeA().map(InstantsEnBase::versBase).orElse(null),
                        java.sql.Types.TIMESTAMP);
    }

    private SaisieEnCours lire(ResultSet ligne) throws SQLException {
        Map<String, OrigineDuPreremplissage> origines = new LinkedHashMap<>();
        DocumentsJson.lire(ligne.getString("origines"), ORIGINES).forEach((code, origine) -> origines.put(code,
                new OrigineDuPreremplissage(origine.source(), origine.libelle(), origine.valeurLue(),
                        Instant.parse(origine.dateDeLaDonnee()))));
        return SaisieEnCours.reconstituer(new SaisieEnCours.Etat(
                dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                ligne.getString("code_formulaire"),
                ligne.getInt("numero_version"),
                ligne.getString("auteur"),
                ligne.getString("contexte_intervention"),
                InstantsEnBase.lire(ligne, "ouverte_a"),
                InstantsEnBase.lire(ligne, "modifiee_a"),
                DocumentsJson.lire(ligne.getString("reponses"), REPONSES),
                origines,
                StatutDeSaisie.valueOf(ligne.getString("statut")),
                dialecte.lireUuid(ligne, "fiche_id"),
                InstantsEnBase.lireFacultatif(ligne, "close_a")));
    }

}
