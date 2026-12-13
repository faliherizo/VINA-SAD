package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.NatureDuFil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un fil d'échanges entre intervenants (addenda 1, Q35; ADR-0182, Liquibase 224), en ajout seul : un par équipe au
 * plus ({@code uq_fil_d_echange_equipe}). Il ne s'écrit que par {@link FilsDEchangeRepository#creer}.
 */
@Entity
@Immutable
@Table(name = "fil_d_echange")
public class FilDEchangeJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "nature", length = 16, nullable = false)
    private String nature;

    @Column(name = "nom", length = 80)
    private String nom;

    @Column(name = "equipe_id")
    private UUID equipe;

    @Column(name = "cree_par", length = 128, nullable = false)
    private String creePar;

    @Column(name = "cree_le", nullable = false)
    private Instant creeLe;

    protected FilDEchangeJpa() {
    }

    UUID identifiant() {
        return identifiant;
    }

    Fil.Etat etat() {
        return new Fil.Etat(identifiant, new IdentifiantEtablissement(etablissement), NatureDuFil.valueOf(nature), nom,
                Optional.ofNullable(equipe).map(IdentifiantEquipe::new), creePar, creeLe);
    }
}
