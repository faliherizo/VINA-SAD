package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.Reprise;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.Immutable;

/**
 * Une suspension des services d'un usager (critère 2.7, Liquibase 090, ADR-0044), en ajout seul; sa reprise
 * ({@link RepriseDeServicesJpa}) et les occurrences qu'elles touchent ({@link OccurrenceSuspendueJpa}) s'inscrivent à
 * part. Les services visés tiennent dans une colonne, triés et séparés par un point-virgule; aucun, la colonne est vide.
 */
@Entity
@Immutable
@Table(name = "suspension_de_services")
public class SuspensionDeServicesJpa extends EntiteAIdentifiantAttribue<UUID> {

    private static final String SEPARATEUR = ";";

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "motif_valeur_id", nullable = false)
    private UUID motif;

    @Column(name = "precision_motif", length = 512)
    private String precision;

    @Column(name = "du", nullable = false)
    private LocalDate du;

    @Column(name = "au")
    private LocalDate au;

    @Column(name = "services", length = 2000)
    private String services;

    @Column(name = "suspendue_par", length = 128, nullable = false)
    private String suspenduePar;

    @Column(name = "suspendue_a", nullable = false)
    private Instant suspendueA;

    protected SuspensionDeServicesJpa() {
    }

    static SuspensionDeServicesJpa de(SuspensionDesServices suspension) {
        SuspensionDeServicesJpa ligne = new SuspensionDeServicesJpa();
        ligne.identifiant = suspension.identifiant();
        ligne.etablissement = suspension.etablissement().code();
        ligne.usagerId = suspension.usager().valeur();
        ligne.motif = suspension.motif().motif().valeur();
        ligne.precision = suspension.motif().precision().orElse(null);
        ligne.du = suspension.periode().du();
        ligne.au = suspension.periode().au().orElse(null);
        ligne.services = suspension.services().isEmpty() ? null : suspension.services().stream()
                .map(service -> service.valeur().toString()).sorted().collect(Collectors.joining(SEPARATEUR));
        ligne.suspenduePar = suspension.geste().par();
        ligne.suspendueA = suspension.geste().le();
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    SuspensionDesServices versDomaine(Optional<Reprise> reprise, List<UUID> suspendues, List<UUID> reprises) {
        Set<IdentifiantValeur> vises = services == null ? Set.of() : Arrays.stream(services.split(SEPARATEUR))
                .map(UUID::fromString).map(IdentifiantValeur::new).collect(Collectors.toSet());
        return new SuspensionDesServices(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usagerId), MotifDeChangement.de(new IdentifiantValeur(motif), precision),
                new SuspensionDesServices.Periode(du, Optional.ofNullable(au)), vises,
                new Geste(suspenduePar, suspendueA), reprise, suspendues, reprises);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
