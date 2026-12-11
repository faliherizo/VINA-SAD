package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Une orientation de demande (critère 2.4, Liquibase 076 et 092; ADR-0047, ADR-0229). Elle s'insère proposée, puis
 * reçoit sa réponse une fois, par une mise à jour conditionnelle ({@link OrientationsDeDemandeRepository#repondre});
 * le destinataire est une équipe ou un partenaire, chacun dans sa colonne.
 */
@Entity
@Table(name = "demande_orientation")
public class OrientationDeDemandeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "demande_id", nullable = false, updatable = false)
    private UUID demandeId;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "equipe_emettrice", nullable = false, updatable = false)
    private UUID equipeEmettrice;

    @Column(name = "destinataire_type", length = 16, nullable = false, updatable = false)
    private String destinataireType;

    @Column(name = "destinataire_equipe", updatable = false)
    private UUID destinataireEquipe;

    @Column(name = "destinataire_partenaire", updatable = false)
    private UUID destinatairePartenaire;

    @Column(name = "motif", length = 1000, nullable = false, updatable = false)
    private String motif;

    @Column(name = "proposee_par", length = 128, nullable = false, updatable = false)
    private String proposeePar;

    @Column(name = "proposee_a", nullable = false, updatable = false)
    private Instant proposeeA;

    @Column(name = "statut", length = 16, nullable = false, updatable = false)
    private String statut;

    @Column(name = "repondue_par", length = 128, updatable = false)
    private String reponduePar;

    @Column(name = "repondue_a", updatable = false)
    private Instant reponduA;

    @Column(name = "motif_reponse", length = 512, updatable = false)
    private String motifReponse;

    protected OrientationDeDemandeJpa() {
    }

    /** La ligne d'une orientation tout juste proposée. */
    static OrientationDeDemandeJpa proposee(OrientationDeDemande orientation) {
        OrientationDeDemandeJpa ligne = new OrientationDeDemandeJpa();
        ligne.identifiant = orientation.identifiant();
        ligne.demandeId = orientation.demande();
        ligne.etablissement = orientation.etablissement().code();
        ligne.usagerId = orientation.usager().valeur();
        ligne.equipeEmettrice = orientation.emettrice().valeur();
        ligne.destinataireType = orientation.destinataire().type();
        switch (orientation.destinataire()) {
            case Destinataire.Equipe equipe -> ligne.destinataireEquipe = equipe.equipe().valeur();
            case Destinataire.Partenaire partenaire -> ligne.destinatairePartenaire = partenaire.partenaire();
        }
        ligne.motif = orientation.motif();
        ligne.proposeePar = orientation.proposition().par();
        ligne.proposeeA = orientation.proposition().le();
        ligne.statut = StatutDOrientation.PROPOSEE.name();
        return ligne;
    }

    /** Le commentaire de cette orientation : il en reprend l'établissement et l'usager. */
    CommentaireDOrientationJpa commentaire(CommentaireDOrientation commentaire) {
        return CommentaireDOrientationJpa.de(commentaire, etablissement, usagerId);
    }

    OrientationDeDemande versDomaine() {
        return new OrientationDeDemande(identifiant, demandeId, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usagerId), new IdentifiantEquipe(equipeEmettrice), destinataire(), motif,
                new OrientationDeDemande.Proposition(proposeePar, proposeeA), reponse());
    }

    private Destinataire destinataire() {
        return Destinataire.Partenaire.TYPE.equals(destinataireType)
                ? new Destinataire.Partenaire(destinatairePartenaire)
                : new Destinataire.Equipe(new IdentifiantEquipe(destinataireEquipe));
    }

    private OrientationDeDemande.Reponse reponse() {
        StatutDOrientation lu = StatutDOrientation.valueOf(statut);
        return lu == StatutDOrientation.PROPOSEE ? null
                : new OrientationDeDemande.Reponse(lu, reponduePar, reponduA, motifReponse);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
