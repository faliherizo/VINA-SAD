package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un conflit qu'un déplacement a accepté ou levé, à son rang dans l'ordre du contrôle, avec son intervenant
 * (Liquibase 241, ADR-0184), en ajout seul avec son déplacement.
 */
@Entity
@Immutable
@Table(name = "conflit_accepte_au_deplacement")
public class ConflitAccepteAuDeplacementJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "deplacement_id", nullable = false)
    private UUID deplacement;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "intervenant", length = 128, nullable = false)
    private String intervenant;

    @Embedded
    private ConflitAccepteEnBase conflit;

    protected ConflitAccepteAuDeplacementJpa() {
    }

    /** Le conflit que ce déplacement a accepté, à son rang dans l'ordre du contrôle. */
    static ConflitAccepteAuDeplacementJpa de(UUID identifiant, DeplacementDOccurrenceJpa deplacement, int rang,
                                             Conflit accepte) {
        ConflitAccepteAuDeplacementJpa ligne = new ConflitAccepteAuDeplacementJpa();
        ligne.identifiant = identifiant;
        ligne.deplacement = deplacement.identifiant();
        ligne.etablissement = deplacement.etablissement();
        ligne.usager = deplacement.usager();
        ligne.rang = rang;
        ligne.intervenant = accepte.intervenant();
        ligne.conflit = ConflitAccepteEnBase.de(accepte);
        return ligne;
    }

    UUID deplacement() {
        return deplacement;
    }

    Conflit versDomaine() {
        return conflit.versDomaine(intervenant);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
