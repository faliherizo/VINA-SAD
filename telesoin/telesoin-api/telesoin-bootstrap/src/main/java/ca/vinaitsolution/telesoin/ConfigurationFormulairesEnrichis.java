package ca.vinaitsolution.telesoin;

import static ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur.de;

import ca.vinaitsolution.telesoin.application.questionnaire.CatalogueDesSourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.application.questionnaire.LibellesDesRoles;
import ca.vinaitsolution.telesoin.application.questionnaire.RetirerUneVersion;
import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationDepuisLeDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.intervention.SourcesDeLaDerniereNote;
import ca.vinaitsolution.telesoin.application.plan.SourcesDuPlanEnVigueur;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDeLaFicheUsager;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuRsipa;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDeLaFicheSad;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuMilieuDeVie;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur;
import ca.vinaitsolution.telesoin.application.mesure.SourcesDesMesures;
import ca.vinaitsolution.telesoin.application.sante.SourcesDuDossierDeSante;
import ca.vinaitsolution.telesoin.application.questionnaire.StructurerUnFormulaire;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRetraitsDeVersions;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotSaisiesEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReferentielsDesFormulaires;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.LectureDuDossierDeSante;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Moteur de formulaires enrichi (lot A3, critères 1.2, 4.3, 4.4, 4.5, 4.9 et 4.10 du Devis, ADR-0032) :
 * catalogue des sources de préremplissage, lecture de la situation de saisie, conception enrichie,
 * retrait daté et saisie progressive.
 *
 * <p>Classe à part plutôt qu'ajouts dans {@link ConfigurationCasDUtilisation} : le lot se lit d'un
 * bloc, et l'ajout d'une source de préremplissage se fait ici seulement.
 */
@Configuration
public class ConfigurationFormulairesEnrichis {

    /** Les sources lisent chacune par le port de son contexte (AD-36 pour le dossier de santé). */
    @Bean
    public CatalogueDesSourcesDuDossier catalogueDesSourcesDuDossier(DepotUsagers usagers,
                                                                     LectureDuDossierDeSante dossierDeSante,
                                                                     DepotMesures mesures,
                                                                     DepotEvaluationsRsipa evaluationsRsipa,
                                                                     List<SourcesDuDossier> sourcesDesModules) {
        // Addenda 1, Q13 (ADR-0177) : la dernière évaluation du RSIPA versée au dossier préremplit aussi.
        List<SourcesDuDossier> familles = new ArrayList<>(List.of(new SourcesDeLaFicheUsager(usagers),
                new SourcesDuDossierDeSante(dossierDeSante), new SourcesDesMesures(mesures),
                new SourcesDuRsipa(evaluationsRsipa)));
        familles.addAll(sourcesDesModules);
        return new CatalogueDesSourcesDuDossier(familles);
    }

    /** US-614 (ADR-0217) : la fiche SAD — langue, lieu de prestation, adresses, personnes-ressources. */
    @Bean
    public SourcesDuDossier sourcesDeLaFicheSad(DepotFichesUsager fiches, DepotHistoriqueDeLaFiche historique,
                                                ConsulterLesReferentiels referentiels) {
        return new SourcesDeLaFicheSad(fiches, historique, referentiels);
    }

    /** US-614 (ADR-0217) : le milieu de vie en vigueur, par le port de lecture qu'emprunte la planification. */
    @Bean
    public SourcesDuDossier sourcesDuMilieuDeVie(MilieuxDeVieEnVigueur milieux, CalendrierDesEtablissements calendrier) {
        return new SourcesDuMilieuDeVie(milieux, calendrier);
    }

    /** US-614 (ADR-0217) : le plan en vigueur, pour qui peut consulter les plans, dans sa portée. */
    @Bean
    public SourcesDuDossier sourcesDuPlanEnVigueur(DepotPlansDIntervention plans, PorteeDAccesAuDossier portee,
                                                   CalendrierDesEtablissements calendrier) {
        return new SourcesDuPlanEnVigueur(plans, portee, calendrier);
    }

    /** US-614 (ADR-0217) : la dernière note d'intervention, pour qui peut consulter le dossier, dans sa portée. */
    @Bean
    public SourcesDuDossier sourcesDeLaDerniereNote(DepotInterventions notes, PorteeDAccesAuDossier portee,
                                                    CalendrierDesEtablissements calendrier) {
        return new SourcesDeLaDerniereNote(notes, portee, calendrier);
    }

    @Bean
    public SituationsDeSaisie situationsDeSaisie(DepotProfils profils, DepotPortsDAttache portsDAttache,
                                                 DepotOrganisation organisation,
                                                 DepotRattachementsDesUsagers rattachements,
                                                 ConsulterLesReferentiels referentiels) {
        return new SituationDepuisLeDossier(new SituationDepuisLeDossier.Ports(profils, portsDAttache, organisation,
                rattachements, referentiels));
    }

    @Bean
    public StructurerUnFormulaire structurerUnFormulaire(DepotRedactionQuestionnaires depot,
                                                         CatalogueDesSourcesDuDossier sources,
                                                         CalendrierDesEtablissements calendrier, Clock horloge) {
        return new StructurerUnFormulaire(depot, sources, calendrier, horloge);
    }

    @Bean
    public CiblerUnFormulaire ciblerUnFormulaire(DepotRedactionQuestionnaires depot,
                                                 ConsulterLesReferentiels referentiels,
                                                 DepotOrganisation organisation, LibellesDesRoles libellesDesRoles,
                                                 Clock horloge) {
        return new CiblerUnFormulaire(depot, new DimensionsDeCiblage(referentiels, organisation, libellesDesRoles),
                horloge);
    }

    @Bean
    public RetirerUneVersion retirerUneVersion(DepotRedactionQuestionnaires depot, DepotRetraitsDeVersions retraits,
                                               Clock horloge) {
        return new RetirerUneVersion(depot, retraits, horloge);
    }

    @Bean
    public SaisirUnFormulaire saisirUnFormulaire(DepotQuestionnaires formulaires, DepotSaisiesEnCours saisies,
                                                 DepotUsagers usagers, CatalogueDesSourcesDuDossier sources,
                                                 SituationsDeSaisie situations, CalendrierDesEtablissements calendrier,
                                                 ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation regles,
                                                 ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice champs,
                                                 Clock horloge) {
        // Lot D2 (critère 4.1, ADR-0039) : le champ d'exercice est vérifié à l'ouverture et à la finalisation.
        return new SaisirUnFormulaire(new SaisirUnFormulaire.Ports(formulaires, saisies, usagers, sources, situations,
                calendrier), ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation.depuis(regles, champs),
                UUID::randomUUID, horloge);
    }

    /**
     * Contextes d'intervention (critère 4.9), déclarés par le module des questionnaires : la dimension
     * d'applicabilité que l'intervenante déclare en ouvrant une saisie. Semences génériques, que
     * l'établissement renomme, complète ou désactive sans livraison.
     */
    @Bean
    public TypeDeReferentiel contexteDIntervention() {
        return TypeDeReferentiel.declarer(ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION, "questionnaires").valeurs(
                de("DOMICILE", "Visite à domicile").enAnglais("Home visit"),
                de("TELECONSULTATION", "Téléconsultation").enAnglais("Teleconsultation"),
                de("TELEPHONE", "Suivi téléphonique").enAnglais("Phone follow-up"),
                de("ETABLISSEMENT", "En établissement ou en clinique").enAnglais("In facility or clinic"));
    }
}
