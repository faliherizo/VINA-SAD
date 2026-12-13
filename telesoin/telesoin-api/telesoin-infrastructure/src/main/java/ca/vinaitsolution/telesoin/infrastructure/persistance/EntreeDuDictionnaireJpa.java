package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La fiche d'une valeur au dictionnaire des interventions et des services (critère 11.4, Liquibase 081). Seule sa
 * définition se réécrit; son type et sa valeur restent ceux de sa première inscription.
 */
@Entity
@Table(name = "dictionnaire_entree")
public class EntreeDuDictionnaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "type_referentiel", length = 60, nullable = false, updatable = false)
    private String typeReferentiel;

    @Column(name = "valeur_id", nullable = false, updatable = false)
    private UUID valeurId;

    @Column(name = "definition", length = 2000, nullable = false)
    private String definition;

    @Column(name = "unite_valeur_id")
    private UUID uniteValeurId;

    @Column(name = "duree_normee_minutes")
    private Integer dureeNormeeMinutes;

    @Column(name = "valide_du", nullable = false)
    private LocalDate valideDu;

    @Column(name = "valide_au")
    private LocalDate valideAu;

    @Column(name = "modifiee_par", length = 128, nullable = false)
    private String modifieePar;

    @Column(name = "modifiee_a", nullable = false)
    private Instant modifieeA;

    protected EntreeDuDictionnaireJpa() {
    }

    static EntreeDuDictionnaireJpa de(EntreeDuDictionnaire entree) {
        EntreeDuDictionnaireJpa ligne = new EntreeDuDictionnaireJpa();
        ligne.identifiant = entree.identifiant();
        ligne.etablissement = entree.etablissement().code();
        ligne.typeReferentiel = entree.typeReferentiel();
        ligne.valeurId = entree.valeur().valeur();
        ligne.definir(entree);
        return ligne;
    }

    /** La définition, sa validité et sa dernière modification, telles que la fiche les dit maintenant. */
    void definir(EntreeDuDictionnaire entree) {
        EntreeDuDictionnaire.Definition nouvelle = entree.definition();
        this.definition = nouvelle.texte();
        this.uniteValeurId = nouvelle.uniteEventuelle().map(IdentifiantValeur::valeur).orElse(null);
        this.dureeNormeeMinutes = nouvelle.dureeNormeeMinutes();
        this.valideDu = nouvelle.validite().du();
        this.valideAu = nouvelle.validite().au();
        this.modifieePar = entree.modifieePar();
        this.modifieeA = entree.modifieeA();
    }

    EntreeDuDictionnaire versDomaine(List<Correspondance> correspondances) {
        return new EntreeDuDictionnaire(identifiant, new IdentifiantEtablissement(etablissement), typeReferentiel,
                new IdentifiantValeur(valeurId), new EntreeDuDictionnaire.Definition(definition,
                uniteValeurId == null ? null : new IdentifiantValeur(uniteValeurId), dureeNormeeMinutes,
                new PeriodeDeValidite(valideDu, valideAu)), correspondances, modifieePar, modifieeA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
