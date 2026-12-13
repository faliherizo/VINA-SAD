package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReception;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * L'accusé de réception du paquet de fin de contrat (FONC-S05, Liquibase 049), en ajout seul : un seul par
 * établissement.
 */
@Entity
@Immutable
@Table(name = "accuse_de_fin_de_contrat")
public class AccuseDeFinDeContratJpa extends EntiteAIdentifiantAttribue<String> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "accuse_a", nullable = false)
    private Instant accuseA;

    @Column(name = "signataire", length = 128, nullable = false)
    private String signataire;

    @Column(name = "fonction", length = 128, nullable = false)
    private String fonction;

    protected AccuseDeFinDeContratJpa() {
    }

    static AccuseDeFinDeContratJpa de(String etablissement, AccuseDeReception accuse) {
        AccuseDeFinDeContratJpa ligne = new AccuseDeFinDeContratJpa();
        ligne.etablissement = etablissement;
        ligne.accuseA = accuse.accuseA();
        ligne.signataire = accuse.signataire();
        ligne.fonction = accuse.fonction();
        return ligne;
    }

    AccuseDeReception versDomaine() {
        return new AccuseDeReception(accuseA, signataire, fonction);
    }

    @Override
    public String getId() {
        return etablissement;
    }
}
