package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** Contrat d'un établissement (DYN-SA-01, DYN-SA-08). */
@Entity
@Table(name = "contrat_etablissement")
public class ContratEtablissementJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "lot", length = 40, nullable = false)
    private String lot;

    @Column(name = "debut", nullable = false)
    private LocalDate debut;

    @Column(name = "fin", nullable = false)
    private LocalDate fin;

    @Column(name = "options_prevues", nullable = false)
    private int optionsPrevues;

    @Column(name = "options_exercees", nullable = false)
    private int optionsExercees;

    @Column(name = "plafond_de_licences")
    private Integer plafondDeLicences;

    @Column(name = "seuil_d_alerte", nullable = false)
    private int seuilDAlerte;

    @Column(name = "region_d_hebergement", length = 120, nullable = false)
    private String regionDHebergement;

    protected ContratEtablissementJpa() {
    }

    ContratEtablissementJpa(String etablissement) {
        this.etablissement = etablissement;
    }

    String etablissement() { return etablissement; }
    String lot() { return lot; }
    LocalDate debut() { return debut; }
    LocalDate fin() { return fin; }
    int optionsPrevues() { return optionsPrevues; }
    int optionsExercees() { return optionsExercees; }
    Integer plafondDeLicences() { return plafondDeLicences; }
    int seuilDAlerte() { return seuilDAlerte; }
    String regionDHebergement() { return regionDHebergement; }

    void actualiser(ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence contrat) {
        this.lot = contrat.lot();
        this.debut = contrat.debut();
        this.fin = contrat.fin();
        this.optionsPrevues = contrat.optionsPrevues();
        this.optionsExercees = contrat.optionsExercees();
        this.plafondDeLicences = contrat.plafondDeLicences();
        this.seuilDAlerte = contrat.seuilDAlerte();
        this.regionDHebergement = contrat.regionDHebergement();
    }
}
