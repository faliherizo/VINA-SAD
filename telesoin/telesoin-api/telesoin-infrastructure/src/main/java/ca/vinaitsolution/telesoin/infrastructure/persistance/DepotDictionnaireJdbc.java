package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.DepotDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC du dictionnaire des interventions et des services (critère 11.4 du Devis, Liquibase 081).
 *
 * <p>Une correspondance s'insère une fois; ensuite seule sa fin de validité change, quand elle est fermée.
 * Le reste de la ligne n'est jamais réécrit : ce qui a été transmis sous un code doit pouvoir se relire.
 */
@Repository
public class DepotDictionnaireJdbc implements DepotDictionnaire {

    private static final String ENTREES = "select identifiant, etablissement, type_referentiel, valeur_id, definition, "
            + "unite_valeur_id, duree_normee_minutes, valide_du, valide_au, modifiee_par, modifiee_a "
            + "from dictionnaire_entree where etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotDictionnaireJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntreeDuDictionnaire> entrees(IdentifiantEtablissement etablissement) {
        return lire(ENTREES + "order by type_referentiel, identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EntreeDuDictionnaire> entree(IdentifiantEtablissement etablissement, IdentifiantValeur valeur) {
        return lire(ENTREES + "and valeur_id = :valeur", new MapSqlParameterSource("etablissement", etablissement.code())
                .addValue("valeur", valeur.valeur())).stream().findFirst();
    }

    @Override
    @Transactional
    public void enregistrer(EntreeDuDictionnaire entree) {
        EntreeDuDictionnaire.Definition definition = entree.definition();
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", entree.identifiant())
                .addValue("etablissement", entree.etablissement().code())
                .addValue("type", entree.typeReferentiel()).addValue("valeur", entree.valeur().valeur())
                .addValue("definition", definition.texte())
                .addValue("unite", dialecte.versBase(definition.uniteEventuelle().map(IdentifiantValeur::valeur).orElse(null)), dialecte.typeUuid())
                .addValue("duree", definition.dureeNormeeMinutes(), Types.INTEGER)
                .addValue("du", definition.validite().du())
                .addValue("au", definition.validite().au(), Types.DATE)
                .addValue("par", entree.modifieePar())
                .addValue("a", InstantsEnBase.versBase(entree.modifieeA()));
        int modifiees = jdbc.update("update dictionnaire_entree set definition = :definition, unite_valeur_id = :unite, "
                + "duree_normee_minutes = :duree, valide_du = :du, valide_au = :au, modifiee_par = :par, modifiee_a = :a "
                + "where identifiant = :identifiant and etablissement = :etablissement", valeurs);
        if (modifiees == 0) {
            jdbc.update("insert into dictionnaire_entree (identifiant, etablissement, type_referentiel, valeur_id, "
                    + "definition, unite_valeur_id, duree_normee_minutes, valide_du, valide_au, modifiee_par, modifiee_a) "
                    + "values (:identifiant, :etablissement, :type, :valeur, :definition, :unite, :duree, :du, :au, :par, :a)",
                    valeurs);
        }
        for (Correspondance correspondance : entree.correspondances()) {
            enregistrer(entree, correspondance);
        }
    }

    private void enregistrer(EntreeDuDictionnaire entree, Correspondance correspondance) {
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", correspondance.identifiant())
                .addValue("entree", entree.identifiant()).addValue("etablissement", entree.etablissement().code())
                .addValue("nomenclature", correspondance.nomenclature().valeur())
                .addValue("code", correspondance.code()).addValue("libelle", correspondance.libelle(), Types.VARCHAR)
                .addValue("du", correspondance.validite().du())
                .addValue("au", correspondance.validite().au(), Types.DATE)
                .addValue("par", correspondance.ajouteePar())
                .addValue("a", InstantsEnBase.versBase(correspondance.ajouteeA()));
        Correspondance.Retrait retrait = correspondance.retrait();
        valeurs.addValue("retireePar", retrait == null ? null : retrait.par(), Types.VARCHAR)
                .addValue("retireeA", retrait == null ? null : InstantsEnBase.versBase(retrait.a()), Types.TIMESTAMP);
        int modifiees = jdbc.update("update dictionnaire_correspondance set valide_au = :au, "
                + "retiree_par = :retireePar, retiree_a = :retireeA "
                + "where identifiant = :identifiant and etablissement = :etablissement", valeurs);
        if (modifiees == 0) {
            jdbc.update("insert into dictionnaire_correspondance (identifiant, entree_id, etablissement, "
                    + "nomenclature_valeur_id, code, libelle, valide_du, valide_au, ajoutee_par, ajoutee_a, "
                    + "retiree_par, retiree_a) values (:identifiant, :entree, :etablissement, :nomenclature, :code, "
                    + ":libelle, :du, :au, :par, :a, :retireePar, :retireeA)", valeurs);
        }
    }

    private List<EntreeDuDictionnaire> lire(String requete, MapSqlParameterSource parametres) {
        List<Ligne> lignes = jdbc.query(requete, parametres, (ligne, rang) -> ligne(ligne));
        Map<UUID, List<Correspondance>> correspondances = new HashMap<>();
        jdbc.query("select identifiant, entree_id, nomenclature_valeur_id, code, libelle, valide_du, valide_au, "
                        + "ajoutee_par, ajoutee_a, retiree_par, retiree_a from dictionnaire_correspondance where etablissement = :etablissement "
                        + "order by valide_du, code, identifiant", parametres,
                (ResultSet ligne) -> {
                    correspondances.computeIfAbsent(dialecte.lireUuid(ligne, "entree_id"), cle -> new ArrayList<>())
                            .add(correspondance(ligne));
                });
        return lignes.stream().map(ligne -> ligne.entree(correspondances.getOrDefault(ligne.identifiant, List.of())))
                .toList();
    }

    private record Ligne(UUID identifiant, IdentifiantEtablissement etablissement, String type, IdentifiantValeur valeur,
                         EntreeDuDictionnaire.Definition definition, String par, java.time.Instant a) {

        EntreeDuDictionnaire entree(List<Correspondance> correspondances) {
            return new EntreeDuDictionnaire(identifiant, etablissement, type, valeur, definition, correspondances, par, a);
        }
    }

    private Ligne ligne(ResultSet ligne) throws SQLException {
        UUID unite = dialecte.lireUuid(ligne, "unite_valeur_id");
        Integer duree = (Integer) ligne.getObject("duree_normee_minutes");
        return new Ligne(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("type_referentiel"),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "valeur_id")),
                new EntreeDuDictionnaire.Definition(ligne.getString("definition"),
                        unite == null ? null : new IdentifiantValeur(unite), duree, validite(ligne)),
                ligne.getString("modifiee_par"), InstantsEnBase.lire(ligne, "modifiee_a"));
    }

    private Correspondance correspondance(ResultSet ligne) throws SQLException {
        return new Correspondance(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "nomenclature_valeur_id")), ligne.getString("code"),
                ligne.getString("libelle"), validite(ligne), ligne.getString("ajoutee_par"),
                InstantsEnBase.lire(ligne, "ajoutee_a"), retrait(ligne));
    }

    private static Correspondance.Retrait retrait(ResultSet ligne) throws SQLException {
        String par = ligne.getString("retiree_par");
        return par == null ? null : new Correspondance.Retrait(par, InstantsEnBase.lire(ligne, "retiree_a"));
    }

    private static PeriodeDeValidite validite(ResultSet ligne) throws SQLException {
        return new PeriodeDeValidite(ligne.getObject("valide_du", LocalDate.class),
                ligne.getObject("valide_au", LocalDate.class));
    }
}
