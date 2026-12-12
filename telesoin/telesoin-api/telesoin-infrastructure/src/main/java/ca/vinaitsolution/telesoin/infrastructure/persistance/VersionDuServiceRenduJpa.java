package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.Justification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.Signature;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version d'un service rendu (critères 7.1 à 7.5, Liquibase 089; mode de réalisation, Liquibase 340) : la
 * confirmation, puis chaque correction, en ajout seul. Ses tâches réalisées et sa preuve sont des lignes à part.
 */
@Entity
@Immutable
@Table(name = "service_rendu_version")
public class VersionDuServiceRenduJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "service_rendu_id", nullable = false)
    private UUID serviceRenduId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "statut_valeur_id", nullable = false)
    private UUID statutValeurId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 32, nullable = false)
    private NatureDeRealisation nature;

    @Column(name = "service_valeur_id", nullable = false)
    private UUID serviceValeurId;

    @Column(name = "debut")
    private Instant debut;

    @Column(name = "fin")
    private Instant fin;

    @Column(name = "duree_minutes")
    private Integer dureeMinutes;

    @Column(name = "lieu", length = 300)
    private String lieu;

    /** Addenda 3, Q19 (Liquibase 340, ADR-0233) : nul pour un service non rendu, ou rendu sans mode précisé. */
    @Column(name = "mode_realisation_valeur_id")
    private UUID modeRealisationValeurId;

    @Column(name = "motif_valeur_id")
    private UUID motifValeurId;

    @Column(name = "precision_motif", length = 500)
    private String precisionMotif;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "signee_a", nullable = false)
    private Instant signeeA;

    @Enumerated(EnumType.STRING)
    @Column(name = "mecanisme", length = 32, nullable = false)
    private ModeDeConfirmation mecanisme;

    @Column(name = "provenance", length = 500)
    private String provenance;

    @Column(name = "motif_correction", length = 500)
    private String motifCorrection;

    protected VersionDuServiceRenduJpa() {
    }

    static VersionDuServiceRenduJpa de(ServiceRendu service, VersionDuServiceRendu version) {
        VersionDuServiceRenduJpa ligne = new VersionDuServiceRenduJpa();
        ligne.identifiant = version.identifiant();
        ligne.serviceRenduId = service.identifiant();
        ligne.etablissement = service.entete().etablissement().code();
        ligne.usagerId = service.entete().usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.numero = version.numero();
        ligne.motifCorrection = version.motifDeCorrection().orElse(null);
        ligne.constater(version.constat());
        ligne.signer(version.signature());
        return ligne;
    }

    private void constater(ConstatDuService constat) {
        statutValeurId = constat.statut().valeur().valeur();
        nature = constat.nature();
        serviceValeurId = constat.service().valeur();
        constat.realisation().ifPresent(rendu -> {
            debut = rendu.periode().debut();
            fin = rendu.periode().fin();
            dureeMinutes = (int) rendu.duree().toMinutes();
            lieu = rendu.lieu();
            modeRealisationValeurId = rendu.mode().map(IdentifiantValeur::valeur).orElse(null);
        });
        constat.justification().ifPresent(justification -> {
            motifValeurId = justification.motif().valeur();
            precisionMotif = justification.precision().orElse(null);
        });
    }

    private void signer(Signature signature) {
        auteur = signature.auteur();
        signeeA = signature.le();
        mecanisme = signature.mode();
        provenance = signature.provenance().orElse(null);
    }

    UUID serviceRenduId() {
        return serviceRenduId;
    }

    /** La version que cette ligne range, avec les tâches et la preuve lues à part. */
    VersionDuServiceRendu versDomaine(Set<IdentifiantValeur> taches, Optional<PreuveDeConfirmation> preuve) {
        Optional<Realisation> rendu = Optional.ofNullable(debut).map(commence -> new Realisation(
                new Intervalle(commence, fin), Duration.ofMinutes(dureeMinutes), lieu, taches,
                Optional.ofNullable(modeRealisationValeurId).map(IdentifiantValeur::new)));
        Optional<Justification> justification = Optional.ofNullable(motifValeurId)
                .map(motif -> new Justification(new IdentifiantValeur(motif), Optional.ofNullable(precisionMotif)));
        ConstatDuService constat = new ConstatDuService(new Statut(new IdentifiantValeur(statutValeurId), nature),
                new IdentifiantValeur(serviceValeurId), rendu, justification);
        return new VersionDuServiceRendu(identifiant, numero, constat,
                new Signature(auteur, signeeA, mecanisme, Optional.ofNullable(provenance), preuve),
                Optional.ofNullable(motifCorrection));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
