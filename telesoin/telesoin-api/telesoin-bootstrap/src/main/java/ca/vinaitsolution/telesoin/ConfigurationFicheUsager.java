package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.usager.AfficherLeNam;
import ca.vinaitsolution.telesoin.application.usager.ConsignesEnVigueurDeLaFiche;
import ca.vinaitsolution.telesoin.application.usager.ConsignesExigeantDeuxIntervenantsDeLaFiche;
import ca.vinaitsolution.telesoin.application.usager.GererLaFicheUsager;
import ca.vinaitsolution.telesoin.application.usager.GererLeMilieuDeVie;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.application.usager.GererLeFormatRsipa;
import ca.vinaitsolution.telesoin.application.usager.GererLesHeuresAutorisees;
import ca.vinaitsolution.telesoin.application.usager.ImporterLesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.application.usager.MilieuxDeVieEnVigueurDeLaFiche;
import ca.vinaitsolution.telesoin.application.usager.GererLesConsignesDeSecurite;
import ca.vinaitsolution.telesoin.application.usager.RechercherDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesExigeantDeuxIntervenants;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fiche usager SAD (lot B1 : critères 3.2 à 3.5 du Devis, ADR-0026) : fiche synthèse et son
 * historique, recherche multicritère, consignes de sécurité, milieu de vie (ADR-0172), heures autorisées en
 * allocation directe (ADR-0174), évaluations du RSIPA lues d'un fichier CSV (ADR-0177).
 */
@Configuration
public class ConfigurationFicheUsager {

    @Bean
    public GererLaFicheUsager gererLaFicheUsager(DepotUsagers usagers, DepotFichesUsager fiches,
                                                 DepotHistoriqueDeLaFiche historique,
                                                 ConsulterLesReferentiels referentiels,
                                                 CalendrierDesEtablissements calendrier) {
        return new GererLaFicheUsager(usagers, fiches, historique, referentiels, calendrier);
    }

    /** Les proches déjà connus de l'établissement, proposés à l'inscription d'une personne-ressource (US-603). */
    @Bean
    public ca.vinaitsolution.telesoin.application.usager.ProchesConnus prochesConnus(
            ca.vinaitsolution.telesoin.domain.identite.DepotComptes comptes) {
        return new ca.vinaitsolution.telesoin.application.usager.ProchesConnus(comptes);
    }

    /** Le NAM entier affiché sur demande, geste consigné au journal (maquette E05, Q-E05-2; ADR-0181, note 3). */
    @Bean
    public AfficherLeNam afficherLeNam(DepotUsagers usagers) {
        return new AfficherLeNam(usagers);
    }

    @Bean
    public ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers gererLesDoublonsDUsagers(
            ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers doublons, DepotUsagers usagers,
            java.time.Clock horloge, ca.vinaitsolution.telesoin.application.usager.ConsequencesDeLaFusion consequences,
            ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique transaction) {
        // US-647 : les conséquences d'une fusion sur les accès, dans la transaction de la décision.
        return new ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers(doublons, usagers, horloge,
                new ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers.Suites(consequences,
                        transaction::executer));
    }

    /** Critère 19.7, US-637 (ADR-0243) : la présentation des dossiers fusionnés, paramètre de l'établissement. */
    @Bean
    public ca.vinaitsolution.telesoin.application.usager.PresentationsDesFusions presentationsDesFusions(
            ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement parametres) {
        return new ca.vinaitsolution.telesoin.application.usager.PresentationDesFusionsParParametre(parametres);
    }

    /** Critère 19.7, US-637 (ADR-0243) : la redirection d'un dossier versé, ou la vue regroupée du dossier conservé. */
    @Bean
    public ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier consulterLaFusionDuDossier(
            ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers doublons, DepotUsagers usagers,
            DepotFichesUsager fiches, ConsulterLesReferentiels referentiels,
            ca.vinaitsolution.telesoin.application.usager.PresentationsDesFusions presentations,
            ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique chronologie) {
        return new ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier(
                new ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier.Sources(doublons,
                        usagers, fiches, referentiels), presentations, chronologie);
    }

    @Bean
    public ca.vinaitsolution.telesoin.application.usager.OuvrirLeDossierEnContexte ouvrirLeDossierEnContexte(
            DepotUsagers usagers) {
        return new ca.vinaitsolution.telesoin.application.usager.OuvrirLeDossierEnContexte(usagers);
    }

