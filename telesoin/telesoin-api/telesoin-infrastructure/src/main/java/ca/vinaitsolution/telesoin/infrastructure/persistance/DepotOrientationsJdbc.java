package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des orientations de demandes (critère 2.4, Liquibase 076 et 092). Une orientation s'insère,
 * puis reçoit sa réponse une fois : la mise à jour ne touche que les colonnes de la réponse, sous
 * condition qu'elle soit encore proposée — et la base, sur PostgreSQL, refuse toute autre réécriture. Le
 * destinataire est une équipe ou un partenaire (ADR-0047), chacun dans sa colonne.
 */
@Repository
public class DepotOrientationsJdbc implements DepotOrientations {

    private static final String COLONNES = "select identifiant, demande_id, usager_id, equipe_emettrice, "
            + "destinataire_type, destinataire_equipe, destinataire_partenaire, motif, proposee_par, proposee_a, statut, "
            + "repondue_par, repondue_a, motif_reponse "
            + "from demande_orientation ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotOrientationsJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void proposer(OrientationDeDemande orientation) {
        jdbc.update("insert into demande_orientation (identifiant, demande_id, etablissement, usager_id, "
                + "equipe_emettrice, destinataire_type, destinataire_equipe, destinataire_partenaire, motif, proposee_par, "
                + "proposee_a, statut) values (:identifiant, :demande, :etablissement, :usager, :emettrice, :type, "
                + ":equipe, :partenaire, :motif, :par, :le, 'PROPOSEE')",
                new MapSqlParameterSource("identifiant", orientation.identifiant())
                .addValue("demande", orientation.demande())
                .addValue("etablissement", orientation.etablissement().code())
                .addValue("usager", orientation.usager().valeur())
                .addValue("emettrice", orientation.emettrice().valeur())
                .addValue("type", orientation.destinataire().type())
                .addValue("equipe", switch (orientation.destinataire()) {
                    case Destinataire.Equipe equipe -> equipe.equipe().valeur();
                    case Destinataire.Partenaire partenaire -> null;
                })
                .addValue("partenaire", switch (orientation.destinataire()) {
                    case Destinataire.Equipe equipe -> null;
                    case Destinataire.Partenaire partenaire -> partenaire.partenaire();
                })
                .addValue("motif", orientation.motif()).addValue("par", orientation.proposition().par())
                .addValue("le", InstantsEnBase.versBase(orientation.proposition().le())));
    }

    @Override
    @Transactional
    public boolean repondre(OrientationDeDemande repondue) {
        // Seule une orientation répondue s'inscrit comme telle : une autre est une erreur de programmation.
        OrientationDeDemande.Reponse reponse = repondue.reponseDonnee().orElseThrow();
        return jdbc.update("update demande_orientation set statut = :statut, repondue_par = :par, repondue_a = :le, "
                + "motif_reponse = :motif where identifiant = :identifiant and etablissement = :etablissement "
                + "and statut = 'PROPOSEE'", new MapSqlParameterSource("identifiant", repondue.identifiant())
                .addValue("etablissement", repondue.etablissement().code())
                .addValue("statut", reponse.statut().name()).addValue("par", reponse.par())
                .addValue("le", InstantsEnBase.versBase(reponse.le())).addValue("motif", reponse.motif())) == 1;
    }

    @Override
    @Transactional
    public void commenter(CommentaireDOrientation commentaire) {
        jdbc.update("insert into demande_orientation_commentaire (identifiant, orientation_id, etablissement, "
                + "usager_id, auteur, ecrit_a, texte) select :identifiant, o.identifiant, o.etablissement, o.usager_id, "
                + ":auteur, :ecritA, :texte from demande_orientation o where o.identifiant = :orientation",
                new MapSqlParameterSource("identifiant", commentaire.identifiant())
                        .addValue("orientation", commentaire.orientation()).addValue("auteur", commentaire.auteur())
                        .addValue("ecritA", InstantsEnBase.versBase(commentaire.ecritA()))
                        .addValue("texte", commentaire.texte()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OrientationDeDemande> orientation(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and identifiant = :identifiant",
                parametres(contexte).addValue("identifiant", identifiant), lecture(contexte.etablissement()))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrientationDeDemande> deLaDemande(ContexteAutorisation contexte, UUID demande) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and demande_id = :demande "
                + "order by proposee_a desc, identifiant", parametres(contexte).addValue("demande", demande),
                lecture(contexte.etablissement()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrientationDeDemande> enAttente(ContexteAutorisation contexte, PorteeDeLecture portee) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and statut = 'PROPOSEE' "
                + "and destinataire_type = 'EQUIPE' and (:tous = :oui or destinataire_equipe in (:equipes)) "
                + "order by proposee_a, identifiant",
                parametres(contexte).addValue("tous", !portee.limiteeAuxEquipes()).addValue("oui", true)
                        .addValue("equipes", ClauseInJamaisVide.ouAucune(portee.equipes().stream()
                                .map(IdentifiantEquipe::valeur).toList())),
                lecture(contexte.etablissement()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrientationDeDemande> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and destinataire_type = 'PARTENAIRE' "
                + "and destinataire_partenaire = :partenaire order by proposee_a desc, identifiant",
                parametres(contexte).addValue("partenaire", partenaire), lecture(contexte.etablissement()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CommentaireDOrientation> commentaires(ContexteAutorisation contexte, Collection<UUID> orientations) {
        return jdbc.query("select identifiant, orientation_id, auteur, ecrit_a, texte from "
                + "demande_orientation_commentaire where etablissement = :etablissement and orientation_id in "
                + "(:orientations) order by ecrit_a, identifiant", parametres(contexte)
                .addValue("orientations", ClauseInJamaisVide.ouAucune(orientations)),
                (ligne, rang) -> new CommentaireDOrientation(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "orientation_id"), ligne.getString("auteur"),
                        InstantsEnBase.lire(ligne, "ecrit_a"), ligne.getString("texte")));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte) {
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code());
    }

    private RowMapper<OrientationDeDemande> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> new OrientationDeDemande(dialecte.lireUuid(ligne, "identifiant"),
                dialecte.lireUuid(ligne, "demande_id"), etablissement,
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_emettrice")),
                destinataire(ligne),
                ligne.getString("motif"), new OrientationDeDemande.Proposition(ligne.getString("proposee_par"),
                InstantsEnBase.lire(ligne, "proposee_a")), reponse(ligne));
    }

    private Destinataire destinataire(ResultSet ligne) throws SQLException {
        return Destinataire.Partenaire.TYPE.equals(ligne.getString("destinataire_type"))
                ? new Destinataire.Partenaire(dialecte.lireUuid(ligne, "destinataire_partenaire"))
                : new Destinataire.Equipe(new IdentifiantEquipe(dialecte.lireUuid(ligne, "destinataire_equipe")));
    }

    private static OrientationDeDemande.Reponse reponse(ResultSet ligne) throws SQLException {
        StatutDOrientation statut = StatutDOrientation.valueOf(ligne.getString("statut"));
        return statut == StatutDOrientation.PROPOSEE ? null : new OrientationDeDemande.Reponse(statut,
                ligne.getString("repondue_par"), InstantsEnBase.lire(ligne, "repondue_a"),
                ligne.getString("motif_reponse"));
    }
}
