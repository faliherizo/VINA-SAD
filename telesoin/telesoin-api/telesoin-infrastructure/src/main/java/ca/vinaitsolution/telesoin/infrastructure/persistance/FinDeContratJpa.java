package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReception;
import ca.vinaitsolution.telesoin.domain.donnees.EngagementDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.hibernate.annotations.Immutable;

/**
 * L'engagement de la fin de contrat d'un établissement (FONC-S05, Liquibase 049), en ajout seul : un seul par
 * établissement (clé primaire). La remise et l'accusé de réception s'y ajoutent, chacun dans sa table.
 */
@Entity
@Immutable
@Table(name = "fin_de_contrat")
public class FinDeContratJpa extends EntiteAIdentifiantAttribue<String> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "engagee_a", nullable = false)
    private Instant engageeA;

    @Column(name = "engagee_par", length = 128, nullable = false)
    private String engageePar;

    @Column(name = "expiration", nullable = false)
    private LocalDate expiration;

    @Column(name = "echeance", nullable = false)
    private LocalDate echeance;

    protected FinDeContratJpa() {
    }

    static FinDeContratJpa de(FinDeContrat fin) {
        EngagementDeFinDeContrat engagement = fin.engagement();
        FinDeContratJpa ligne = new FinDeContratJpa();
        ligne.etablissement = fin.etablissement().code();
        ligne.engageeA = engagement.engageeA();
        ligne.engageePar = engagement.engageePar();
        ligne.expiration = engagement.expiration();
        ligne.echeance = engagement.echeance();
        return ligne;
    }

    FinDeContrat versDomaine(Optional<RemiseDeFinDeContrat> remise, Optional<AccuseDeReception> accuse) {
        return new FinDeContrat(new IdentifiantEtablissement(etablissement),
                new EngagementDeFinDeContrat(engageeA, engageePar, expiration, echeance), remise, accuse);
    }

    @Override
    public String getId() {
        return etablissement;
    }
}