    @Bean
    public RechercherDesUsagers rechercherDesUsagers(DepotUsagers usagers, DepotFichesUsager fiches) {
        return new RechercherDesUsagers(usagers, fiches);
    }

    @Bean
    public GererLesConsignesDeSecurite gererLesConsignesDeSecurite(DepotUsagers usagers,
                                                                   DepotConsignesDeSecurite consignes,
                                                                   ConsulterLesReferentiels referentiels,
                                                                   CalendrierDesEtablissements calendrier) {
        return new GererLesConsignesDeSecurite(usagers, consignes, referentiels, calendrier, UUID::randomUUID);
    }

    /** Les consignes en vigueur, offertes à l'agenda et au suivi des interventions (critère 3.5, ADR-0051). */
    @Bean
    public ConsignesEnVigueur consignesEnVigueur(GererLesConsignesDeSecurite consignes) {
        return new ConsignesEnVigueurDeLaFiche(consignes);
    }

    /**
     * Les consignes dont la catégorie exige deux intervenants, offertes au contrôle d'assignation de la
     * planification (critère 3.5, ADR-0055).
     */
    @Bean
    public ConsignesExigeantDeuxIntervenants consignesExigeantDeuxIntervenants(DepotConsignesDeSecurite consignes,
                                                                               ConsulterLesReferentiels referentiels) {
        return new ConsignesExigeantDeuxIntervenantsDeLaFiche(consignes, referentiels);
    }

    /** Le milieu de vie au dossier (addenda 1, Q15; ADR-0172), sous les droits de la fiche. */
    @Bean
    public GererLeMilieuDeVie gererLeMilieuDeVie(DepotUsagers usagers, DepotMilieuxDeVie milieux,
                                                 RessourcesDesMilieuxDeVie ressources,
                                                 ConsulterLesReferentiels referentiels,
                                                 CalendrierDesEtablissements calendrier) {
        return new GererLeMilieuDeVie(new GererLeMilieuDeVie.Sources(usagers, milieux, ressources, referentiels),
                calendrier, UUID::randomUUID);
    }

    /** Le milieu de vie au jour d'une intervention, offert à la planification (critère 5.2, ADR-0172). */
    @Bean
    public MilieuxDeVieEnVigueur milieuxDeVieEnVigueur(DepotMilieuxDeVie milieux, RessourcesDesMilieuxDeVie ressources,
                                                       ConsulterLesReferentiels referentiels) {
        return new MilieuxDeVieEnVigueurDeLaFiche(milieux, ressources, referentiels);
    }

    /** Les heures autorisées en allocation directe (CES/AAD) au dossier (addenda 1, Q27; ADR-0174). */
    @Bean
    public GererLesHeuresAutorisees gererLesHeuresAutorisees(DepotUsagers usagers,
                                                             DepotAutorisationsDHeures autorisations,
                                                             ConsulterLesReferentiels referentiels,
                                                             CalendrierDesEtablissements calendrier) {
        return new GererLesHeuresAutorisees(new GererLesHeuresAutorisees.Sources(usagers, autorisations,
                referentiels), calendrier, UUID::randomUUID);
    }

    /** Le format d'import des évaluations du RSIPA de l'établissement (addenda 1, Q13; ADR-0177). */
    @Bean
    public GererLeFormatRsipa gererLeFormatRsipa(DepotFormatsRsipa formats, CalendrierDesEtablissements calendrier) {
        return new GererLeFormatRsipa(formats, calendrier);
    }

    /** L'essai à blanc et le versement d'un fichier exporté du RSIPA (addenda 1, Q13; ADR-0177). */
    @Bean
    public ImporterLesEvaluationsRsipa importerLesEvaluationsRsipa(DepotFormatsRsipa formats,
                                                                   DepotEvaluationsRsipa evaluations,
                                                                   RepertoireRsipaDesUsagers repertoire,
                                                                   CalendrierDesEtablissements calendrier) {
        return new ImporterLesEvaluationsRsipa(new ImporterLesEvaluationsRsipa.Sources(formats, evaluations,
                repertoire), calendrier, UUID::randomUUID);
    }

    /** Les évaluations du RSIPA versées au dossier, avec leur provenance (addenda 1, Q13; ADR-0177). */
    @Bean
    public ConsulterLesEvaluationsRsipa consulterLesEvaluationsRsipa(DepotUsagers usagers,
                                                                     DepotEvaluationsRsipa evaluations) {
        return new ConsulterLesEvaluationsRsipa(usagers, evaluations);
    }
}
