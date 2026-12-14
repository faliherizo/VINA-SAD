package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.PieceJustificative;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * La représentation d'un usager inapte ou mineur par un proche (US-646, ADR-0263; Liquibase 394 / 395 / 405).
 *
 * <p>Rien ne s'efface : la fin garde son motif, qui l'a prononcée et quand. Chaque geste du personnel retient son
 * auteur, son instant et le jour de l'établissement où il a eu lieu, sur lequel se calculent les échéances.
 */
@Entity
@Table(name = "representation_de_l_usager")
public class RepresentationDeLUsagerJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "nom", length = 128, nullable = false)
    private String nom;

    @Column(name = "qualite_id", nullable = false)
    private UUID qualiteId;

    @Column(name = "nature_de_la_piece", length = 200)
    private String natureDeLaPiece;

    @Column(name = "reference_de_la_piece", length = 200)
    private String referenceDeLaPiece;

    @Column(name = "echeance_de_revue", nullable = false)
    private LocalDate echeanceDeRevue;

    @Column(name = "compte", length = 128)
    private String compte;

    @Column(name = "consentement_id")
    private UUID consentementId;

    @Column(name = "invitation_id")
    private UUID invitationId;

    @Column(name = "designee_par", length = 128, nullable = false)
    private String designeePar;

    @Column(name = "designee_le", nullable = false)
    private Instant designeeLe;

    @Column(name = "designee_jour", nullable = false)
    private LocalDate designeeJour;

    @Column(name = "revue_par", length = 128)
    private String revuePar;

    @Column(name = "revue_le")
    private Instant revueLe;

    @Column(name = "revue_jour")
    private LocalDate revueJour;

    @Column(name = "avis_de_revue_le")
    private Instant avisDeRevueLe;

    @Column(name = "avis_de_seuil_le")
    private Instant avisDeSeuilLe;

    @Enumerated(EnumType.STRING)
    @Column(name = "motif_de_fin", length = 32)
    private MotifDeFinDeRepresentation motifDeFin;

    @Column(name = "fin_par", length = 128)
    private String finPar;

    @Column(name = "fin_le")
    private Instant finLe;

    @Column(name = "fin_jour")
    private LocalDate finJour;

    protected RepresentationDeLUsagerJpa() {
    }

    static RepresentationDeLUsagerJpa de(Representation representation) {
        RepresentationDeLUsagerJpa ligne = new RepresentationDeLUsagerJpa();
        ligne.identifiant = representation.identifiant();
        ligne.etablissement = representation.etablissement().code();
        ligne.usagerId = representation.usager().valeur();
        ligne.nom = representation.nom();
        ligne.titre(representation.titre());
        ligne.lien(representation.lien());
        GesteDuPersonnel designation = representation.designation();
        ligne.designeePar = designation.par();
        ligne.designeeLe = designation.le();
        ligne.designeeJour = designation.jour();
        representation.derniereRevue().ifPresent(revue -> {
            ligne.revuePar = revue.par();
            ligne.revueLe = revue.le();
            ligne.revueJour = revue.jour();
        });
        ligne.avisDeRevueLe = representation.avis().revueLe().orElse(null);
        ligne.avisDeSeuilLe = representation.avis().seuilLe().orElse(null);
        representation.fin().ifPresent(fin -> {
            ligne.motifDeFin = fin.motif();
            ligne.finPar = fin.geste().par();
            ligne.finLe = fin.geste().le();
            ligne.finJour = fin.geste().jour();
        });
        return ligne;
    }

    private void titre(Representation.TitreRetenu titre) {
        qualiteId = titre.qualite().valeur();
        natureDeLaPiece = titre.piece().map(PieceJustificative::nature).orElse(null);
        referenceDeLaPiece = titre.piece().map(PieceJustificative::reference).orElse(null);
        echeanceDeRevue = titre.echeance();
    }

    private void lien(Representation.Lien lien) {
        compte = lien.compte().orElse(null);
        consentementId = lien.consentement().orElse(null);
        invitationId = lien.invitation().orElse(null);
    }

    Representation versDomaine() {
        Optional<PieceJustificative> piece = natureDeLaPiece == null ? Optional.empty()
                : Optional.of(new PieceJustificative(natureDeLaPiece, referenceDeLaPiece));
        Optional<GesteDuPersonnel> revue = revuePar == null ? Optional.empty()
                : Optional.of(new GesteDuPersonnel(revuePar, revueLe, revueJour));
        Optional<Representation.Fin> fin = motifDeFin == null ? Optional.empty()
                : Optional.of(new Representation.Fin(motifDeFin, new GesteDuPersonnel(finPar, finLe, finJour)));
        return Representation.reconstituer(identifiant, new Representation.Ouverture(new IdentifiantUsager(usagerId),
                        new IdentifiantEtablissement(etablissement), nom),
                new Representation.Etat(
                        new Representation.TitreRetenu(new IdentifiantValeur(qualiteId), piece, echeanceDeRevue),
                        new Representation.Lien(Optional.ofNullable(compte), Optional.ofNullable(consentementId),
                                Optional.ofNullable(invitationId)),
                        new Representation.Suite(new GesteDuPersonnel(designeePar, designeeLe, designeeJour), revue,
                                new Representation.Avis(Optional.ofNullable(avisDeRevueLe),
                                        Optional.ofNullable(avisDeSeuilLe)), fin)));
    }
}
