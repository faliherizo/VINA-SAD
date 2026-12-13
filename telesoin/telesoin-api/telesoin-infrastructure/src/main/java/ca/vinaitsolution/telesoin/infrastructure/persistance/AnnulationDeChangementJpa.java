package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** L'annulation d'un changement de situation par son émetteur (ADR-0063, Liquibase 150), en ajout seul. */
@Entity
@Immutable
@Table(name = "annulation_de_changement")
public class AnnulationDeChangementJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "changement_id")
    private UUID changement;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "message_id", nullable = false)
    private UUID message;

    @Column(name = "source", length = 199, nullable = false)
    private String source;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected AnnulationDeChangementJpa() {
    }

    static AnnulationDeChangementJpa de(ChangementDeSituation annule) {
        ChangementDeSituation.Annulation annulation = annule.annulation().orElseThrow();
        AnnulationDeChangementJpa ligne = new AnnulationDeChangementJpa();
        ligne.changement = annule.identifiant();
        ligne.etablissement = annule.etablissement().code();
        ligne.usager = annule.usager().valeur();
        ligne.message = annulation.message();
        ligne.source = annulation.source();
        ligne.le = annulation.le();
        return ligne;
    }

    /** L'annulation, prise en acte si cette prise en acte est donnée. */
    ChangementDeSituation.Annulation versDomaine(PriseEnActeDAnnulationJpa acte) {
        return new ChangementDeSituation.Annulation(message, source, le,
                Optional.ofNullable(acte).map(PriseEnActeDAnnulationJpa::versDomaine));
    }

    @Override
    public UUID getId() {
        return changement;
    }
}
