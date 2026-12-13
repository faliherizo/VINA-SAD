package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** La remise du paquet de fin de contrat (FONC-S05, Liquibase 049), en ajout seul : une seule par établissement. */
@Entity
@Immutable
@Table(name = "remise_de_fin_de_contrat")
public class RemiseDeFinDeContratJpa extends EntiteAIdentifiantAttribue<String> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "paquet", nullable = false)
    private UUID paquet;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "remise_a", nullable = false)
    private Instant remiseA;

    @Column(name = "remise_par", length = 128, nullable = false)
    private String remisePar;

    @Column(name = "moyen", length = 200, nullable = false)
    private String moyen;

    protected RemiseDeFinDeContratJpa() {
    }

    static RemiseDeFinDeContratJpa de(String etablissement, RemiseDeFinDeContrat remise) {
        RemiseDeFinDeContratJpa ligne = new RemiseDeFinDeContratJpa();
        ligne.etablissement = etablissement;
        ligne.paquet = remise.paquet();
        ligne.empreinte = remise.empreinte().valeur();
        ligne.remiseA = remise.remiseA();
        ligne.remisePar = remise.remisePar();
        ligne.moyen = remise.moyen();
        return ligne;
    }

    RemiseDeFinDeContrat versDomaine() {
        return new RemiseDeFinDeContrat(paquet, new Empreinte(empreinte), remiseA, remisePar, moyen);
    }

    @Override
    public String getId() {
        return etablissement;
    }
}
