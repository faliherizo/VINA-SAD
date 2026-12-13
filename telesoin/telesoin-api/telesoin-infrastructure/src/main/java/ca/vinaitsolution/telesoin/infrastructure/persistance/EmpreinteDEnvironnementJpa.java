package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * L'empreinte d'environnement de la base (Liquibase 126; ADR-0086) : une seule ligne, posée par la migration en attente
 * de sa nature, estampillée une fois par une mise à jour conditionnelle ({@link EmpreintesDEnvironnementRepository}).
 * L'entité ne s'écrit jamais elle-même.
 */
@Entity
@Table(name = "empreinte_d_environnement")
public class EmpreinteDEnvironnementJpa {

    @Id
    @Column(name = "seule")
    private Boolean seule;

    @Column(name = "nature", length = 16)
    private String nature;

    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "estampillee_le")
    private Instant estampilleeLe;

    @Column(name = "origine", length = 500)
    private String origine;

    protected EmpreinteDEnvironnementJpa() {
    }

    /** L'empreinte inscrite, ou rien si la ligne attend encore la sienne. */
    Optional<EmpreinteDEnvironnement> versDomaine() {
        if (nature == null) {
            return Optional.empty();
        }
        return Optional.of(new EmpreinteDEnvironnement(NatureDEnvironnement.valueOf(nature), identifiant,
                estampilleeLe, origine));
    }
}
