package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le rapport d'exécution d'une épuration (Liquibase 082; ADR-0036), en ajout seul : un seul par proposition. */
@Entity
@Immutable
@Table(name = "rapport_d_epuration")
public class RapportDEpurationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "proposition")
    private UUID proposition;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "executee_par", length = 128, nullable = false)
    private String executeePar;

    @Column(name = "debut", nullable = false)
    private Instant debut;

    @Column(name = "fin", nullable = false)
    private Instant fin;

    protected RapportDEpurationJpa() {
    }

    static RapportDEpurationJpa de(RapportDEpuration rapport) {
        RapportDEpurationJpa ligne = new RapportDEpurationJpa();
        ligne.proposition = rapport.proposition();
        ligne.etablissement = rapport.etablissement().code();
        ligne.executeePar = rapport.executeePar();
        ligne.debut = rapport.debut();
        ligne.fin = rapport.fin();
        return ligne;
    }

    RapportDEpuration versDomaine(List<RapportDEpuration.Resultat> resultats) {
        return new RapportDEpuration(proposition, new IdentifiantEtablissement(etablissement), executeePar, debut, fin,
                resultats);
    }

    @Override
    public UUID getId() {
        return proposition;
    }
}
