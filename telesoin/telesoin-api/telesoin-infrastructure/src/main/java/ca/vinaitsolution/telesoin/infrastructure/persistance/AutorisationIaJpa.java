package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CategorieDeRenseignements;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.EcritDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriquesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TermesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Une autorisation d'utiliser l'IA (FONC-S13); jamais modifiée — ses décisions s'ajoutent à part. */
@Entity
@Table(name = "autorisation_ia")
public class AutorisationIaJpa {

    private static final int TEXTE = 4000;

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "reference", length = 200, nullable = false, updatable = false)
    private String reference;

    @Column(name = "date_ecrit", nullable = false, updatable = false)
    private LocalDate dateEcrit;

    @Column(name = "valide_du", nullable = false, updatable = false)
    private LocalDate valideDu;

    @Column(name = "valide_au", updatable = false)
    private LocalDate valideAu;

    @Column(name = "nature_et_finalites", length = TEXTE, nullable = false, updatable = false)
    private String natureEtFinalites;

    @Column(name = "types_de_donnees", length = TEXTE, nullable = false, updatable = false)
    private String typesDeDonnees;

    /* Les noms d'énumération, séparés par des virgules : trois valeurs au plus, lues ensemble. */
    @Column(name = "categories", length = 100, nullable = false, updatable = false)
    private String categories;

    @Column(name = "mesures", length = TEXTE, nullable = false, updatable = false)
    private String mesures;

    @Column(name = "tiers", length = TEXTE, nullable = false, updatable = false)
    private String tiers;

    @Column(name = "lieu_de_traitement", length = TEXTE, nullable = false, updatable = false)
    private String lieuDeTraitement;

    @Column(name = "conditions", length = TEXTE, updatable = false)
    private String conditions;

    @Column(name = "inscrite_par", length = 128, nullable = false, updatable = false)
    private String inscritePar;

    @Column(name = "inscrite_a", nullable = false, updatable = false)
    private Instant inscriteA;

    protected AutorisationIaJpa() {
    }

    AutorisationIaJpa(String etablissement, AutorisationIa autorisation) {
        TermesDeLAutorisationIa termes = autorisation.termes();
        RubriquesDeLAutorisationIa rubriques = termes.rubriques();
        this.identifiant = autorisation.identifiant();
        this.etablissement = etablissement;
        this.reference = termes.ecrit().reference();
        this.dateEcrit = termes.ecrit().date();
        this.valideDu = termes.periode().du();
        this.valideAu = termes.periode().fin().orElse(null);
        this.natureEtFinalites = rubriques.natureEtFinalites();
        this.typesDeDonnees = rubriques.typesDeDonnees();
        this.categories = rubriques.categories().stream().map(Enum::name).collect(Collectors.joining(","));
        this.mesures = rubriques.mesures();
        this.tiers = rubriques.tiers();
        this.lieuDeTraitement = rubriques.lieuDeTraitement();
        this.conditions = termes.conditionsInitiales().orElse(null);
        this.inscritePar = autorisation.inscription().auteur();
        this.inscriteA = autorisation.inscription().a();
    }

    UUID identifiant() {
        return identifiant;
    }

    AutorisationIa versDomaine(List<DecisionDeLOrganisme> decisions) {
        return new AutorisationIa(identifiant, new TermesDeLAutorisationIa(
                new EcritDeLOrganisme(reference, dateEcrit), new PeriodeDeValidite(valideDu, valideAu),
                new RubriquesDeLAutorisationIa(natureEtFinalites, typesDeDonnees, categories(), mesures, tiers,
                        lieuDeTraitement), conditions),
                new TraceDeSaisie(inscritePar, inscriteA), decisions);
    }

    private Set<CategorieDeRenseignements> categories() {
        Set<CategorieDeRenseignements> lues = EnumSet.noneOf(CategorieDeRenseignements.class);
        Arrays.stream(categories.split(",")).filter(nom -> !nom.isBlank())
                .forEach(nom -> lues.add(CategorieDeRenseignements.valueOf(nom)));
        return lues;
    }
}
