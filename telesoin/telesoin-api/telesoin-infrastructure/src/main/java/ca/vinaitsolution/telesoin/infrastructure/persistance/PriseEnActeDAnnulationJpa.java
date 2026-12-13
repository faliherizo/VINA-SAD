package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** La prise en acte, par l'équipe, de l'annulation d'un changement de situation (Liquibase 150), en ajout seul. */
@Entity
@Immutable
@Table(name = "prise_en_acte_d_annulation")
public class PriseEnActeDAnnulationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "changement_id")
    private UUID changement;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected PriseEnActeDAnnulationJpa() {
    }

    static PriseEnActeDAnnulationJpa de(ChangementDeSituation pris) {
        ChangementDeSituation.PriseEnActe acte = pris.annulation().orElseThrow().acte().orElseThrow();
        PriseEnActeDAnnulationJpa ligne = new PriseEnActeDAnnulationJpa();
        ligne.changement = pris.identifiant();
        ligne.etablissement = pris.etablissement().code();
        ligne.usager = pris.usager().valeur();
        ligne.motif = acte.motif();
        ligne.par = acte.par();
        ligne.le = acte.le();
        return ligne;
    }

    ChangementDeSituation.PriseEnActe versDomaine() {
        return new ChangementDeSituation.PriseEnActe(motif, par, le);
    }

    @Override
    public UUID getId() {
        return changement;
    }
}
