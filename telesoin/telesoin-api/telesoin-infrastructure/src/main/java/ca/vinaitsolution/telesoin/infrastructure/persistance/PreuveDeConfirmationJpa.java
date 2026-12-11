package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PositionALaConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.TraceManuscrite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La preuve d'un mécanisme de confirmation à preuve (critère 7.6, ADR-0103, Liquibase 143), une ligne par version,
 * en ajout seul. Seule la partie de son mécanisme est remplie : signature de l'usager, position, ou appel.
 */
@Entity
@Immutable
@Table(name = "preuve_de_confirmation")
public class PreuveDeConfirmationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "version_id")
    private UUID versionId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "mecanisme", length = 32, nullable = false)
    private ModeDeConfirmation mecanisme;

    @Column(name = "signataire", length = 200)
    private String signataire;

    @Enumerated(EnumType.STRING)
    @Column(name = "qualite_du_signataire", length = 16)
    private QualiteDuSignataire qualiteDuSignataire;

    @Column(name = "trace")
    private String trace;

    @Column(name = "recapitulatif")
    private String recapitulatif;

    @Column(name = "fournisseur", length = 40)
    private String fournisseur;

    @Column(name = "empreinte", length = 64)
    private String empreinte;

    @Column(name = "sceau")
    private String sceau;

    @Column(name = "horodate")
    private Boolean horodate;

    @Column(name = "scelle_le")
    private Instant scelleLe;

    @Column(name = "enveloppe", length = 100)
    private String enveloppe;

    @Enumerated(EnumType.STRING)
    @Column(name = "constat_de_position", length = 32)
    private ConstatDePosition constatDePosition;

    @Column(name = "distance_metres")
    private Integer distanceMetres;

    @Column(name = "tolerance_metres")
    private Integer toleranceMetres;

    /** Absent d'une preuve écrite avant que le pas ne se règle (Liquibase 147) : il valait alors 50 m. */
    @Column(name = "arrondi_metres")
    private Integer arrondiMetres;

    @Column(name = "appele_le")
    private Instant appeleLe;

    @Column(name = "joint")
    private Boolean joint;

    @Column(name = "interlocuteur", length = 100)
    private String interlocuteur;

    @Column(name = "issue", length = 500)
    private String issue;

    protected PreuveDeConfirmationJpa() {
    }

    /** La preuve de cette version; l'établissement et l'usager sont ceux du service rendu. */
    static PreuveDeConfirmationJpa de(ServiceRendu service, UUID version, PreuveDeConfirmation preuve) {
        PreuveDeConfirmationJpa ligne = new PreuveDeConfirmationJpa();
        ligne.versionId = version;
        ligne.etablissement = service.entete().etablissement().code();
        ligne.usagerId = service.entete().usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.mecanisme = preuve.mode();
        switch (preuve) {
            case SignatureDeLUsager signee -> ligne.signee(signee);
            case PositionALaConfirmation position -> ligne.positionnee(position);
            case AppelDeConfirmation appel -> ligne.appelee(appel);
        }
        return ligne;
    }

    private void signee(SignatureDeLUsager signee) {
        signataire = signee.nom();
        qualiteDuSignataire = signee.qualite();
        trace = signee.trace().map(TraceManuscrite::chemin).orElse(null);
        recapitulatif = signee.recapitulatif();
        fournisseur = signee.sceau().fournisseur();
        empreinte = signee.sceau().empreinte();
        sceau = signee.sceau().signature().orElse(null);
        horodate = signee.sceau().horodate();
        scelleLe = signee.sceau().scelleLe();
        enveloppe = signee.enveloppe().orElse(null);
    }

    private void positionnee(PositionALaConfirmation position) {
        constatDePosition = position.constat();
        distanceMetres = position.distanceMetres().orElse(null);
        toleranceMetres = position.regles().toleranceMetres();
        arrondiMetres = position.regles().arrondiMetres();
    }

    private void appelee(AppelDeConfirmation appel) {
        appeleLe = appel.appeleLe();
        joint = appel.joint();
        interlocuteur = appel.interlocuteur().orElse(null);
        issue = appel.issue();
    }

    UUID versionId() {
        return versionId;
    }

    PreuveDeConfirmation versDomaine() {
        return switch (mecanisme) {
            case SIGNATURE_DE_L_USAGER -> new SignatureDeLUsager(signataire, qualiteDuSignataire,
                    Optional.ofNullable(trace).map(TraceManuscrite::new), recapitulatif,
                    new SceauDeLaPreuve(fournisseur, empreinte, Optional.ofNullable(sceau), horodate, scelleLe),
                    Optional.ofNullable(enveloppe));
            case GEOLOCALISATION -> new PositionALaConfirmation(constatDePosition,
                    Optional.ofNullable(distanceMetres), new ReglesDePosition(toleranceMetres,
                    Optional.ofNullable(arrondiMetres).orElse(ReglesDePosition.ARRONDI_PAR_DEFAUT)));
            default -> new AppelDeConfirmation(appeleLe, joint, Optional.ofNullable(interlocuteur), issue);
        };
    }

    @Override
    public UUID getId() {
        return versionId;
    }
}
