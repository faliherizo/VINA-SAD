package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.tournee.IssueDeLOperation;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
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
 * Une saisie de terrain reçue, au journal des opérations (critère 6.9; ADR-0050, Liquibase 094, 125), en ajout seul :
 * elle s'inscrit une fois par intervenant et par identifiant client — la contrainte d'unicité de la base le garantit
 * même entre deux requêtes simultanées —, et ne s'y modifie jamais.
 */
@Entity
@Immutable
@Table(name = "operation_de_terrain")
public class OperationDeTerrainJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "intervenant", length = 128, nullable = false)
    private String intervenant;

    @Column(name = "identifiant_client", nullable = false)
    private UUID identifiantClient;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 32, nullable = false)
    private NatureDOperation nature;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "version_attendue", nullable = false)
    private int versionAttendue;

    @Column(name = "saisie_a", nullable = false)
    private Instant saisieA;

    @Column(name = "usager_id")
    private UUID usager;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 16, nullable = false)
    private IssueDeLOperation issue;

    @Column(name = "motif", length = 1000)
    private String motif;

    @Column(name = "tache_id")
    private UUID tache;

    @Column(name = "contenu", length = 5000)
    private String contenu;

    @Column(name = "saisie_rejouable")
    private String saisieRejouable;

    @Column(name = "recue_a", nullable = false)
    private Instant recueA;

    protected OperationDeTerrainJpa() {
    }

    static OperationDeTerrainJpa de(OperationRecue recue) {
        OperationDeTerrain operation = recue.operation();
        OperationRecue.Issue sonIssue = recue.issue();
        OperationDeTerrainJpa ligne = new OperationDeTerrainJpa();
        ligne.identifiant = recue.identifiant();
        ligne.etablissement = recue.emetteur().etablissement().code();
        ligne.intervenant = recue.emetteur().intervenant();
        ligne.identifiantClient = operation.identifiantClient();
        ligne.nature = operation.nature();
        ligne.occurrence = operation.occurrence();
        ligne.versionAttendue = operation.versionAttendue();
        ligne.saisieA = operation.saisieA();
        ligne.usager = recue.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.issue = sonIssue.nature();
        ligne.motif = sonIssue.motif().orElse(null);
        ligne.tache = sonIssue.tache().orElse(null);
        ligne.contenu = sonIssue.contenu().orElse(null);
        ligne.saisieRejouable = sonIssue.rejouable().orElse(null);
        ligne.recueA = recue.recueA();
        return ligne;
    }

    /** La saisie relue telle qu'elle a été inscrite; la réconciliation la relit aussi (ADR-0084). */
    OperationRecue versDomaine() {
        return new OperationRecue(identifiant, new OperationRecue.Emetteur(new IdentifiantEtablissement(etablissement),
                intervenant), new OperationDeTerrain(identifiantClient, nature, occurrence, versionAttendue, saisieA),
                Optional.ofNullable(usager).map(IdentifiantUsager::new), new OperationRecue.Issue(issue,
                Optional.ofNullable(motif), Optional.ofNullable(tache), Optional.ofNullable(contenu),
                Optional.ofNullable(saisieRejouable)), recueA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
