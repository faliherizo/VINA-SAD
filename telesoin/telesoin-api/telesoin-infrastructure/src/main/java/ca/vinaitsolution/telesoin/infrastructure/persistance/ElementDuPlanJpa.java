package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un élément d'une version de plan (critères 4.2 et 4.11, Liquibase 077), à son rang, en ajout seul. La table porte
 * l'établissement et l'usager : la base la cloisonne.
 */
@Entity
@Immutable
@Table(name = "plan_intervention_element")
@IdClass(RangDansLaVersion.class)
public class ElementDuPlanJpa extends EntiteAIdentifiantAttribue<RangDansLaVersion> {

    @Id
    @Column(name = "version_id")
    private UUID versionId;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "element_cle", nullable = false)
    private UUID elementCle;

    @Column(name = "problematique", length = 1000, nullable = false)
    private String problematique;

    @Column(name = "probleme_sante_id")
    private UUID problemeSanteId;

    @Column(name = "objectif", length = 1000, nullable = false)
    private String objectif;

    @Column(name = "moyens", length = 2000, nullable = false)
    private String moyens;

    @Column(name = "echeance")
    private LocalDate echeance;

    @Column(name = "resultat_attendu", length = 1000)
    private String resultatAttendu;

    @Column(name = "resultat_atteint", length = 1000)
    private String resultatAtteint;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", length = 16, nullable = false)
    private EtatDeLElement etat;

    @Column(name = "motif_cessation", length = 500)
    private String motifCessation;

    protected ElementDuPlanJpa() {
    }

    static ElementDuPlanJpa de(LigneDeVersion ligne, int rang, ElementDuPlan element) {
        ElementDuPlan.Intention intention = element.intention();
        ElementDuPlan.Suivi suivi = element.suivi();
        ElementDuPlanJpa entite = new ElementDuPlanJpa();
        entite.versionId = ligne.version();
        entite.rang = rang;
        entite.etablissement = ligne.etablissement();
        entite.usagerId = ligne.usager();
        entite.elementCle = element.cle();
        entite.problematique = intention.problematique();
        entite.problemeSanteId = intention.problemeDeSante().orElse(null);
        entite.objectif = intention.objectif();
        entite.moyens = intention.moyens();
        entite.echeance = suivi.echeance().orElse(null);
        entite.resultatAttendu = suivi.resultats().attendu().orElse(null);
        entite.resultatAtteint = suivi.resultats().atteint().orElse(null);
        entite.etat = suivi.etat();
        entite.motifCessation = suivi.motifDeCessation().orElse(null);
        return entite;
    }

    UUID versionId() {
        return versionId;
    }

    UUID elementCle() {
        return elementCle;
    }

    ElementDuPlan versDomaine(List<Responsable> responsables) {
        return new ElementDuPlan(elementCle, new ElementDuPlan.Intention(problematique,
                Optional.ofNullable(problemeSanteId), objectif, moyens), responsables,
                new ElementDuPlan.Suivi(Optional.ofNullable(echeance), new ElementDuPlan.Resultats(
                        Optional.ofNullable(resultatAttendu), Optional.ofNullable(resultatAtteint)), etat,
                        Optional.ofNullable(motifCessation)));
    }

    @Override
    public RangDansLaVersion getId() {
        return new RangDansLaVersion(versionId, rang);
    }
}
