package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.communication.MessagerieAvecLUsager;
import ca.vinaitsolution.telesoin.application.suivi.PriseEnCharge;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReferentielsDesFormulaires;
import ca.vinaitsolution.telesoin.application.alerte.DelaisDePriseEnCharge;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.modele.CiblesDesModeles;
import ca.vinaitsolution.telesoin.application.modele.GererLesModeles;
import ca.vinaitsolution.telesoin.application.modele.InscrireSelonUnModele;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.tache.MotifDeReassignation;
import ca.vinaitsolution.telesoin.application.plateforme.ValeursOffertes;
import ca.vinaitsolution.telesoin.application.signature.ExigencesDHorodatageParParametre;
import ca.vinaitsolution.telesoin.application.signature.VoiesDeSignatureParParametre;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.SignatureElectroniqueVinaSign;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaChargeDesTerritoires;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ReglesDArchivage;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.RegleDesConflitsDeLEtablissement;
import ca.vinaitsolution.telesoin.application.planification.ReglesDeTravailDesLieux;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.application.servicerendu.ReglesDesServicesRendusDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.charge.ReferentielsDesCharges;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations;
import ca.vinaitsolution.telesoin.domain.plateforme.CycleDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModeles;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;

import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.identite.PolitiquesParParametres;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesParametres;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;

import ca.vinaitsolution.telesoin.application.plateforme.ConfigurerUnModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLeCatalogue;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesFonctionnalites;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesModulesDuTenant;
import ca.vinaitsolution.telesoin.application.plateforme.SynchroniserLeCatalogue;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.TraductionParRessources;
import ca.vinaitsolution.telesoin.application.libelle.ChoisirLaLangueDuProfil;
import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.DepotPreferencesDeLangue;
import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modules que cette version déclare (US-103, ADR-0005).
 *
 * <p>Ajouter un module, c'est ajouter un bean ici : il paraît au catalogue au démarrage suivant.
 * Chaque déclaration nomme les contextes métier dont le module est propriétaire, et
 * {@code ModulesDeclaresArchitectureTest} vérifie que le code n'emprunte pas un module qu'il ne
 * déclare pas requérir — le graphe affiché à l'exploitant est donc celui du code, non une intention.
 */
