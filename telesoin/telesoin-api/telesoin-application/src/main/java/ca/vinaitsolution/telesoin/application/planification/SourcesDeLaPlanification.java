package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibilitesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.PermissionsDesIntervenants;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesExigeantDeuxIntervenants;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Ce que lisent les cas d'utilisation de la planification (ADR-0040), regroupé pour garder des signatures
 * courtes : interventions et compétences, la structure (équipes), les référentiels, le calendrier de
 * l'établissement — instant, jour civil et fuseau — et la source des identifiants, injectés pour que les
 * essais soient déterministes.
 *
 * @param controles ce que l'assignation consulte ailleurs : disponibilités (lot E1), permissions, règle
 * @param dossiers  l'usager, sa portée, et ce à quoi une intervention se rattache (lots C1 et D1)
 */
public record SourcesDeLaPlanification(DepotInterventionsPlanifiees interventions,
                                       DepotCompetencesDesIntervenants competences, DepotOrganisation organisation,
                                       ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier,
                                       Supplier<UUID> identifiants, Controles controles, Dossiers dossiers) {

    /**
     * Les lectures que fait le contrôle d'une assignation (critère 5.3).
     *
     * @param regles     la gravité de chaque conflit, au lieu de l'équipe de chaque occurrence (paramètres du module,
     *                   US-613)
     * @param exigences  les consignes de sécurité de ses usagers qui exigent deux intervenants (critère 3.5,
     *                   ADR-0055), lues en une fois par le port du module « usager »
     * @param reglesDeTravail les seuils de travail du lieu de chaque occurrence (US-583)
     */
    public record Controles(DisponibilitesDesIntervenants disponibilites, PermissionsDesIntervenants permissions,
                            RegleDesConflitsEnVigueur regles,
                            ConsignesExigeantDeuxIntervenants exigences, ReglesDeTravailEnVigueur reglesDeTravail) {

        public Controles {
            reglesDeTravail = reglesDeTravail == null ? ReglesDeTravailEnVigueur.aucune() : reglesDeTravail;
        }

        /** Des contrôles sans règle de travail, et une même règle des conflits pour tout l'établissement. */
        public Controles(DisponibilitesDesIntervenants disponibilites, PermissionsDesIntervenants permissions,
                         Function<IdentifiantEtablissement, RegleDesConflits> regles,
                         ConsignesExigeantDeuxIntervenants exigences) {
            this(disponibilites, permissions, regles == null ? null : RegleDesConflitsEnVigueur.partout(regles),
                    exigences, ReglesDeTravailEnVigueur.aucune());
        }
    }

    /**
     * L'usager d'une intervention, la portée d'équipe sur son dossier, sa demande et son plan.
     *
     * @param consignes les consignes de sécurité en vigueur de ses usagers, signalées à l'agenda (critère 3.5,
     *                  ADR-0051), lues en une fois par le port du module « usager »
     * @param milieux   le milieu de vie de l'usager au jour d'une intervention, d'où vient le lieu par défaut
     *                  (addenda 1, Q15; ADR-0172), lu par le port du module « usager »
     */
    public record Dossiers(DepotUsagers usagers, PorteeDAccesAuDossier portee,
                           RattachementsDeLUsager rattachements, ConsignesEnVigueur consignes,
                           MilieuxDeVieEnVigueur milieux) {
    }
}
