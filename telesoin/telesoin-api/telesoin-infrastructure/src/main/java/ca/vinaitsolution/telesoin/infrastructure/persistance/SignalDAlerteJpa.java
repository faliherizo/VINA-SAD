package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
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
 * Un signal d'Alertmanager consigné au registre des incidents (Liquibase 140, ADR-0100), en ajout seul. Table de la
 * plateforme : ni établissement, ni cloisonnement. L'unicité (empreinte, début, état) écarte une notification répétée;
 * la clé primaire est tirée au hasard. L'entité n'est que lue : l'inscription passe par
 * {@link SignauxDAlerteRepository#consigner}.
 */
@Entity
@Immutable
@Table(name = "signal_d_alerte")
public class SignalDAlerteJpa {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "alerte", length = 128, nullable = false)
    private String alerte;

    @Enumerated(EnumType.STRING)
    @Column(name = "gravite", length = 16, nullable = false)
    private GraviteDIncident gravite;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", length = 16, nullable = false)
    private EtatDuSignal etat;

    @Column(name = "resume", length = 1000, nullable = false)
    private String resume;

    @Column(name = "debut_a", nullable = false)
    private Instant debutA;

    @Column(name = "retabli_a")
    private Instant retabliA;

    @Column(name = "recu_a", nullable = false)
    private Instant recuA;

    protected SignalDAlerteJpa() {
    }

    SignalDAlerte versDomaine() {
        return new SignalDAlerte(new EmpreinteDAlerte(empreinte), alerte, gravite, etat, resume, debutA,
                Optional.ofNullable(retabliA), recuA);
    }
}
