package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plans d'intervention et leurs versions (critères 4.2 et 4.11, Liquibase 077), en ajout seul : ce port
 * n'offre ni modification ni suppression, et la base les refuse hors d'une destruction sur instruction.
 * Chaque lecture est bornée à l'établissement.
 */
public interface DepotPlansDIntervention {

    /** Enregistre un plan nouvellement ouvert, avec sa première version. */
    void ouvrir(PlanDIntervention plan);

    /**
     * Ajoute une version à un plan existant. Deux révisions concurrentes qui prétendraient au même numéro
     * ne passent pas toutes deux : la seconde est refusée.
     */
    void ajouterVersion(PlanDIntervention plan, VersionDuPlan version);

    Optional<PlanDIntervention> parIdentifiant(IdentifiantEtablissement etablissement, UUID plan);

    /** Les plans de l'usager, avec toutes leurs versions. */
    List<PlanDIntervention> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager);

    /**
     * Les usagers dont un plan confie, dans sa dernière version, un élément actif à ce compte (critère 5.12) :
     * ceux qu'un transfert de toute la charge de l'intervenant doit relire. Chacun une fois, dans un ordre stable.
     */
    List<IdentifiantUsager> usagersConfiesA(IdentifiantEtablissement etablissement, String compte);
}
