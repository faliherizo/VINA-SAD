package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.DepotVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.domain.rapport.SensDuTri;
import ca.vinaitsolution.telesoin.domain.rapport.TriDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.rapport.VueEnregistree;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des vues de rapport enregistrées (critère 11.2 du Devis, Liquibase 081). Les filtres
 * d'une vue sont réécrits à chaque enregistrement : ils n'ont pas d'histoire propre, seule la vue en a une.
 */
@Repository
public class DepotVuesEnregistreesJdbc implements DepotVuesEnregistrees {

    private static final String COLONNES = "select v.identifiant, v.etablissement, v.proprietaire, v.nom, "
            + "v.code_rapport, v.periode_jours, v.code_territoire, v.tri_colonne, v.tri_sens, v.partage, v.equipe_id, "
            + "v.creee_a, v.modifiee_a from vue_de_rapport v ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotVuesEnregistreesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(VueEnregistree vue) {
        VueEnregistree.Parametres parametres = vue.parametres();
        Optional<TriDeColonne> tri = parametres.affichage().tri();
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", vue.identifiant())
                .addValue("etablissement", vue.etablissement().code())
                .addValue("proprietaire", vue.proprietaire()).addValue("nom", parametres.nom())
                .addValue("rapport", parametres.type().code()).addValue("jours", parametres.periodeJours())
                .addValue("territoire", parametres.codeTerritoire(), Types.VARCHAR)
                .addValue("triColonne", tri.map(TriDeColonne::colonne).orElse(null), Types.VARCHAR)
                .addValue("triSens", tri.map(choisi -> choisi.sens().name()).orElse(null), Types.VARCHAR)
                .addValue("partage", vue.partage().portee().name())
                .addValue("equipe", dialecte.versBase(vue.partage().equipeEventuelle().map(IdentifiantEquipe::valeur).orElse(null)), dialecte.typeUuid())
                .addValue("creeeA", InstantsEnBase.versBase(vue.creeeA()))
                .addValue("modifieeA", InstantsEnBase.versBase(vue.modifieeA()));
        int modifiees = jdbc.update("update vue_de_rapport set nom = :nom, code_rapport = :rapport, "
                + "periode_jours = :jours, code_territoire = :territoire, tri_colonne = :triColonne, tri_sens = :triSens, "
                + "partage = :partage, equipe_id = :equipe, modifiee_a = :modifieeA "
                + "where identifiant = :identifiant and etablissement = :etablissement", valeurs);
        if (modifiees == 0) {
            jdbc.update("insert into vue_de_rapport (identifiant, etablissement, proprietaire, nom, code_rapport, "
                    + "periode_jours, code_territoire, tri_colonne, tri_sens, partage, equipe_id, creee_a, modifiee_a) "
                    + "values (:identifiant, :etablissement, :proprietaire, :nom, :rapport, :jours, :territoire, "
                    + ":triColonne, :triSens, :partage, :equipe, :creeeA, :modifieeA)", valeurs);
        }
        MapSqlParameterSource cle = new MapSqlParameterSource("vue", vue.identifiant());
        jdbc.update("delete from vue_de_rapport_filtre where vue_id = :vue", cle);
        List<FiltreDeColonne> filtres = parametres.affichage().filtres();
        for (int rang = 0; rang < filtres.size(); rang++) {
            FiltreDeColonne filtre = filtres.get(rang);
            jdbc.update("insert into vue_de_rapport_filtre (vue_id, rang, etablissement, colonne, operateur, valeur) "
                    + "values (:vue, :rang, :etablissement, :colonne, :operateur, :valeur)",
                    new MapSqlParameterSource("vue", vue.identifiant()).addValue("rang", rang)
                            .addValue("etablissement", vue.etablissement().code())
                            .addValue("colonne", filtre.colonne()).addValue("operateur", filtre.operateur().name())
                            .addValue("valeur", filtre.valeur()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VueEnregistree> vue(IdentifiantEtablissement etablissement, UUID identifiant) {
        return lire(COLONNES + "where v.etablissement = :etablissement and v.identifiant = :identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("identifiant", identifiant))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VueEnregistree> visibles(IdentifiantEtablissement etablissement, String utilisateur,
                                         Set<IdentifiantEquipe> equipes) {
        List<UUID> siennes = equipes.stream().map(IdentifiantEquipe::valeur).toList();
        // Une liste vide ne s'écrit pas « in () » : un identifiant qui ne désigne aucune équipe la remplace.
        List<UUID> parametre = siennes.isEmpty() ? List.of(new UUID(0, 0)) : siennes;
        return lire(COLONNES + "where v.etablissement = :etablissement and (v.proprietaire = :utilisateur "
                        + "or v.partage = 'ETABLISSEMENT' or (v.partage = 'EQUIPE' and v.equipe_id in (:equipes))) "
                        + "order by case when v.proprietaire = :utilisateur then 0 else 1 end, lower(v.nom), v.identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("utilisateur", utilisateur)
                        .addValue("equipes", parametre));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
        Long nombre = jdbc.queryForObject("select count(*) from vue_de_rapport where etablissement = :etablissement "
                        + "and proprietaire = :proprietaire and nom = :nom and identifiant <> :sauf",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("proprietaire", proprietaire)
                        .addValue("nom", nom).addValue("sauf", sauf == null ? new UUID(0, 0) : sauf), Long.class);
        return nombre != null && nombre > 0;
    }

    @Override
    @Transactional
    public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
        MapSqlParameterSource cle = new MapSqlParameterSource("etablissement", etablissement.code())
                .addValue("identifiant", identifiant);
        jdbc.update("delete from vue_de_rapport_filtre where vue_id = :identifiant and etablissement = :etablissement",
                cle);
        jdbc.update("delete from vue_de_rapport where identifiant = :identifiant and etablissement = :etablissement",
                cle);
    }

    private List<VueEnregistree> lire(String requete, MapSqlParameterSource parametres) {
        List<Ligne> lignes = jdbc.query(requete, parametres, (ligne, rang) -> ligne(ligne));
        List<VueEnregistree> vues = new ArrayList<>();
        for (Ligne ligne : lignes) {
            vues.add(ligne.vue(filtres(ligne.identifiant)));
        }
        return vues;
    }

    private List<FiltreDeColonne> filtres(UUID vue) {
        return jdbc.query("select colonne, operateur, valeur from vue_de_rapport_filtre where vue_id = :vue order by rang",
                new MapSqlParameterSource("vue", vue), (ligne, rang) -> new FiltreDeColonne(ligne.getString("colonne"),
                        OperateurDeFiltre.valueOf(ligne.getString("operateur")), ligne.getString("valeur")));
    }

    private record Ligne(UUID identifiant, IdentifiantEtablissement etablissement, String proprietaire, String nom,
                         TypeRapport type, int jours, String territoire, Optional<TriDeColonne> tri,
                         VueEnregistree.Partage partage, java.time.Instant creeeA, java.time.Instant modifieeA) {

        VueEnregistree vue(List<FiltreDeColonne> filtres) {
            return new VueEnregistree(identifiant, etablissement, proprietaire, new VueEnregistree.Parametres(nom, type,
                    jours, territoire, new AffichageDuRapport(filtres, tri)), partage, creeeA, modifieeA);
        }
    }

    private Ligne ligne(ResultSet ligne) throws SQLException {
        String triColonne = ligne.getString("tri_colonne");
        UUID equipe = dialecte.lireUuid(ligne, "equipe_id");
        String code = ligne.getString("code_rapport");
        TypeRapport type = Arrays.stream(TypeRapport.values()).filter(t -> t.code().equals(code)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Rapport inconnu en base : " + code));
        return new Ligne(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("proprietaire"),
                ligne.getString("nom"), type, ligne.getInt("periode_jours"), ligne.getString("code_territoire"),
                triColonne == null ? Optional.empty()
                        : Optional.of(new TriDeColonne(triColonne, SensDuTri.valueOf(ligne.getString("tri_sens")))),
                new VueEnregistree.Partage(PorteeDuPartage.valueOf(ligne.getString("partage")),
                        equipe == null ? null : new IdentifiantEquipe(equipe)),
                InstantsEnBase.lire(ligne, "creee_a"), InstantsEnBase.lire(ligne, "modifiee_a"));
    }
}
