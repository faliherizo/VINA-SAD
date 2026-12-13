package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version publiée du cycle de vie d'un objet (DYN-08, Liquibase 048), en ajout seul : la base refuse toute
 * modification ou suppression. Ses états et ses transitions sont dans leurs propres tables, rangés.
 */
@Entity
@Immutable
@Table(name = "cycle_de_vie_version")
public class VersionDeCycleDeVieJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "objet", length = 40, nullable = false)
    private String objet;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "etat_initial", length = 40, nullable = false)
    private String etatInitial;

    @Column(name = "publie_par", length = 128, nullable = false)
    private String publiePar;

    @Column(name = "publie_a", nullable = false)
    private Instant publieA;

    protected VersionDeCycleDeVieJpa() {
    }

    static VersionDeCycleDeVieJpa de(UUID id, IdentifiantEtablissement etablissement,
                                     DefinitionDeCycleDeVie definition) {
        VersionDeCycleDeVieJpa ligne = new VersionDeCycleDeVieJpa();
        ligne.id = id;
        ligne.etablissement = etablissement.code();
        ligne.objet = definition.objet();
        ligne.version = definition.version();
        ligne.etatInitial = definition.contenu().etatInitial();
        ligne.publiePar = definition.publiePar();
        ligne.publieA = definition.publieA();
        return ligne;
    }

    DefinitionDeCycleDeVie versDomaine(List<EtatDuCycle> etats, List<TransitionDuCycle> transitions) {
        return new DefinitionDeCycleDeVie(objet, version, new DefinitionDeCycleDeVie.Contenu(etatInitial, etats,
                transitions), publiePar, publieA);
    }

    @Override
    public UUID getId() {
        return id;
    }
}
