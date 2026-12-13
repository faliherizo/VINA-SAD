package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.PersonneRessource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OptimisticLockType;
import org.hibernate.annotations.OptimisticLocking;

/**
 * L'en-tête de la fiche SAD d'un usager (critères 3.2 et 3.3, Liquibase 073) et sa version.
 *
 * <p>La version n'est pas un {@code @Version} d'Hibernate : c'est le domaine qui la compte, une révision à la fois, et
 * une révision qui ne touche que les listes de la fiche doit l'avancer quand même. Le verrou optimiste porte donc sur
 * les colonnes modifiées ({@link OptimisticLockType#DIRTY}) : la version change à chaque révision, si bien que la mise
 * à jour ne vaut que pour la ligne restée à la version lue — une révision concurrente ne touche aucune ligne, et
 * Hibernate le signale.
 */
@Entity
@Table(name = "fiche_usager")
@DynamicUpdate
@OptimisticLocking(type = OptimisticLockType.DIRTY)
public class FicheUsagerJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "numero_dossier", length = 32)
    private String numeroDossier;

    @Column(name = "langue_valeur_id")
    private UUID langue;

    @Column(name = "preferences", length = 1000)
    private String preferences;

    protected FicheUsagerJpa() {
    }

    static FicheUsagerJpa de(FicheUsager fiche) {
        FicheUsagerJpa ligne = new FicheUsagerJpa();
        ligne.usagerId = fiche.usager().valeur();
        ligne.etablissement = fiche.etablissement().code();
        ligne.reviser(fiche);
        return ligne;
    }

    /** Porte la fiche révisée : sa version et son en-tête. */
    void reviser(FicheUsager fiche) {
        ContenuDeLaFiche contenu = fiche.contenu();
        version = fiche.version();
        numeroDossier = contenu.numeroDeDossier().orElse(null);
        langue = contenu.langue().map(IdentifiantValeur::valeur).orElse(null);
        preferences = contenu.preferences().orElse(null);
    }

    /** Vrai si la fiche en base est celle que la révision suppose : la version qui la précède. */
    boolean precede(FicheUsager revisee) {
        return version == revisee.version() - 1;
    }

    FicheUsager versDomaine(List<AdresseDeLUsager> adresses, List<PersonneRessource> personnes,
                            List<IdentifiantSource> identifiants) {
        return new FicheUsager(new IdentifiantUsager(usagerId), new IdentifiantEtablissement(etablissement), version,
                new ContenuDeLaFiche(Optional.ofNullable(numeroDossier),
                        Optional.ofNullable(langue).map(IdentifiantValeur::new), Optional.ofNullable(preferences),
                        adresses, personnes, identifiants));
    }

    UUID usager() {
        return usagerId;
    }

    @Override
    public UUID getId() {
        return usagerId;
    }
}