@Configuration
public class ConfigurationModules {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationModules.class);
    private static final String VERSION = "1.0";
    private static final String MODULE_PRISE_EN_CHARGE = PriseEnCharge.MODULE;

    @Bean
    public DescripteurDeModule modulePlateforme() {
        return DescripteurDeModule.declarer("plateforme", VERSION, Set.of(),
                // ADR-0094 : l'analyse antivirus des fichiers reçus sert les pièces jointes et les pièces déposées
                // par les partenaires; elle est du socle, comme le chiffrement. ADR-0187 : les travaux planifiés
                // touchent la plateforme entière, au-dessus des établissements. ADR-0190 : la vue d'ensemble des
                // établissements (« exploitation ») ne dépend que de ses ports, que l'infrastructure réalise. US-630
                // (ADR-0250) : la facturation des usagers suit le contrat de l'établissement, comme ses licences; elle
                // lit les épisodes par son propre port, que l'infrastructure réalise.
                Set.of("tenant", "journal", "plateforme", "securite", "donnees", "cles", "cyclevie", "documentation",
                        "soutien", "libelle", "antivirus", "notification", "incident", "billetterie", "travaux",
                        "exploitation", "facturationusagers"),
                true)
                .avecPermissions("etablissements.gerer", "modules.gerer", "journal.consulter", "parametres.administrer",
                        "gouvernance-ia.consulter", "gouvernance-ia.choisir-moteur", "evenements-securite.consulter",
                        "evenements-securite.observer",
                        "donnees.exporter", "cycles-de-vie.administrer",
                        "destructions.consulter", "utilisation.consulter",
                        // Devis 16.7 (ADR-0037) : l'établissement voit et décide des accès de soutien.
                        "soutien.consulter", "soutien.decider",
                        // Devis 15.3 (ADR-0038) : réservée à l'exploitation, comme l'activation des modules.
                        "notes-de-version.rediger",
                        // Critère 1.2 (ADR-0087) : les libellés de l'interface, surchargés par l'établissement.
                        "libelles.administrer",
                        // Devis 14.1, 14.2 (ADR-0105) : ouvrir et suivre ses demandes de soutien, ou toutes celles de
                        // l'établissement; les traiter est réservé au soutien de la plateforme.
                        "billetterie.demander", "billetterie.suivre", "billetterie.traiter",
                        // ADR-0204 : l'établissement active et désactive ses propres modules.
                        "modules.activer",
                        // US-630 (ADR-0250) : ses relevés de facturation et leur détail pseudonymisé.
                        "facturation-des-usagers.consulter")
                .avecParametres(avecLesVoiesDeSignature(avecLesCanauxDesNotifications(
                        ChampDeConfiguration.entier("journalPeriodeParDefautJours", 1, 90, 7),
                        // FONC-S08 — seuils de la détection des événements de sécurité. La fenêtre ne
                        // descend pas sous trois passages de l'ordonnanceur (5 min) : plus courte, une
                        // trace pourrait glisser entre deux passages sans jamais être comptée.
                        ChampDeConfiguration.entier("securiteFenetreDeDetectionMinutes", 15, 1440, 60),
                        ChampDeConfiguration.entier("securiteSeuilRefusRepetes", 2, 1000, 5),
                        ChampDeConfiguration.entier("securiteSeuilVerrouillages", 1, 100, 1),
                        ChampDeConfiguration.entier("securiteSeuilTramesInconnues", 1, 1000, 3),
                        // Devis 16.7 (ADR-0037) — plafond de durée d'un accès de soutien, fixé par
                        // l'établissement. Valeur de produit, non une durée prescrite : à valider avec
                        // l'organisme; la borne haute (72 h) évite un accès « permanent » par mégarde.
                        ChampDeConfiguration.entier("soutienDureeMaximaleHeures", 1, 72, 8),
                        // DYN-05 — calendrier de l'établissement : dates d'effet des paramètres et
                        // bornes du journal. Le défaut est celui de la plateforme (telesoin.fuseau-horaire).
                        ChampDeConfiguration.fuseau("fuseauHoraire", "America/Toronto"))));
    }

    /**
     * US-636 (ADR-0242) : la voie de signature de chaque usage — sceau des actes et du manifeste d'export, signature
     * personnelle, signature sur place —, « plateforme » par défaut : la configuration décide. Ajoutée aux autres.
     */
    private static ChampDeConfiguration[] avecLesVoiesDeSignature(ChampDeConfiguration... autres) {
        return java.util.stream.Stream.concat(java.util.Arrays.stream(autres),
                java.util.stream.Stream.concat(
                        VoiesDeSignatureParParametre.champs(SignatureElectroniqueVinaSign.FOURNISSEUR).stream(),
                        // US-653 (ADR-0273) : l'horodatage exigé de chaque document signé.
                        ExigencesDHorodatageParParametre.champs().stream()))
                .toArray(ChampDeConfiguration[]::new);
    }

    /**
     * Critères 6.5 et 6.7 (ADR-0095) : par quels canaux part chaque sujet de notification — un booléen par sujet et
     * par canal (p. ex. notificationTourneeModifieeMobile), au défaut du sujet —, ajoutés aux autres paramètres.
     */
    private static ChampDeConfiguration[] avecLesCanauxDesNotifications(ChampDeConfiguration... autres) {
        return java.util.stream.Stream.concat(java.util.Arrays.stream(autres),
                java.util.Arrays.stream(SujetDeNotification.values()).flatMap(sujet -> java.util.Arrays.stream(
                        Canal.values()).map(canal -> ChampDeConfiguration.booleen(sujet.parametre(canal),
                        sujet.diffuseParDefaut(canal))))).toArray(ChampDeConfiguration[]::new);
    }

    /**
     * Conservation, gel et épuration (critère 16.19 du Devis, ADR-0036) : socle, parce que tout
     * établissement applique son calendrier de conservation. Au-dessus des référentiels, où vivent ses
     * catégories, et, par eux, du socle de la plateforme, dont il réutilise le moteur de destruction et
     * la chaîne du journal.
     */
    @Bean
    public DescripteurDeModule moduleConservation() {
        return DescripteurDeModule.declarer("conservation", VERSION, Set.of("referentiel"), Set.of("conservation"), true)
                .avecPermissions("calendrier.consulter", "calendrier.administrer", "gels.gerer", "epurations.proposer",
                        "epurations.approuver", "archives.consulter")
                .avecReferentiels(CategorieDeConservation.REFERENTIEL)
                // Critère 3.8 (ADR-0138) : durée et lieu de l'archive, à déclarer par l'établissement; par défaut
                // rien n'est déclaré, et l'archivage est refusé.
                .avecParametres(ChampDeConfiguration.entier(ReglesDArchivage.PARAMETRE_DUREE, 0,
                                DureeDeConservation.MOIS_MAXIMUM, 0),
                        ChampDeConfiguration.booleen(ReglesDArchivage.PARAMETRE_PERMANENTE, false),
                        ChampDeConfiguration.choix(ReglesDArchivage.PARAMETRE_LIEU, ReglesDArchivage.LIEU_NON_DECLARE,
                                ReglesDArchivage.choixDeLieu()),
                        ChampDeConfiguration.texteFacultatif(ReglesDArchivage.PARAMETRE_DESTINATION));
    }

    /**
     * Référentiels (DYN-03) : socle, puisque tout module peut en déclarer. Il en administre les
     * valeurs; chaque type appartient au module qui le déclare et en suit l'activation.
     */
    @Bean
    public DescripteurDeModule moduleReferentiel() {
        return DescripteurDeModule.declarer("referentiel", VERSION, Set.of("plateforme"),
                Set.of("referentiel", "dictionnaire"), true)
                .avecPermissions("referentiels.administrer", "dictionnaire.consulter", "dictionnaire.administrer")
                // Critère 11.4 (ADR-0034) : le dictionnaire des interventions et des services documente des
                // valeurs de tout module; ses unités et ses nomenclatures sont donc du socle, comme lui.
                .avecReferentiels(EntreeDuDictionnaire.REFERENTIEL_DES_UNITES,
                        EntreeDuDictionnaire.REFERENTIEL_DES_NOMENCLATURES);
    }

    @Bean
    public DescripteurDeModule moduleIdentite() {
        // Lot D2 (critères 4.1 et 4.7, ADR-0039) : les champs d'exercice sont des habilitations attribuées par
        // l'administration, comme les rôles; les règles de consignation s'appliquent à tout module clinique.
        // Lot TI 13 (ADR-0049) : les quotas de requêtes comptent aussi les freins d'authentification.
        return DescripteurDeModule.declarer("identite", VERSION, Set.of("plateforme", "referentiel"),
                Set.of("identite", "profil", "exercice", "debit"), true)
                .avecPermissions("comptes.gerer", "roles.administrer", "profil.modifier", "licences.consulter",
                        "domicile.consulter", "exercice.administrer")
                // Plancher de la plateforme : 12. Un établissement peut exiger plus, jamais moins.
                // Devis 18.1, 18.14 (ADR-0025) : connexion institutionnelle obligatoire, seuils de
                // verrouillage, inactivité, réauthentification et revalidation institutionnelle.
                .avecParametres(java.util.stream.Stream.concat(
                        java.util.stream.Stream.of(ChampDeConfiguration.entier("motDePasseLongueurMinimale", 12, 64, 12)),
                        PolitiquesParParametres.champs().stream()).toArray(ChampDeConfiguration[]::new))
                .avecReferentiels("profession");
    }

    /**
     * Modèles de paramétrage (DYN-06) : socle, et au-dessus d'« identite » parce qu'un modèle propage
     * des référentiels, des rôles et des paramètres.
     */
    @Bean
    public DescripteurDeModule moduleModele() {
        return DescripteurDeModule.declarer("modele", VERSION, Set.of("identite"), Set.of("modele"), true);
    }

    @Bean
    public GererLesModeles gererLesModeles(DepotModeles modeles, DepotEtablissements etablissements,
                                           ChargementDesReferentiels referentiels, ChargementDesRoles roles,
                                           CatalogueDesPermissions permissions, ParametresDEtablissement parametres,
                                           DepotParametres depotParametres,
                                           VoletDeModele<FormulaireDeModele> formulaires,
                                           VoletDeModele<CycleDeModele> cycles, Clock horloge) {
        return new GererLesModeles(modeles, etablissements, new CiblesDesModeles(referentiels, roles, permissions,
                parametres, depotParametres, formulaires, cycles), horloge);
    }

    @Bean
    public InscrireSelonUnModele inscrireSelonUnModele(GererLesEtablissements etablissements,
                                                       GererLesModeles gererLesModeles, DepotModeles modeles) {
        return new InscrireSelonUnModele(etablissements, gererLesModeles, modeles);
    }

    /**
     * Structure organisationnelle SAD (critères 1.3 et 12.1 du Devis, ADR-0024) : territoires, unités
     * administratives et équipes en entités; programmes, services et types d'unité en référentiels.
     */
    @Bean
    public DescripteurDeModule moduleOrganisation() {
        return DescripteurDeModule.declarer("organisation", VERSION, Set.of("identite"),
                Set.of("organisation"), false)
                .avecPermissions("organisation.consulter", "organisation.gerer", "points-de-service.consulter",
                        "rattachements.gerer", "parametres-locaux.administrer")
                .avecReferentiels(ReferentielsDeLOrganisation.PROGRAMME, ReferentielsDeLOrganisation.SERVICE_OFFERT,
                        ReferentielsDeLOrganisation.TYPE_D_UNITE);
    }

    /*
     * La charge de cas cible par intervenant (critères 1.3 et 5.10) se fixe pour l'établissement, puis
     * se surcharge par territoire ou par unité. Zéro, le défaut, signifie « aucune cible fixée » : la
     * plateforme n'a pas à inventer une norme clinique que l'établissement n'a pas décidée.
     */
    @Bean
    public DescripteurDeModule moduleUsager() {
        // ADR-0092 : le registre écarte les dossiers archivés, et l'export produit le paquet d'archive sur
        // l'approbation d'une épuration — l'usager requiert la conservation, module du socle.
        return DescripteurDeModule.declarer("usager", VERSION, Set.of("organisation", "conservation"),
                // Lot B2 (critères 3.4 et 3.6, ADR-0042) : la chronologie et l'historique du dossier, assemblés
                // ici et alimentés par chaque module qui requiert celui-ci.
                Set.of("usager", "consentement", "compte", "chronologie"), false)
                .avecPermissions("usagers.consulter", "usagers.inscrire", "consentements.gerer",
                        "consentements.consulter", "rattachements.gerer", "charge-des-territoires.consulter",
                        "fiches.consulter", "fiches.modifier", "consignes.consulter", "consignes.gerer",
                        "chronologie.consulter",
                        // Lot B4 (critère 3.8, ADR-0054) : l'export complet du dossier, sous sa propre permission.
                        "dossier.exporter",
                        // Lot J3 (critère 19.7, ADR-0065) : la file des doublons d'usagers.
                        "doublons.gerer",
                        // Addenda 1, Q13 (ADR-0177) : l'import des évaluations du RSIPA d'un fichier CSV.
                        "rsipa.importer",
                        // US-642 (ADR-0244) : inviter l'usager ou un proche au portail, et lier un compte de proche.
                        "comptes.inviter")
                .avecReferentiels("type-de-beneficiaire", ReferentielsDeLaFiche.LANGUE,
                        ReferentielsDeLaFiche.TYPE_D_ADRESSE, ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER,
                        ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, ReferentielsDeLaFiche.SYSTEME_SOURCE,
                        ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE,
                        // Addenda 1, Q15 (ADR-0172) : le milieu de vie au dossier.
                        ReferentielsDeLaFiche.MILIEU_DE_VIE,
                        "finalite-de-consentement", "moyen-de-recueil-du-consentement",
                        // US-646 (ADR-0263) : la qualité du représentant (tuteur, mandataire, autorité parentale…).
                        ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation.REFERENTIEL)
                .avecParametres(java.util.stream.Stream.concat(java.util.stream.Stream.of(
                        ChampDeConfiguration.entier(ConsulterLaChargeDesTerritoires.CHARGE_CIBLE, 0, 500, 0),
                        // QR-06, US-600 (ADR-0197) : l'accès au dossier limité au territoire, éteint par défaut.
                        ca.vinaitsolution.telesoin.application.usager.BorneTerritorialeParReglage.champ(),
                        // Critère 19.7, US-637 (ADR-0243) : redirection vers le dossier conservé, par défaut, ou vue
                        // regroupée des dossiers fusionnés.
                        ca.vinaitsolution.telesoin.application.usager.PresentationDesFusionsParParametre.champ(),
                        // US-642 (ADR-0244) : la durée de vie d'une invitation au portail, 72 h par défaut.
                        ca.vinaitsolution.telesoin.application.usager.DureeDesInvitationsParParametre.champ(),
                        // US-643 (ADR-0244) : le second facteur proposé (défaut) ou imposé à l'activation du compte.
                        ca.vinaitsolution.telesoin.application.usager.SecondFacteurDeLUsagerParParametre.champ(),
                        // US-644 (ADR-0244) : l'adresse d'expédition des courriels d'invitation de l'établissement.
                        ca.vinaitsolution.telesoin.application.usager.ExpediteurDesInvitationsParParametre.champ(),
                        // US-650 (ADR-0244) : le délai au bout duquel une demande d'accès non traitée s'efface, 30 j.
                        ca.vinaitsolution.telesoin.application.usager.DelaiDesDemandesDAccesParParametre.champ(),
                        // US-645 (ADR-0244) : la suspension du compte après le dernier épisode, et la réémission
                        // en libre-service du « mot de passe oublié », désactivée par défaut.
                        ca.vinaitsolution.telesoin.application.usager.DelaiDeSuspensionApresLeSuiviParParametre.champ(),
                        ca.vinaitsolution.telesoin.application.usager.ReemissionEnLibreServiceParParametre.champ()),
                        // US-646 (ADR-0263) : seuil d'âge (14 ans, CCQ art. 14), délai et préavis de revue de la
                        // représentation, accès du parent après le seuil, retrait à l'échéance — défauts modifiables.
                        ca.vinaitsolution.telesoin.application.usager.ReglesDeLaRepresentationParParametres.champs()
                                .stream()).toArray(ChampDeConfiguration[]::new))
                .localisables(ConsulterLaChargeDesTerritoires.CHARGE_CIBLE);
    }

    /**
     * Demandes de services, orientations et listes d'attente (critères 2.1 à 2.5 du Devis, ADR-0029).
     * Au-dessus d'« usager » — une demande vise un usager du registre, rattaché à un territoire et à des
     * programmes — et, par lui, de l'organisation : équipes, territoires et services offerts.
     */
    @Bean
    public DescripteurDeModule moduleDemandes() {
        return DescripteurDeModule.declarer("demandes", VERSION, Set.of("usager"), Set.of("demande"), false)
                .avecPermissions("demandes.consulter", "demandes.recevoir", "demandes.traiter", "orientations.gerer",
                        "listes-d-attente.consulter", "listes-d-attente.gerer")
                .avecReferentiels(ReferentielsDesDemandes.PRIORITE, ReferentielsDesDemandes.PROVENANCE);
    }

    /**
     * Horaires, exceptions, absences et disponibilités des intervenants (critère 5.1 du Devis, ADR-0033).
     * Au-dessus de l'organisation : les secteurs desservis sont ses territoires, la portée est celle de ses
     * équipes, et le port d'attache d'un intervenant y est déjà rattaché (ADR-0024).
     */
    @Bean
    public DescripteurDeModule moduleHoraires() {
        return DescripteurDeModule.declarer("horaires", VERSION, Set.of("organisation"), Set.of("horaire"), false)
                .avecPermissions("mon-horaire.consulter", "absences.declarer", "equipe.consulter", "horaires.gerer")
                .avecReferentiels(ReferentielsDesHoraires.TYPE_D_ABSENCE);
    }

    /**
     * Planification des interventions, contrôles à l'assignation et agenda unifié (critères 5.2, 5.3 et 5.8
     * du Devis, ADR-0040). Un module à part des horaires : il nomme des usagers et leurs visites — ses
     * lectures sont journalisées, comme un dossier —, et un établissement peut tenir les horaires de ses
     * intervenants sans planifier dans la plateforme. Il requiert les horaires (disponibilités, E1), et
     * l'usager (le dossier visé, sa portée d'équipe). La gravité de chaque conflit est un paramètre de
     * l'établissement : avertir ou bloquer.
     */
    @Bean
    public DescripteurDeModule modulePlanification() {
        return DescripteurDeModule.declarer(RegleDesConflitsDeLEtablissement.MODULE, VERSION,
                        Set.of("organisation", "horaires", "usager"), Set.of("planification", "continuite", "route"), false)
                .avecPermissions("agenda.consulter", "equipe.consulter", "interventions.planifier",
                        "interventions.realiser", "competences.gerer",
                        // Continuité (critères 2.7, 5.5, 5.11, 5.12, ADR-0044) : remplacer, suspendre, transférer.
                        "continuite.gerer",
                        // US-585 (ADR-0184) : lever un conflit bloquant par une dérogation motivée et journalisée.
                        "conflits.deroger",
                        // Critère 6.3 (ADR-0144) : reprendre les tracés manquants; aucun rôle de départ ne la contient.
                        "traces.reconstituer")
                .avecReferentiels(ReferentielsDeLaPlanification.MODE, ReferentielsDeLaPlanification.PRIORITE,
                        ReferentielsDeLaPlanification.COMPETENCE, ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT,
                        ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION,
                        ReferentielsDeLaPlanification.MOTIF_D_ECART_DE_ROUTE)
                .avecParametres(java.util.stream.Stream.concat(java.util.Arrays.stream(NatureDeConflit.values())
                        .map(nature -> ChampDeConfiguration.choix(nature.parametre(), nature.parDefaut().name(),
                                GraviteDeConflit.AVERTISSEMENT.name(), GraviteDeConflit.BLOCAGE.name())),
                        // Critère 6.6 (ADR-0070) : l'écart d'arrivée tenu pour « à l'heure » sur la route exécutée.
                        java.util.stream.Stream.of(ChampDeConfiguration.entier(
                                ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee
                                        .PARAMETRE_TOLERANCE, 0, 240,
                                ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee
                                        .TOLERANCE_PAR_DEFAUT),
                                // Critère 6.1 (ADR-0119) : professions et prestataires externes dans les routes.
                                ChampDeConfiguration.booleen(AdaptateursDeLaCompositionDesRoutes.PAR_PROFESSION, false),
                                ChampDeConfiguration.booleen(
                                        AdaptateursDeLaCompositionDesRoutes.SANS_PRESTATAIRES_EXTERNES, false),
                                // Critère 6.7 (ADR-0109) : jusqu'où, en jours, la veille de l'agenda regarde. Un
                                // mois au plus : au-delà, les interventions sont trop loin pour être replanifiées.
                                ChampDeConfiguration.entier(
                                        ca.vinaitsolution.telesoin.application.planification.VeillerSurLaPlanification
                                                .PARAMETRE_HORIZON, 1, 31,
                                        ca.vinaitsolution.telesoin.application.planification.VeillerSurLaPlanification
                                                .HORIZON_PAR_DEFAUT),
                                // US-582 (ADR-0185) : l'horizon, en jours, du relevé des échéances des compétences.
                                ChampDeConfiguration.entier(
                                        ca.vinaitsolution.telesoin.application.planification.GererLesCompetences
                                                .PARAMETRE_HORIZON,
                                        ca.vinaitsolution.telesoin.domain.planification.EcheancesDesCompetences
                                                .HORIZON_MINIMAL,
                                        ca.vinaitsolution.telesoin.domain.planification.EcheancesDesCompetences
                                                .HORIZON_MAXIMAL,
                                        ca.vinaitsolution.telesoin.domain.planification.EcheancesDesCompetences
                                                .HORIZON_PAR_DEFAUT),
                                // Critère 6.7 (ADR-0109) : le temps entre deux passages de la veille, en minutes.
                                ChampDeConfiguration.choix(
                                        ca.vinaitsolution.telesoin.application.planification.FrequenceDeLaVeille
                                                .PARAMETRE,
                                        ca.vinaitsolution.telesoin.application.planification.FrequenceDeLaVeille
                                                .QUINZE_MINUTES.valeur(),
                                        ca.vinaitsolution.telesoin.application.planification.FrequenceDeLaVeille
                                                .valeurs()),
                                // US-583 (ADR-0185) : les règles de travail, en heures; zéro, pas de règle. Elles se
                                // surchargent par territoire ou unité : c'est la portée « groupe » des conventions.
                                ChampDeConfiguration.entier(ReglesDeTravailDesLieux.REPOS_MINIMAL, 0, 48, 0),
                                ChampDeConfiguration.entier(ReglesDeTravailDesLieux.HEURES_PAR_JOUR, 0, 24, 0),
                                ChampDeConfiguration.entier(ReglesDeTravailDesLieux.HEURES_PAR_SEMAINE, 0, 168, 0)))
                        .toArray(ChampDeConfiguration[]::new))
                .localisables(ReglesDeTravailDesLieux.REPOS_MINIMAL, ReglesDeTravailDesLieux.HEURES_PAR_JOUR,
                        ReglesDeTravailDesLieux.HEURES_PAR_SEMAINE)
                // US-613 (ADR-0214) : la gravité de chaque conflit et la tolérance d'écart de route se lisent au lieu
                // de l'équipe — une unité règle les siennes.
                .localisables(RegleDesConflitsDeLEtablissement.parametres())
                .localisables(ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee
                        .PARAMETRE_TOLERANCE);
    }

    /**
     * Services rendus, corrections et rapprochement (critères 7.1 à 7.6, 2.3 et 9.1 du Devis, ADR-0043). Un
     * module au-dessus de la planification : il confirme ce qu'il est advenu de ses occurrences, et le
     * rapproche de ce qu'autorisent demandes et plans, lus par des ports. Les mécanismes de confirmation
     * offerts, les natures qui exigent une justification et la tolérance d'écart de durée sont des
     * paramètres de l'établissement.
     */
    @Bean
    public DescripteurDeModule moduleServicesRendus() {
        List<ChampDeConfiguration> parametres = new java.util.ArrayList<>();
        java.util.Arrays.stream(ModeDeConfirmation.values())
                .forEach(mode -> parametres.add(ChampDeConfiguration.booleen(mode.parametre(), mode.offertParDefaut())));
        java.util.Arrays.stream(NatureDeRealisation.values()).filter(nature -> !nature.estEntierementRealise())
                .forEach(nature -> parametres.add(ChampDeConfiguration.booleen(nature.parametre(),
                        nature.exigeUneJustificationParDefaut())));
        parametres.add(ChampDeConfiguration.entier(ReglesDesServicesRendusDeLEtablissement.TOLERANCE, 0, 240,
                ReglesDesServicesRendus.TOLERANCE_PAR_DEFAUT));
        // ADR-0103 : la tolérance de la confirmation géolocalisée, en mètres.
        parametres.add(ChampDeConfiguration.entier(ReglesDesServicesRendusDeLEtablissement.TOLERANCE_DE_GEOLOCALISATION,
                ReglesDePosition.TOLERANCE_MINIMALE, ReglesDePosition.TOLERANCE_MAXIMALE,
                ReglesDePosition.TOLERANCE_PAR_DEFAUT));
        // ADR-0103 : le pas de l'arrondi de la distance conservée; jamais plus fin que la minimisation évaluée.
        parametres.add(ChampDeConfiguration.entier(ReglesDesServicesRendusDeLEtablissement.ARRONDI_DE_LA_DISTANCE,
                ReglesDePosition.ARRONDI_MINIMAL, ReglesDePosition.ARRONDI_MAXIMAL,
                ReglesDePosition.ARRONDI_PAR_DEFAUT));
        return DescripteurDeModule.declarer(ReglesDesServicesRendusDeLEtablissement.MODULE, VERSION,
                        Set.of("organisation", "usager", "planification"), Set.of("servicerendu"), false)
                .avecPermissions("services.consulter", "services.confirmer", "services.saisir",
                        "corrections.proposer", "corrections.approuver", "ecarts.consulter",
                        "services.confirmer-pour-un-partenaire",
                        // ADR-0103 : les trois mécanismes à preuve de la question 7.6, chacun permis par profil.
                        "services.recueillir-la-signature-de-l-usager", "services.confirmer-par-geolocalisation",
                        "services.consigner-un-appel-de-confirmation",
                        // Lot E5 (critères 5.6 et 3.5, ADR-0051) : suivre les interventions et leur état dérivé.
                        "interventions.suivre")
                .avecReferentiels(ReferentielsDesServicesRendus.STATUT, ReferentielsDesServicesRendus.MOTIF,
                        ReferentielsDesServicesRendus.TACHE, ReferentielsDesServicesRendus.MODE_DE_REALISATION)
                .avecParametres(parametres.toArray(ChampDeConfiguration[]::new));
    }

    /**
     * Charges de travail et charges de cas (critères 5.9 et 5.10 du Devis, ADR-0045). Au-dessus des services
     * rendus : la charge de travail compare le planifié (planification) au réalisé (services rendus), lus par un
     * port; la charge de cas confie des usagers aux intervenants et la compare à la cible du module « usager »,
     * résolue au port d'attache (ADR-0024). Le rôle auprès de l'usager est un référentiel de l'établissement.
     */
    @Bean
    public DescripteurDeModule moduleCharges() {
        return DescripteurDeModule.declarer("charges", VERSION, Set.of("services-rendus"), Set.of("charge"), false)
                .avecPermissions("travail.consulter", "cas.consulter", "cas.attribuer")
                .avecReferentiels(ReferentielsDesCharges.ROLE);
    }

    /**
     * Interfaces avec les systèmes du réseau (critères 19.3 à 19.6, 19.12 et 5.4 du Devis, ADR-0063) : moteur HL7 v2
     * sur MLLP, journal des messages, tableau de suivi et reprise, changements de situation reçus des systèmes sources.
     * Au-dessus de la planification : un changement de situation propose de suspendre les services (5.11). Les codes
     * qui lisent un message ADT (types de patient d'hébergement, dispositions de sortie) et le silence admis d'un flux
     * sont des paramètres de l'établissement; les flux et leurs ports, des réglages de l'installation.
     */
    @Bean
    public DescripteurDeModule moduleInterfaces() {
        return DescripteurDeModule.declarer("interfaces", VERSION, Set.of("planification"), Set.of("interfacage"), false)
                .avecPermissions("suivi.consulter", "messages.reprendre", "messages.lire", "situations.traiter")
                .avecParametres(ChampDeConfiguration.texteFacultatif(ReglesDesSituations.TYPES_D_HEBERGEMENT),
                        ChampDeConfiguration.texteFacultatif(ReglesDesSituations.DEPARTS_PAR_DECES),
                        ChampDeConfiguration.texteFacultatif(ReglesDesSituations.DEPARTS_A_DOMICILE),
                        ChampDeConfiguration.texteFacultatif(ReglesDesSituations.DEPARTS_EN_HEBERGEMENT),
                        ChampDeConfiguration.entier(ConfigurationDesInterfaces.SILENCE_ADMIS, 1, 168, 24),
                        // Devis 16.13 (ADR-0135) : les échanges d'interface aussi au journal d'utilisation.
                        ChampDeConfiguration.booleen(ca.vinaitsolution.telesoin.application.interfacage
                                .EchangesDInterfaceAuJournal.PARAMETRE, true));
    }

    /**
     * Facturation des prestataires (critère 9.1 du Devis, ADR-0067) : tarifs des ententes, factures importées et
     * rapprochées avec l'autorisé (ententes, mandats) et le réalisé (services rendus), décision motivée. Au-dessus des
     * services rendus et des partenaires, qu'elle lit par un port.
     */
    @Bean
    public DescripteurDeModule moduleFacturation() {
        return DescripteurDeModule.declarer("facturation", VERSION, Set.of("services-rendus", "partenaires"),
                Set.of("facturation"), false).avecPermissions("factures.rapprocher", "formats.administrer")
                // Critère 8.5 (ADR-0119) : les services déclarés hors plan et reconnus entrent-ils dans la facturation?
                .avecParametres(ChampDeConfiguration.booleen(
                        ca.vinaitsolution.telesoin.application.facturation.FaitsAvecLesServicesDeclares.PARAMETRE,
                        false));
    }

    /**
     * Partenaires, portail partenaire et mandats (critères 2.4 et 8.1 à 8.6 du Devis, ADR-0047). Au-dessus des
     * demandes : un mandat naît de l'acceptation d'une orientation, et les demandes confiées se lisent par leurs
     * ports. Les types de prestataires et les natures de signalement sont des référentiels de l'établissement; les
     * règles propres à chaque type sont versionnées à part (ADR-0141).
     */
    @Bean
    public DescripteurDeModule modulePartenaires() {
        return DescripteurDeModule.declarer("partenaires", VERSION, Set.of("demandes"),
                        // Critères 8.4 et 19.2 (ADR-0096) : l'API d'échange externe sert les partenaires, par leurs
                        // comptes de service.
                        Set.of("partenaire", "clientexterne"), false)
                .avecPermissions("repertoire.consulter", "repertoire.gerer", "comptes.rattacher", "mandats.consulter",
                        "mandats.gerer", "portail.utiliser", "clients-externes.gerer", "regles.administrer")
                .avecReferentiels(ReferentielsDesPartenaires.TYPE, ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT);
    }

    /**
     * Application mobile de l'intervenant : paquet de tournée et synchronisation des saisies faites hors ligne
     * (critères 6.4, 6.8 et 6.9 du Devis, ADR-0050). Au-dessus des services rendus (confirmation, et par eux la
     * planification) et du dossier de santé (notes, plans, et par lui les tâches de la télésurveillance), qu'il
     * rejoue par leurs ports. Les jours emportés et la durée de conservation sur l'appareil sont des paramètres
     * de l'établissement; la conservation maximale reste à confirmer (question 6.8).
     */
    @Bean
    public DescripteurDeModule moduleTerrain() {
        return DescripteurDeModule.declarer(ReglesDeLaTourneeDeLEtablissement.MODULE, VERSION,
                        Set.of("services-rendus", "dossier-sante"), Set.of("tournee"), false)
                .avecPermissions("tournee.consulter", "saisies.synchroniser", "saisies.reconcilier")
                .avecParametres(ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.JOURS_SUIVANTS, 0,
                                ReglesDeLaTournee.JOURS_SUIVANTS_MAXIMUM, 0),
                        ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.CONSERVATION, 1,
                                ReglesDeLaTournee.CONSERVATION_MAXIMALE_HEURES,
                                ReglesDeLaTournee.CONSERVATION_PAR_DEFAUT_HEURES),
                        // Critère 6.6 (ADR-0207) : le tracé de la route exécutée est un choix de vie privée de
                        // l'organisme — éteint par défaut; sa conservation et sa grille, bornées par la minimisation.
                        ChampDeConfiguration.booleen(ReglesDeLaTourneeDeLEtablissement.TRACE_EXECUTEE, false),
                        ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.TRACE_CONSERVATION,
                                ReglesDeLaTraceExecutee.CONSERVATION_MINIMALE_JOURS,
                                ReglesDeLaTraceExecutee.CONSERVATION_MAXIMALE_JOURS,
                                ReglesDeLaTraceExecutee.CONSERVATION_PAR_DEFAUT_JOURS),
                        ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.TRACE_PAS,
                                ReglesDePosition.ARRONDI_MINIMAL, ReglesDePosition.ARRONDI_MAXIMAL,
                                ReglesDePosition.ARRONDI_PAR_DEFAUT))
                // US-613 (ADR-0214) : la durée hors ligne du paquet se lit au port d'attache de l'intervenante.
                .localisables(ReglesDeLaTourneeDeLEtablissement.CONSERVATION);
    }

    @Bean
    public DescripteurDeModule moduleQuestionnaires() {
        return DescripteurDeModule.declarer("questionnaires", VERSION, Set.of("usager"),
                Set.of("questionnaire"), false)
                .avecPermissions("questionnaires.configurer", "questionnaires.consulter", "questionnaires.repondre",
                        "formulaires.remplir", "domicile.consulter", "versions.retirer")
                // Lot A3 (critère 4.9, ADR-0032) : le contexte d'intervention, dimension d'applicabilité.
                .avecReferentiels(ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION);
    }

    /**
     * Prise en charge de l'usager par une équipe (ADR-0166) : épisodes de suivi, tâches et import de démarrage. Ce qui
     * fonde la portée d'équipe du dossier, la continuité et les transferts de charge (critères 2.7, 5.5, 5.6, 5.12,
     * 19.13) ne dépend plus de la télésurveillance, que l'addenda no 1 retire du périmètre (réponse 14).
     */
    @Bean
    public DescripteurDeModule modulePriseEnCharge() {
        return DescripteurDeModule.declarer(MODULE_PRISE_EN_CHARGE, VERSION, Set.of("usager"),
                // Critère 19.13 (ADR-0128) : l'import des dossiers de démarrage, usagers et suivis.
                Set.of("suivi", "tache", "demarrage"), false)
                .avecPermissions("taches.consulter", "taches.gerer", "taches.compter", "suivis.gerer",
                        "suivis.reattribuer", "demarrage.importer")
                // Devis 2.7, 5.5 — la réassignation d'une tâche est toujours tracée; le motif est
                // exigé par défaut, et l'établissement qui fait circuler ses tâches au fil des quarts
                // peut le rendre facultatif.
                .avecParametres(ChampDeConfiguration.booleen(MotifDeReassignation.PARAMETRE, true));
    }

    /**
     * Télésurveillance à domicile : mesures, protocoles, alertes, cohortes et file des alertes. Facultative depuis
     * ADR-0166 — hors du périmètre de l'appel d'offres XX977349 (addenda no 1, réponse 14) —, elle s'appuie sur la
     * prise en charge.
     */
    @Bean
    public DescripteurDeModule moduleTelesurveillance() {
        return DescripteurDeModule.declarer("telesurveillance", VERSION,
                Set.of("dossier-sante", "communication"),
                // Le dossier de télésuivi, l'aide à l'interprétation et les rappels de mesures lisent les mesures :
                // ils vivent ici, et le soutien à domicile ne dépend d'aucun d'eux (ADR-0166).
                Set.of("mesure", "protocole", "alerte", "cohorte", "tableaubord", "dossier", "interpretation",
                        "rappel"),
                false)
                .avecPermissions("alertes.consulter", "alertes.traiter", "cohorte.consulter", "protocoles.configurer",
                        "protocoles.consulter", "mesures.saisir", "mesures.saisir-pour-autrui", "suivis.inscrire",
                        "domicile.consulter", "interpretations.consulter", "interpretations.statuer",
                        "interpretations.demander", "consentement-aide.gerer", "rappels.consulter", "rappels.regler")
                .avecReferentiels("motif-de-fermeture-d-alerte")
                // ADR-0108 : délai de prise en charge de chaque niveau d'alerte, réglé par l'établissement.
                .avecParametres(DelaisDePriseEnCharge.champs().toArray(ChampDeConfiguration[]::new))
                // US-613 (ADR-0214) : les délais cibles se lisent au territoire de l'usager de l'alerte.
                .localisables(DelaisDePriseEnCharge.parametres());
    }

    /**
     * Le dossier de santé du soutien à domicile. L'aide à l'interprétation et le dossier de télésuivi, bâtis sur les
     * mesures, appartiennent à la télésurveillance depuis ADR-0166 : la chronologie les reçoit par un port, seulement
     * si celle-ci est offerte. Les formulaires cliniques viennent du module des questionnaires.
     */
    @Bean
    public DescripteurDeModule moduleDossierSante() {
        return DescripteurDeModule.declarer("dossier-sante", VERSION, Set.of(MODULE_PRISE_EN_CHARGE, "questionnaires"),
                // Plans d'intervention (critères 4.2 et 4.11, ADR-0030) : ils relient la liste des
                // problèmes du dossier aux interventions, et se lisent sous les mêmes portées.
                // Signature des documents cliniques (critère 4.8, ADR-0041) : elle porte sur les plans et les
                // fiches du dossier, sous les mêmes portées.
                // Pièces jointes (critère 3.7, ADR-0061) : documents et médias du dossier, sous les mêmes portées.
                Set.of("sante", "intervention", "plan", "signature", "piecejointe"), false)
                .avecPermissions("dossier.consulter", "dossier.consigner", "allergies.consigner",
                        "interventions.compter", "domicile.consulter",
                        "plans.consulter", "plans.rediger", "plans.confier", "plans.configurer", "signatures.consulter",
                        "signatures.signer",
                        "signatures.cosigner", "signatures.approuver", "signatures.configurer",
                        "pieces-jointes.consulter", "pieces-jointes.deposer")
                .avecReferentiels("type-d-intervention", "voie-d-administration", "type-de-consultation",
                        "voie-de-temperature", "source-de-la-medication", "categorie-d-allergie",
                        "criticite-d-allergie", "niveau-d-urgence", TypeDePlan.REFERENTIEL,
                        // Addenda 1, Q40 (ADR-0176) : adhésion observée à la prise, au suivi de la médication.
                        ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication.REFERENTIEL_DE_L_ADHESION,
                        ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe.REFERENTIEL)
                // Devis 4.6 (ADR-0039) — délai au-delà duquel une note est signalée tardive. Valeur de produit
                // (une journée), non un délai prescrit : aucune règle de tenue de dossier transmise ne le fixe
                // pour le SAD; l'établissement le règle (1 heure à 30 jours).
                .avecParametres(ChampDeConfiguration.entier(SeuilDeNoteTardive.PARAMETRE, 60, 43_200,
                        SeuilDeNoteTardive.DEFAUT_MINUTES))
                // US-613 (ADR-0214) : le seuil se lit au territoire de l'usager de la note.
                .localisables(SeuilDeNoteTardive.PARAMETRE);
    }

    @Bean
    public DescripteurDeModule moduleEducation() {
        return DescripteurDeModule.declarer("education", VERSION, Set.of("usager"),
                Set.of("education"), false)
                .avecPermissions("fiches.consulter", "fiches.publier", "fiches.remettre", "domicile.consulter");
    }

    @Bean
    public DescripteurDeModule moduleEspaceUsager() {
        return DescripteurDeModule.declarer("espace-usager", VERSION, Set.of("telesurveillance"),
                Set.of("espaceusager"), false)
                .avecPermissions("espace.consulter");
    }

    @Bean
    public DescripteurDeModule moduleObjetsConnectes() {
        return DescripteurDeModule.declarer("objets-connectes", VERSION, Set.of("telesurveillance"),
                Set.of("objetconnecte", "parc"), false)
                .avecPermissions("parc.consulter", "parc.gerer", "parc.attribuer", "parc.suivre", "parc.compter",
                        "appareils.consulter", "appareils.appairer", "catalogue.consulter", "console.utiliser");
    }

    @Bean
    public DescripteurDeModule moduleCommunication() {
        return DescripteurDeModule.declarer("communication", VERSION, Set.of(MODULE_PRISE_EN_CHARGE),
                Set.of("communication"), false)
                .avecPermissions("messages.echanger", "messages.ecrire-au-dossier", "appels.ouvrir", "appels.participer",
                        "appels.compter", "domicile.consulter",
                        // Addenda 1, Q35 (ADR-0182) : échanger entre intervenants; créer et animer un groupe transverse.
                        "echanges.participer", "echanges.animer")
                .avecReferentiels("nature-d-appel")
                .avecFonctionnalites(MessagerieAvecLUsager.FONCTIONNALITE.nom());
    }

    @Bean
    public DescripteurDeModule moduleRapports() {
        return DescripteurDeModule.declarer("rapports", VERSION, Set.of(MODULE_PRISE_EN_CHARGE),
                Set.of("rapport", "volumetrie", "evaluation", "analytique"), false)
                .avecPermissions("rapports.consulter", "rapports.produire", "donnees.extraire", "volumetrie.consulter",
                        // Critères 11.2 et 11.3 (ADR-0034) : détail nominatif, partage des vues, dictionnaire.
                        "detail.consulter", "vues.partager", "dictionnaire.consulter",
                        // Critère 11.3 (ADR-0098) : le constructeur de rapports sur les vues analytiques.
                        "analytique.construire",
                        // Addenda 1, Q33 (ADR-0175) : déclarer les cibles de Santé Québec.
                        "cibles.gerer")
                // Critère 11.3 (ADR-0098) : les trois mécanismes d'exploitation autonome, chacun choisi par
                // l'établissement, éteints par défaut.
                .avecParametres(ChampDeConfiguration.booleen(ActivationAnalytique.ACCES_EN_LECTURE, false),
                        ChampDeConfiguration.booleen(ActivationAnalytique.FLUX_ODATA, false),
                        ChampDeConfiguration.booleen(ActivationAnalytique.CONSTRUCTEUR, false))
                // US-567 (ADR-0167) : chaque type de rapport, que l'exploitation peut retirer à un établissement.
                .avecFonctionnalites(java.util.Arrays.stream(TypeRapport.values())
                        .map(type -> type.fonctionnalite().nom()).toArray(String[]::new));
    }

    /*
     * Seul réglage déclaré à ce jour, et à dessein : un réglage que rien ne lit tromperait
     * l'exploitant. Le moteur local est le seul livré; d'autres moteurs ne s'ajouteront à la liste
     * qu'avec l'autorisation écrite de l'organisme (Contrat 10.26, US-310). La validation humaine
     * des sorties n'est pas un réglage : le contrat l'impose (10.26.04 e).
     *
     * Soumis à l'autorisation (FONC-S13, ADR-0016) : ne s'active pas sans autorisation en vigueur
     * au registre, et cesse de servir à son retrait ou à son expiration.
     */
    @Bean
    public DescripteurDeModule moduleIaAssistance() {
        return DescripteurDeModule.declarer("ia-assistance", VERSION,
                Set.of("telesurveillance", "education"), Set.of("assistance"), false)
                .soumisALAutorisationIa()
                .avecPermissions("assistant.interroger", "syntheses.produire")
                .avecConfiguration(
                        ChampDeConfiguration.choix("moteur", "local", "local"));
    }

    /** Un catalogue incohérent (doublon, dépendance inconnue, cycle) empêche le démarrage. */
    @Bean
    public CatalogueDesModules catalogueDesModules(List<DescripteurDeModule> declarations) {
        return CatalogueDesModules.constituer(declarations);
    }

    @Bean
    public TraductionDesLibelles traductionDesLibelles() {
        return new TraductionParRessources();
    }

    @Bean
    public SynchroniserLeCatalogue synchroniserLeCatalogue(CatalogueDesModules catalogue,
                                                           DepotCatalogueDesModules depot,
                                                           TraductionDesLibelles traduction,
                                                           Clock horloge) {
        return new SynchroniserLeCatalogue(catalogue, depot, traduction, horloge);
    }

    @Bean
    public ConsulterLeCatalogue consulterLeCatalogue(DepotCatalogueDesModules depot,
                                                     TraductionDesLibelles traduction,
                                                     CatalogueDesModules catalogue) {
        return new ConsulterLeCatalogue(depot, traduction, catalogue);
    }

    /* Même fuseau que la garde : une valeur « à partir du 1er avril » s'applique à minuit à Québec. */
    @Bean
    public ParametresDEtablissement parametresDEtablissement(CatalogueDesModules catalogue, DepotParametres depot,
                                                             Clock horloge,
                                                             @Value("${telesoin.fuseau-horaire:America/Toronto}")
                                                             ZoneId fuseau) {
        return new ParametresDEtablissement(catalogue, depot, horloge.withZone(fuseau));
    }

    @Bean
    public GererLesParametres gererLesParametres(ParametresDEtablissement parametres, DepotParametres depot,
                                                 CatalogueDesModules catalogue, GardeDesModules garde,
                                                 TraductionDesLibelles traduction, ValeursOffertes offertes) {
        return new GererLesParametres(parametres, depot,
                new GererLesParametres.Declarations(catalogue, traduction, offertes), garde);
    }

    /* Critère 1.2 (ADR-0087) : un fichier de libellés incohérent empêche le démarrage. */
    @Bean
    public CatalogueDesLibelles catalogueDesLibelles() {
        return new CatalogueDesLibellesParRessources().charger();
    }

    @Bean
    public GererLesLibellesDeLInterface gererLesLibellesDeLInterface(CatalogueDesLibelles catalogue,
                                                                     DepotSurchargesDeLibelles depot, Clock horloge) {
        return new GererLesLibellesDeLInterface(catalogue, depot, horloge);
    }

    /* Critère 1.2 (ADR-0120) : la langue de l'interface retenue au profil. */
    @Bean
    public ChoisirLaLangueDuProfil choisirLaLangueDuProfil(CatalogueDesLibelles catalogue,
                                                           DepotPreferencesDeLangue depot) {
        return new ChoisirLaLangueDuProfil(catalogue, depot);
    }

    @Bean
    public PolitiqueDesMotsDePasse politiqueDesMotsDePasse(ParametresDEtablissement parametres,
                                                           EmpreinteMotDePasse empreintes) {
        return new PolitiqueDesMotsDePasse(parametres, empreintes);
    }

    @Bean
    public ConfigurerUnModule configurerUnModule(DepotEtablissements etablissements,
                                                 CatalogueDesModules catalogue,
                                                 DepotConfigurationsDesModules depot, Clock horloge,
                                                 TraductionDesLibelles traduction) {
        return new ConfigurerUnModule(etablissements, catalogue, depot, horloge, traduction);
    }

    /*
     * Les dates d'effet sont des dates du calendrier de chaque établissement, non de l'UTC : avec
     * l'horloge UTC de la plateforme, « aujourd'hui » basculerait à 19 h ou 20 h à Québec, et un
     * module activé pour le 1er mars s'ouvrirait la veille au soir. Ce calendrier est le fuseau que
     * l'établissement a fixé (DYN-05), lu par les paramètres d'établissement.
     */
    @Bean
    public GardeDesModules gardeDesModules(CatalogueDesModules catalogue, DepotModulesDuTenant depot,
                                           CalendrierDesEtablissements calendrier) {
        return new GardeDesModules(catalogue, depot, calendrier);
    }

    /** US-567, ADR-0167 : une fonctionnalité d'un module, retirée par l'exploitation dans ses réglages. */
    @Bean
    public GardeDesFonctionnalites gardeDesFonctionnalites(GardeDesModules modules, CatalogueDesModules catalogue,
                                                           DepotConfigurationsDesModules reglages) {
        return new GardeDesFonctionnalites(modules, catalogue, reglages);
    }

    @Bean
    public GererLesModulesDuTenant gererLesModulesDuTenant(DepotEtablissements etablissements,
                                                           DepotModulesDuTenant depot,
                                                           CatalogueDesModules catalogue,
                                                           CalendrierDesEtablissements calendrier) {
        return new GererLesModulesDuTenant(etablissements, depot, catalogue, calendrier);
    }

    /**
     * Au démarrage, le catalogue est aligné; un libellé manquant (RG-103-6) empêche le démarrage.
     *
     * <p>Un module retiré du code est signalé à l'exploitation (RG-103-5); le croisement avec les
     * tenants qui l'ont activé viendra avec l'activation par tenant (US-104).
     */
    @Bean
    public ApplicationRunner synchronisationDuCatalogue(SynchroniserLeCatalogue synchroniser) {
        return arguments -> {
            for (ModuleAuCatalogue retire : synchroniser.executer()) {
                JOURNAL.warn("Module « {} » absent de la version déployée, retiré le {}.",
                        retire.cle(), retire.retireA());
            }
        };
    }
}
