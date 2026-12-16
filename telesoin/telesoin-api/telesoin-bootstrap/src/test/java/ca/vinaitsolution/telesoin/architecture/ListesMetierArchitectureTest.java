package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * FONC-T03 (ADR-0004) — aucune liste métier en dur : chaque énumération du domaine est classée, et
 * la liste de celles qui restent à migrer vers un référentiel ne peut que raccourcir.
 *
 * <p>Trois classes, chacune motivée :
 * <ul>
 *   <li><strong>technique</strong> — l'ensemble des valeurs est défini par le code ou par une norme
 *       (protocole, unité, acte journalisé) : un établissement n'a rien à y ajouter;</li>
 *   <li><strong>cycle de vie</strong> — des états dont les transitions sont codées; ils relèvent des
 *       workflows configurables (US-208, DYN-08);</li>
 *   <li><strong>à migrer</strong> — une liste qu'un établissement devrait pouvoir administrer; elle
 *       deviendra un référentiel (US-203). Vide depuis ADR-0108 : toute nouvelle entrée relève le
 *       plafond, ce que le cliquet refuse.</li>
 * </ul>
 *
 * <p>Une énumération nouvelle et non classée fait échouer la construction : c'est à son auteur de
 * dire pourquoi elle n'est pas un référentiel. Une énumération migrée doit quitter la liste — le
 * plafond l'empêche d'y revenir.
 */
@DisplayName("Listes métier en dur (FONC-T03)")
class ListesMetierArchitectureTest {

    private static final Path DOMAINE = Path.of("..", "telesoin-domain", "src", "main", "java",
            "ca", "vinaitsolution", "telesoin", "domain");
    private static final Pattern ENUMERATION = Pattern.compile("\\benum ([A-Z][A-Za-z0-9]+)");

    private static final Map<String, String> TECHNIQUES = Map.ofEntries(
            // ADR-0141 : ce que les règles d'un type de prestataire peuvent ouvrir; chacune est lue par un geste du code
            // (une fonction du portail, un renseignement rédigé) — quoi ouvrir à quel type reste à l'établissement.
            Map.entry("partenaire/FonctionDuPortail", "fonctions du portail que le code offre et qu'une règle de type"
                    + " ouvre; une fonction ajoutée au référentiel ne serait offerte par aucun code"),
            Map.entry("partenaire/RenseignementDuDossier", "renseignements que la rédaction du portail sait retenir;"
                    + " une catégorie ajoutée au référentiel ne serait rédigée par aucun code"),
            // ADR-0234 (addenda no 3, Q16) : le second facteur exigé des comptes de partenaires; chaque valeur est un
            // facteur que le code sait vérifier, et « aucun » n'en est pas une.
            Map.entry("partenaire/SecondFacteurExige", "seconds facteurs que l'authentification sait vérifier; un facteur"
                    + " ajouté au référentiel ne serait vérifié par aucun code"),
            Map.entry("journal/ActeJournalise", "actes rattachés au code par @Journalise"),
            // US-630 (ADR-0250) : le bordereau du contrat fixe ses items et ses deux modèles de licence; le type de
            // suivi est la distinction que les items 11 et 12 facturent, et le calcul en dépend.
            Map.entry("facturationusagers/ModeleDeLicence", "modèles de licence du bordereau (items 5 à 10, 11 et 12)"),
            Map.entry("facturationusagers/TypeDeSuivi", "court et long terme des items 12 et 11 du bordereau"),
            Map.entry("facturationusagers/ItemDuBordereau", "items de licence du bordereau de prix du contrat"),
            Map.entry("journal/EcartDAncrage.Motif", "constats de la confrontation aux témoins externes, codés (ADR-0115)"),
            Map.entry("journal/NatureDAncrage", "nature technique du témoin déposé au coffre : tête ou ancre (ADR-0115)"),
            Map.entry("journal/MotifDeRupture", "constats de la vérification d'empreintes, codés"),
            Map.entry("plateforme/vhp/EtatDuModuleVhp", "issues d'une lecture du contrat de la plateforme VHP (ADR-0271)"),
            Map.entry("plateforme/vhp/PublicationDuManifesteVhp.Resultat", "résultats que le contrat de la plateforme "
                    + "VHP énumère (ADR-0271)"),
            Map.entry("plateforme/Surface", "mécanique de la navigation"),
            Map.entry("plateforme/TypeDeChamp", "types du schéma de configuration"),
            Map.entry("objetconnecte/ProtocoleTransport", "protocoles de transport normalisés"),
            Map.entry("objetconnecte/FormatMessage", "formats de trame décodés par le code"),
            Map.entry("objetconnecte/DecodeurZclIasZone.TypeDeZone", "norme Zigbee ZCL IAS Zone"),
            Map.entry("objetconnecte/ModeleAppareil.StatutCommercial", "état du catalogue fabricant"),
            Map.entry("rapport/TypeRapport", "chaque rapport est une requête codée"),
            // ADR-0098 : chaque nature est un prédicat SQL codé par l'adaptateur de lecture analytique.
            Map.entry("analytique/NatureDeColonne", "natures des colonnes des vues analytiques, déduites du type en base"),
            // ADR-0139 : chaque valeur est un rendu de l'écran ou une expression SQL codée par l'adaptateur agrégé.
            Map.entry("analytique/TypeDeGraphique", "formes de graphique, chacune un rendu codé de l'écran"),
            Map.entry("analytique/AgregatDeMesure", "fonctions d'agrégat SQL codées par l'adaptateur"),
            Map.entry("analytique/GranulariteDeRegroupement", "découpages du calendrier codés par l'adaptateur"),
            Map.entry("evaluation/JeuDeDonnees", "chaque jeu d'extraction est une requête codée"),
            Map.entry("identite/SecondFacteur.Etat", "sécurité de l'authentification"),
            // ADR-0025 : décisions de sécurité, non des listes de l'établissement.
            Map.entry("identite/AttestationRefusee.Motif", "contrôles du jeton d'identité, codés"),
            Map.entry("identite/DemandeDeFederation.Invite", "invites du protocole OpenID Connect"),
            Map.entry("identite/MotifDAccesLocal", "motifs fermés d'exception à la connexion institutionnelle"),
            Map.entry("identite/PorteeDuRole", "portée que le code d'autorisation sait vérifier (FONC-T01)"),
            Map.entry("identite/MethodeDAuthentificationDuClient", "méthodes d'authentification du client que le "
                    + "protocole OpenID Connect sait employer (ADR-0249)"),
            Map.entry("identite/DecisionSurProposition", "issues fermées d'une proposition de rôle (ADR-0249)"),
            Map.entry("identite/IssueDeLiaisonPreparee", "issues fermées d'une liaison préparée — consommée, révoquée, "
                    + "échue — que le code sait produire (ADR-0261)"),
            Map.entry("identite/VerificationDuFournisseur", "vérifications que l'essai du fournisseur sait faire "
                    + "(ADR-0249)"),
            // ADR-0040 : des calculs du domaine, non des listes de l'établissement — qui configure la gravité de
            // chaque conflit, et administre modes, priorités et compétences en référentiels.
            // ADR-0043 : les sept natures du critère 7.2 décident de la réalisation, de la justification et des
            // écarts; les libellés sont ceux du référentiel « statut-de-realisation ».
            Map.entry("servicerendu/NatureDeRealisation", "les sept natures du critère 7.2, chacune lue par le code"
                    + " (réalisation, justification, écarts); libellés et statuts au référentiel"),
            Map.entry("servicerendu/ModeDeConfirmation", "stratégies de confirmation codées (critère 7.6); l'établissement"
                    + " choisit celles qu'il offre"),
            Map.entry("servicerendu/NatureDEcart", "écarts calculés par le rapprochement (critère 7.4)"),
            // ADR-0103 : preuves des mécanismes de confirmation, décidées par le calcul ou par l'appareil.
            Map.entry("servicerendu/ConstatDePosition", "constat de la géolocalisation, calculé ou déclaré par "
                    + "l'appareil (critère 7.6)"),
            Map.entry("servicerendu/QualiteDuSignataire", "qui signe la confirmation : l'usager ou son représentant, "
                    + "écrit dans le récapitulatif scellé (critère 7.6)"),
            // ADR-0051 : l'état d'une intervention se dérive (occurrence, participants, dernier constat); rien ne
            // le saisit, et les natures constatées restent celles du référentiel « statut-de-realisation ».
            Map.entry("servicerendu/EtatDeLIntervention", "états dérivés par le suivi des interventions (critère "
                    + "5.6), jamais saisis; les libellés des constats sont ceux du référentiel"),
            Map.entry("servicerendu/SituationALaPlanification", "prévue, suspendue ou annulée : la situation d'une "
                    + "occurrence lue par la règle de l'état dérivé (critère 5.6)"),
            // ADR-0047 : le côté d'un message et la nature d'un avis sont lus par le code; les types de
            // partenaires et les natures de signalement sont des référentiels de l'établissement.
            Map.entry("partenaire/PorteeDeLaLecture", "portées qu'un accès en lecture au plan sait appliquer : les éléments"
                    + " qui concernent le partenaire, ou le plan complet si son type le montre (ADR-0178)"),
            Map.entry("partenaire/CoteDeLEchange", "côté de l'auteur d'un message sur un mandat : établissement ou"
                    + " partenaire, lu pour dire à chacun ce qui lui est adressé"),
            Map.entry("partenaire/NatureDAvis", "faits que le portail reconnaît et date pour aviser le partenaire"
                    + " (critère 8.6)"),
            Map.entry("partenaire/NatureDEchange", "faits déjà consignés que l'historique des échanges avec les"
                    + " partenaires sait lire, chacun lié à la fonction du portail qui l'ouvre (ADR-0196)"),
            // ADR-0096 : portées d'échange exigées par annotation sur chaque point d'entrée de l'API externe, et motifs
            // codés d'un jeton refusé, versés au journal technique seulement; aucun établissement n'y ajoute de valeur.
            Map.entry("clientexterne/ScopeDEchange", "portées de l'API d'échange externe, une par famille de points "
                    + "d'entrée qui l'exigent (critères 8.4 et 19.2, ADR-0096)"),
            Map.entry("clientexterne/JetonRefuse.Motif", "motifs codés du refus d'un jeton externe, lus par le "
                    + "journal technique (ADR-0096)"),
            // ADR-0095 : canaux, plateformes, sujets et issues de livraison des notifications poussées; chacun est lu
            // par un adaptateur ou un texte fixé dans le code (aucun texte libre, aucun renseignement de santé).
            Map.entry("notification/Canal", "canal d'envoi d'une notification : un adaptateur codé par canal "
                    + "(dans l'application, mobile) (ADR-0095)"),
            Map.entry("notification/JetonDAppareil.Plateforme", "plateforme de l'appareil dont la passerelle connaît "
                    + "le jeton (ADR-0095)"),
            Map.entry("notification/SujetDeNotification", "sujets dont le texte poussé est fixé par le code, sans "
                    + "renseignement de santé (critères 6.5 et 6.7, ADR-0095)"),
            Map.entry("notification/TentativeDeLivraison.Issue", "issues d'une tentative de livraison lues par le "
                    + "relais pour reprendre ou abandonner (ADR-0095)"),
            // ADR-0109 : issues d'un reçu de la passerelle mobile, déduites de son code d'erreur public.
            Map.entry("notification/ReleveDuRecu.Issue", "issues d'un reçu de la passerelle, déduites de son contrat "
                    + "public; l'appareil inconnu retire le jeton (ADR-0109)"),
            // ADR-0089, ADR-0094 : le verdict que l'analyseur antivirus rend, lu par le code pour admettre ou
            // refuser un fichier; aucun établissement n'y ajoute de valeur.
            Map.entry("antivirus/EtatDAnalyse", "verdicts de l'analyse antivirus d'un fichier reçu : non analysé, "
                    + "sain ou menace (critères 3.7 et 8.4)"),
            // ADR-0094 : les deux seules issues d'un fichier non analysé, lues par le contrôle à la réception.
            Map.entry("antivirus/RegleDesFichiersNonAnalyses", "refuser ou accepter en le signalant : la règle de "
                    + "configuration d'un fichier que l'analyseur n'a pas pu analyser (ADR-0094)"),
            Map.entry("partenaire/FormatDePieceDeposee", "liste blanche des formats qu'un partenaire peut déposer, "
                    + "reconnus par le code à leurs premiers octets (critère 8.4)"),
            Map.entry("continuite/VoieDeContinuite", "les deux gestes que la continuité sait faire devant une absence — "
                    + "transfert temporaire ou réaffectation à l'occurrence; le seuil, lui, est un attribut du référentiel "
                    + "(US-584, ADR-0186)"),
            Map.entry("continuite/NatureDeCharge", "nature de la charge d'un intervenant, une par module qui offre "
                    + "son adaptateur au transfert (critère 5.12, ADR-0044)"),
            Map.entry("tournee/NatureDOperation", "saisies de terrain rejouées chacune par un cas d'utilisation codé "
                    + "(critère 6.9, ADR-0050)"),
            Map.entry("tournee/IssueDeLOperation", "issue d'une saisie de terrain, lue par l'appareil pour effacer sa "
                    + "copie (critère 6.9, ADR-0050)"),
            Map.entry("tournee/DecisionDeReconciliation.Sens", "appliquer ou écarter : les deux seules issues d'une "
                    + "saisie de terrain en conflit (critère 6.9, ADR-0084)"),
            Map.entry("planification/FrequenceDeRecurrence", "fréquences FREQ de la RFC 5545 que le calcul des"
                    + " occurrences sait dérouler"),
            Map.entry("planification/NatureDeConflit", "contrôles codés à l'assignation (critère 5.3)"),
            Map.entry("planification/GraviteDeConflit", "avertir ou bloquer : les deux réponses du critère 5.3,"
                    + " choisies par nature dans les paramètres du module"),
            // US-582 et US-583 (ADR-0185) : des calculs du domaine; l'établissement en règle les seuils, non la liste.
            Map.entry("planification/EtatDEcheance", "échue ou à échoir : les deux états que le relevé des"
                    + " échéances calcule"),
            Map.entry("planification/RegleDeTravail", "règles de travail calculées à l'assignation; leurs seuils sont"
                    + " des paramètres du module"),
            // ADR-0042 : une valeur par port de lecture codé; l'établissement n'a pas de rubrique à ajouter.
            Map.entry("chronologie/RubriqueDuDossier", "rubriques du dossier, une par source de lecture codée"
                    + " (notes, fiches, plans, demandes, interventions planifiées, consentements, santé, fiche)"),
            Map.entry("chronologie/Signalement", "signalements calculés par les sources (note tardive, correction,"
                    + " annulation), non saisis"),
            // ADR-0054 : raisons constatées par le code de l'export (module, droit, rubrique non tenue).
            Map.entry("chronologie/RaisonDExclusion", "raisons d'exclusion d'une rubrique de l'export du dossier,"
                    + " constatées par le code, non saisies"),
            // ADR-0088 : une valeur par producteur codé derrière le port d'export du dossier.
            Map.entry("chronologie/FormatDuDossierExporte", "formats d'export du dossier, un par producteur codé"
                    + " (archive ZIP, FHIR R4)"),
            Map.entry("partage/ModeCollecte", "provenance d'une mesure, lue par le code"),
            Map.entry("tache/OrigineTache", "provenance d'une tâche, posée par le code qui la fait naître"
                    + " (questionnaire, aide à l'interprétation, saisie : MANUELLE par défaut) et lue par lui"
                    + " (décompte AD-30, destination du geste); aucun écran n'en fait choisir une"),
            Map.entry("usager/SourceUsager", "provenance d'une fiche, posée par le cas d'utilisation qui"
                    + " l'enregistre (saisie, dossier clinique, import de fichier); dit quelle identité croire"),
            Map.entry("protocole/Unite", "unités normalisées et leurs conversions"),
            Map.entry("protocole/Parametre", "paramètres physiologiques décodés et seuillés par le code"),
            Map.entry("questionnaire/TypeQuestion", "types de champ du moteur de questionnaire"),
            Map.entry("questionnaire/SerieDeQuestions", "gabarits de contenu livrés avec le produit (questions,"
                    + " aides, choix typés), que le pilote insère puis modifie dans son brouillon : la part"
                    + " administrable existe déjà (éditeur de questionnaires, versions publiées); un référentiel ne"
                    + " porte que libellés et attributs scalaires, il ne saurait tenir une série de questions"),
            Map.entry("parc/FamilleAppareil", "classe des modèles déclarés avec leur décodeur (CatalogueDesModeles)"
                    + " et publiée au contrat d'intégration des fabricants; le simulateur en tire la caractéristique"
                    + " GATT normalisée (Bluetooth SIG) ou la zone ZCL, et ses paramètres sont ceux que le code décode :"
                    + " une famille créée par l'établissement n'aurait ni décodeur, ni trame, ni place au contrat"),
            Map.entry("questionnaire/Licence", "droit d'usage d'un instrument validé"),
            Map.entry("questionnaire/Destination", "aiguille le formulaire vers l'espace de l'usager ou de l'intervenant"),
            Map.entry("sante/SystemeDeCodage", "systèmes de codage normalisés"),
            Map.entry("assistance/ReponseDUsage.Issue", "issue d'un algorithme"),
            Map.entry("usager/RapprochementUsager.Issue", "issue d'un algorithme"),
            // ADR-0128 : le format de démarrage est celui de Télésoin, publié en gabarit; ses issues sont calculées.
            Map.entry("demarrage/ColonneDeDemarrage", "colonnes du format de démarrage publié, lues par le contrôle"),
            Map.entry("demarrage/IssueDeLigne", "issue d'un algorithme : contrôle et rapprochement d'une ligne"),
            Map.entry("demarrage/IssueDuSuivi", "issue d'un algorithme : suivi à ouvrir, déjà ouvert ou aucun"),
            Map.entry("plateforme/RapportDApplication.Issue", "issue de l'application d'un modèle"),
            Map.entry("plateforme/CategorieDeRenseignements", "catégories du contrat : RP, RS, confidentiels (10.26.02 b)"),
            Map.entry("plateforme/NatureDeLaDecisionIa", "restriction ou retrait, prévus au contrat (10.26.03)"),
            Map.entry("plateforme/EtatDeLAutorisationIa", "état calculé d'une autorisation, non saisi"),
            Map.entry("plateforme/SituationDeLIa", "situation calculée d'un établissement au regard de l'IA"),
            Map.entry("plateforme/AssujettissementALAutorisationIa",
                    "déduit du code en service (module ou moteur déclaré), jamais saisi (ADR-0020)"),
            // ADR-0039, ADR-0056 : dit à quel catalogue appartient la référence d'une règle; les champs d'exercice,
            // eux, sont des valeurs du référentiel « profession ».
            Map.entry("exercice/NatureDeConsignation", "type de note, formulaire, type de plan ou paramètre mesuré :"
                    + " les catalogues où vit la référence d'une règle de consignation (4.1, 4.7; ADR-0056), lus par le"
                    + " code"),
            // ADR-0038 : les rubriques et les publics sont ceux que nomme le critère 15.3 du Devis.
            Map.entry("plateforme/RubriqueDeNote", "nouveautés, modifications, impacts connus, actions attendues : les"
                    + " quatre rubriques exigées par le Devis (15.3); la publication en exige une des deux premières"),
            // ADR-0086 : chaque nature est lue par le code au démarrage, qui garde la frontière de la production.
            Map.entry("plateforme/NatureDEnvironnement", "production, test, formation, développement : la nature d'une"
                    + " base et d'une instance, confrontées au démarrage (16.12)"),
            Map.entry("plateforme/PublicDeLaNote", "utilisateurs ou administrateurs : les deux publics que nomme le"
                    + " Devis (15.3)"),
            Map.entry("securite/EtatDeLaMesure", "mesure prise ou envisagée, les deux cas du contrat (10.23.05 b vi)"),
            Map.entry("securite/RubriqueDuSignalement", "rubriques i à vi du signalement, fixées par le contrat (10.23.05 b)"),
            Map.entry("securite/EtapeDeLEvenement", "étape calculée de ce qui est inscrit, non saisie"),
            Map.entry("securite/RegleDeDetection", "chaque règle est une lecture codée des traces de la plateforme"),
            Map.entry("securite/DecisionDeQualification", "ouvrir ou écarter une détection : décision binaire"),
            Map.entry("donnees/PorteeDeLaDestruction", "un usager en cours de contrat, tout l'établissement à son terme : les deux cas du contrat (10.23.06 a et b)"),
            Map.entry("interpretation/SyntheseClinique.Declencheur", "sortie de l'aide à l'interprétation"),
            Map.entry("interpretation/PisteClinique.Certitude", "sortie de l'aide à l'interprétation"),
            Map.entry("interpretation/NiveauDePreoccupation", "sortie de l'aide à l'interprétation, posée par le"
                    + " rédacteur — règles de InterpreteCliniqueLocal.niveau, ou schéma imposé au modèle (RedactionJson,"
                    + " ADR-0020) —, jamais choisie par une personne; chaque valeur porte une règle que le code connaît :"
                    + " la gravité trie la file de revue (Repositories.enAttenteDeRevue), « à évaluer » exige une"
                    + " conduite à tenir (SyntheseClinique), le rédacteur local en tire recommandations et résumés, et"
                    + " l'écran son ton; une valeur ajoutée ne serait ni produite, ni rangée, ni contrôlée, et les"
                    + " synthèses qui la portent sont en ajout seul (Liquibase 062)"),
            Map.entry("communication/Message.RoleAuteur", "structure d'une conversation"),
            Map.entry("communication/PolitiqueEnregistrement", "règle de sécurité des appels"),
            Map.entry("communication/CanalCommunication", "chaque canal aiguille vers une passerelle d'envoi codée "
                    + "(PasserelleDEnvoi.canal()), et AD-18 fixe ceux qui peuvent porter du clinique : un canal "
                    + "créé par l'établissement n'aurait ni transport ni garantie"),
            // Addenda 1, Q35 (ADR-0182) : les échanges entre intervenants.
            Map.entry("communication/echanges/NatureDuFil", "chaque nature a sa règle de composition, lue par le code "
                    + "(équipe : l'organisation; transverse : ses modérateurs; à deux : deux personnes)"),
            Map.entry("communication/echanges/RoleDansLeFil", "le modérateur tient la liste et supprime un message : "
                    + "un rôle ajouté n'aurait aucun droit codé"),
            Map.entry("communication/echanges/Reaction", "ensemble fermé : une réaction libre deviendrait un second "
                    + "canal de messages (ADR-0182)"),
            Map.entry("communication/echanges/FormatDePiece", "formats reconnus au contenu par une signature codée"),
            Map.entry("communication/RoleCorrespondant", "titre calculé par le code selon la provenance du "
                    + "correspondant (l'usager, l'équipe de l'épisode, un consentement — par l'attribut "
                    + "titreDuCorrespondant de son type de bénéficiaire), jamais saisi : une valeur ajoutée ne serait "
                    + "attribuée à personne"),
            Map.entry("consentement/AccesAuDossier.Action", "actions d'accès contrôlées par le code"),
            // ADR-0028 : les finalités sont un référentiel (finalite-de-consentement); restent codés les
            // traitements qui les consultent et les trois actes qui font l'historique.
            Map.entry("consentement/TraitementSoumisAuConsentement", "chaque valeur désigne un traitement codé qui"
                    + " consulte ConsentementsParFinalite avant d'agir; une finalité s'y rattache par son attribut"
                    + " traitementConcerne, et une valeur ajoutée par l'établissement ne serait consultée par aucun code"),
            Map.entry("consentement/DeclarationDeConsentement.Nature", "accord, refus, révocation : les trois actes"
                    + " dont le code tire l'état et les enchaînements admis (HistoriqueDuConsentement)"),
            // ADR-0029 : la file et l'historique des demandes lisent ces valeurs, aucune n'est saisie.
            Map.entry("demande/CategorieDeFile", "vues de la file de travail (critère 2.1), chacune une règle "
                    + "calculée par le code (DemandeDeService.relevDe) et traduite en clause par le dépôt"),
            Map.entry("demande/EvenementDeDemande.Nature", "nature d'une ligne d'historique, posée par le geste qui "
                    + "la produit; les jalons du critère 2.3 se lisent par elle"),
            // ADR-0030 : les types de plan sont un référentiel (type-de-plan); restent codées la sorte de
            // responsable, que le code vérifie chacune à sa façon, et la nature d'un changement, calculée.
            Map.entry("plan/Responsable.Nature", "chaque nature dit comment le code vérifie la référence : un compte"
                    + " actif, une équipe active, ou rien pour un partenaire nommé (SaisieDesPlans); une nature ajoutée"
                    + " ne serait vérifiée par aucun code"),
            Map.entry("plan/ComparaisonDeVersions.Nature", "nature d'un changement calculée par la comparaison de"
                    + " deux versions, jamais saisie"),
            // ADR-0142 : les rubriques et les champs d'un plan normé sont administrés (gabarits importés); restent
            // codées les deux formes que le code sait vérifier et les trois natures de valeur qu'il sait lire.
            Map.entry("plan/NatureDeSection", "forme d'une section que le code vérifie chacune à sa façon : la grille"
                    + " des éléments du modèle, ou un registre d'inscriptions closes sans s'effacer (GabaritDePlan)"),
            Map.entry("plan/NatureDeChamp", "nature d'une valeur saisie que le code sait lire et vérifier : texte,"
                    + " date ou heure ISO"),
            Map.entry("plan/ComparaisonDeVersions.NatureDInscription", "changement d'une inscription calculé par la"
                    + " comparaison de deux versions, jamais saisi"),
            // ADR-0036 : les catégories du calendrier sont un référentiel (categorie-de-conservation); restent
            // codés ce que la plateforme sait épurer et les faits qu'elle sait dater.
            Map.entry("conservation/ObjetConserve", "chaque objet désigne un traitement codé (destruction du dossier"
                    + " par le moteur de destruction, épuration du journal sous ancre); une catégorie s'y rattache par"
                    + " son attribut objetConserve, et un objet ajouté ne serait épuré par aucun code"),
            Map.entry("conservation/PointDeDepart", "chaque point de départ est une date que le code sait lire"
                    + " (FaitsDeConservation); une valeur ajoutée ne serait datée par rien"),
            Map.entry("conservation/IssueDeLEpuration", "issue constatée par l'exécution d'une épuration, jamais"
                    + " saisie"),
            // ADR-0092 : ce que la plateforme sait faire à l'échéance, et les formats de l'export qu'elle sait sceller.
            Map.entry("conservation/ActionALEcheance", "chaque sort désigne un traitement codé (moteur de destruction,"
                    + " ou paquet scellé et lecture seule); un sort ajouté ne serait exécuté par aucun code"),
            Map.entry("conservation/FormatDuPaquetDArchive", "formats de l'export du dossier qu'un producteur codé"
                    + " réalise (FormatDuDossierExporte); la configuration en choisit un"),
            // ADR-0138 : les lieux d'archivage que l'établissement déclare; chacun dit si la plateforme sait y conduire
            // le paquet, et un lieu ajouté ne serait atteint par aucun adaptateur.
            Map.entry("conservation/LieuDArchivage", "chaque lieu désigne une destination que le code sait ou non"
                    + " atteindre (estBranche); le paramètre archivageLieu en choisit un"),
            // ADR-0034 : ce qu'un écran de rapport sait faire d'une colonne, et à qui une vue se montre.
            Map.entry("rapport/OperateurDeFiltre", "comparaisons que le code applique à une cellule"
                    + " (FiltreDeColonne); une comparaison ajoutée ne serait appliquée par aucun code"),
            Map.entry("rapport/SensDuTri", "les deux sens d'un tri"),
            Map.entry("rapport/PorteeDuPartage", "règles de visibilité d'une vue enregistrée que le code vérifie"
                    + " (VueEnregistree.estVisiblePar), comme la portée d'un rôle"),
            // Addenda 1, Q33 (ADR-0175) : les indicateurs des cibles de Santé Québec sont calculés par le code; les
            // cibles elles-mêmes, et les programmes, services et priorités qu'elles visent, sont à l'établissement.
            Map.entry("rapport/IndicateurCible", "chaque indicateur est un calcul codé (IndicateursDAttente) lu par un"
                    + " rapport du catalogue; un indicateur ajouté ne serait calculé par aucun code"),
            Map.entry("rapport/IndicateurCible.Unite", "l'unité que le calcul de l'indicateur produit"),
            Map.entry("rapport/StatistiqueCiblee", "statistiques que le code calcule (StatistiquesDAttente.valeur)"),
            Map.entry("rapport/NiveauDeRegroupement", "niveaux de ventilation que le calcul applique; les valeurs de"
                    + " chaque niveau sont des référentiels de l'établissement"),
            Map.entry("rapport/CiblesDeLEtablissement.Etat", "états qu'une version de cible tire de sa validité et des"
                    + " versions plus récentes, calculés et jamais saisis"),
            Map.entry("rapport/StatutALaCible", "résultat de la comparaison d'une mesure à sa cible, calculé"),
            Map.entry("rapport/TrancheDAttente", "colonnes déclarées du rapport de la durée de l'attente; bornes de"
                    + " présentation, non des cibles, à valider par l'organisme (ADR-0175)"),
            Map.entry("rapport/IndicateursDAttente.MesureDeLAttente", "les deux mesures que le calcul produit : en cours"
                    + " et écoulée"),
            // ADR-0037 : liste fermée et courte, chaque portée désignant une lecture codée.
            Map.entry("soutien/PorteeDuSoutien", "chaque portée désigne une lecture codée (AgirSousAccesDeSoutien);"
                    + " une portée ajoutée n'ouvrirait rien, et en ouvrir une est une décision de sécurité (Devis 16.7)"),
            Map.entry("soutien/NatureDeLaDecision", "approbation, refus, révocation : les trois actes dont le code"
                    + " tire la situation d'un accès et l'ordre admis (AccesDeSoutien)"),
            // ADR-0041 : les étapes et issues d'une signature sont l'ordre que le code impose; ce que chaque
            // étape exige (rôle, présence) se configure par la règle versionnée, non par ces listes.
            Map.entry("signature/Etape", "nature d'un acte — signature de l'auteur, cosignature, approbation —; combien"
                    + " d'étapes, dans quel ordre et pour quels groupes se configure par la matrice (ADR-0173)"),
            Map.entry("signature/Issue", "accordée ou refusée : un refus clôt le circuit (DossierDeSignature)"),
            // ADR-0173 : à qui une étape du circuit est confiée; quels rôles et quelles équipes existent se configure
            // ailleurs (rôles d'établissement, structure organisationnelle), et l'étape les nomme par la matrice.
            Map.entry("signature/GroupeDeSignataires.Nature", "rôle ou équipe : les deux sources d'appartenance que le"
                    + " code sait lire (Intervenant); les groupes eux-mêmes sont des données de l'établissement"),
            Map.entry("signature/IssueDeSignaturePersonnelle.Statut", "états d'une enveloppe du fournisseur vus de "
                    + "Télésoin (ADR-0126) : en cours, signée, refusée, expirée, annulée; ce sont ceux du fournisseur, "
                    + "traduits par son adaptateur"),
            Map.entry("signature/SignaturePersonnelleEnCours.Etat", "cycle de vie d'une signature personnelle "
                    + "(ADR-0126) : seuls EN_COURS et SIGNEE attendent; l'état CONCLUE suit la consignation de l'acte"),
            // ADR-0242 : chaque usage est un point du code qui signe; la voie de chacun est un paramètre de
            // l'établissement, non cette liste.
            Map.entry("signature/UsageDeSignature", "usages que le code signe — sceau des actes et du manifeste, "
                    + "signature personnelle, signature sur place —, chacun réglé par son paramètre (US-636)"),
            // ADR-0273 : un document de plus est une source de plus dans le code; l'exigence de chacun est un paramètre.
            Map.entry("signature/DocumentAHorodater", "documents que le code fait signer, et l'horodatage que l'analyse "
                    + "recommande; l'établissement règle chacun par son paramètre (US-653)"),
            Map.entry("signature/ExigenceDHorodatage", "les trois conduites du scellement — signature seule, horodaté "
                    + "si l'autorité répond, obligatoire —, valeurs du paramètre de l'établissement (US-653)"),
            // ADR-0100 : vocabulaire fixé par le Contrat et par Alertmanager, non par l'établissement.
            Map.entry("incident/GraviteDIncident", "priorités P1 à P4 du Contrat 10.19.03, dont le code tire la cible"
                    + " de rétablissement; portées par l'étiquette « gravite » des règles versionnées"),
            Map.entry("incident/EtatDuSignal", "déclenchée ou résolue : les deux états d'une alerte d'Alertmanager"),
            // ADR-0105 : vocabulaire du Contrat 10.19 et du processus de soutien du fournisseur, commun à tous les
            // établissements — la file du soutien les lit tous ensemble.
            // ADR-0187 : vocabulaire du Devis 14.8 et 17.1, et des issues d'un envoi; le code en tire le préavis.
            Map.entry("travaux/EnvironnementDesTravaux", "environnements du Devis 14.8 (Test/Formation, Production),"
                    + " dont le code tire le préavis en jours ouvrables"),
            Map.entry("travaux/NatureDeLAvis", "annonce ou annulation : les deux gestes qui font partir un avis"),
            Map.entry("travaux/IssueDeLAvis", "issues techniques d'un envoi au relais de courriel, ou absence de"
                    + " contact déclaré"),
            Map.entry("billetterie/PrioriteDeSoutien", "niveaux 1 à 4 du Contrat 10.19.01, dont le code tire les"
                    + " urgences (10.19.02) et les cibles réglées par priorité"),
            Map.entry("billetterie/CategorieDeDemande", "catégories de la qualification du processus de soutien du"
                    + " fournisseur (12 § 1), communes à la plateforme; « incident » est posée par la supervision"),
            Map.entry("billetterie/NatureDeLEvenement", "faits de l'historique d'une demande, chacun posé par un geste"
                    + " codé (BilletDeSoutien) et rejoué pour en déduire l'état"),
            // ADR-0108 : migrations partielles. Ce qu'un établissement règle est administré; les valeurs que le
            // code d'autorisation ou de priorisation désigne restent codées.
            Map.entry("partage/Role", "rôles de départ que désignent les décisions d'autorisation codées"
                    + " (exigerPermission en repli, licences, super-administration); les rôles de l'établissement"
                    + " — nom, permissions, portée — sont administrés (DYN-04, RoleDEtablissement, /roles)"),
            Map.entry("alerte/NiveauAlerte", "quatre niveaux ordonnés que les règles d'alerte communes désignent"
                    + " et que la file trie en base (priorisation clinique, avis 10.1); libellés (clés alerte.niveau.*)"
                    + " et délais de prise en charge (paramètres du module telesurveillance) administrés"));

    private static final Map<String, String> CYCLES_DE_VIE = Map.ofEntries(
            Map.entry("servicerendu/ServiceRendu.Situation", "en vigueur, remplacée, en attente ou refusée : se"
                    + " déduit des versions et des décisions (ADR-0043)"),
            Map.entry("plateforme/EtatDeLaNote", "brouillon, puis publiée et figée : la publication se décide par le"
                    + " code (NoteDeVersion.publier) avant la date d'effet (ADR-0038)"),
            Map.entry("alerte/EtatAlerte", "US-208"),
            Map.entry("notification/EnvoiDeNotification.Etat", "à livrer, livré ou abandonné : se déduit des "
                    + "tentatives du relais (ADR-0095)"),
            Map.entry("demande/NatureDeDemande", "natures que lit le code; les états d'une demande sont ceux du "
                    + "cycle de vie configuré par l'établissement (DYN-08, ADR-0029)"),
            Map.entry("demande/StatutDOrientation", "proposée puis une réponse unique, dont l'acceptation seule "
                    + "change l'équipe de la demande (ADR-0029)"),
            Map.entry("partenaire/EtatDeLAccesAuPlan", "états qu'un accès au plan reçoit du calcul : en vigueur, échu à"
                    + " sa date de fin, retiré (ADR-0178)"),
            Map.entry("partenaire/StatutDuPartenaire", "actif ou suspendu, en versions de la fiche : la suspension"
                    + " ferme le portail et les orientations (ADR-0047)"),
            Map.entry("tenant/EtatDuTenant", "US-208 — cycle de vie plateforme (DYN-SA-02)"),
            Map.entry("route/RaisonDeNonAffectation", "raisons qu'un code reconnaît quand une intervention reste hors des "
                    + "routes (critère 6.7, ADR-0062)"),
            Map.entry("route/VersionDePlan.Origine", "ce qui produit une version de plan, au code (ADR-0062)"),
            Map.entry("route/BilanDeReprise.Declencheur", "qui lance un passage de la reprise des tracés, au code "
                    + "(ADR-0144)"),
            Map.entry("route/BilanDeReprise.Statut", "états d'un passage de la reprise des tracés, que le code décide "
                    + "(ADR-0144)"),
            Map.entry("route/ReconstitutionDeTrace.Issue", "issues d'une route reprise, que le moteur d'itinéraires "
                    + "décide (ADR-0144)"),
            Map.entry("interfacage/CodeDErreurHl7", "codes de la table HL7 0357 que l'émetteur reconnaît (ADR-0063) : une "
                    + "norme, non une liste de l'établissement"),
            Map.entry("interfacage/CodeDAccuse", "codes d'accusé HL7 v2 (MSA-1) de la norme (ADR-0063)"),
            Map.entry("interfacage/StatutDeMessage", "ce qu'il est advenu d'un message, que le moteur décide (ADR-0063)"),
            Map.entry("interfacage/DirectionDeMessage", "sens d'un message d'interface (ADR-0063)"),
            Map.entry("facturation/UniteDeTarif", "unités qu'un tarif d'entente connaît et que le rapprochement calcule "
                    + "(ADR-0067)"),
            Map.entry("facturation/EcartDeFacture", "écarts que le rapprochement d'une facture détecte, au code (ADR-0067)"),
            Map.entry("facturation/ChampDeFacture", "champs que la lecture d'une facture connaît, au code (ADR-0110)"),
            Map.entry("facturation/EncodageDeFacture", "encodages que la lecture décode (ADR-0110)"),
            Map.entry("facturation/SeparateurDeChamps", "séparateurs que la lecture découpe (ADR-0110)"),
            Map.entry("facturation/SeparateurDecimal", "écritures de nombre que la lecture connaît (ADR-0110)"),
            Map.entry("facturation/SeparateurDeMilliers", "écritures de nombre que la lecture connaît (ADR-0110)"),
            Map.entry("facturation/UniteDeMontant", "unités de montant que la lecture convertit (ADR-0110)"),
            Map.entry("facturation/UniteFacturee", "unités de quantité que la lecture convertit; les codes du "
                    + "prestataire qui les disent sont configurés par l'établissement (ADR-0110)"),
            Map.entry("facturation/FactureDePrestataire.Issue", "issues d'une décision sur une facture (ADR-0067)"),
            Map.entry("facturation/FaitsDuPrestataire.RenduPar", "qui a rendu un service, vu du prestataire qui "
                    + "facture : lui ou un autre, que la règle de conciliation lit (ADR-0216)"),
            Map.entry("route/ApplicationDuPlan.RaisonDeMaintien", "raisons, au code, de ne pas réaffecter une "
                    + "intervention du plan (ADR-0069)"),
            Map.entry("planification/StatutAuReleve", "prévu, déplacé, suspendu ou annulé : se déduit de l'occurrence,"
                    + " valeurs figées du format publié du relevé des horaires (17.6, ADR-0231)"),
            Map.entry("planification/AnomaliesDePlanification.Nature", "natures d'anomalie que le calcul détecte : non "
                    + "assignée, chevauchement, impossible à placer (ADR-0072)"),
            Map.entry("route/RouteExecutee.Ponctualite", "ponctualités qu'une étape exécutée reçoit du calcul : à "
                    + "l'heure, en retard, en avance, non constatée (ADR-0070)"),
            Map.entry("route/AvisDAffectation.Nature", "une intervention confiée ou retirée : le sens d'un avis "
                    + "(ADR-0069)"),
            Map.entry("usager/DoublonDUsagers.Origine", "origines d'un doublon que le code reconnaît : messages A40, A24 "
                    + "ou rapprochement (ADR-0065)"),
            Map.entry("usager/DoublonDUsagers.Etat", "états d'un doublon que ses gestes produisent (ADR-0065)"),
            Map.entry("usager/NatureDInvitation", "destinataires qu'une invitation au portail sait viser — l'usager ou "
                    + "un nouveau proche —, chacun avec ses propres règles d'émission (US-642, ADR-0244)"),
            Map.entry("usager/EtatDeLInvitation", "états qu'une invitation au portail reçoit du calcul, à un instant "
                    + "donné : active, échue, révoquée, consommée (US-642)"),
            Map.entry("usager/CanalDeRemise", "canaux de remise d'une invitation que le code sait servir — courriel, "
                    + "texto, lettre, écran —, chacun lié à un adaptateur et à la règle des deux canaux (US-644)"),
            Map.entry("usager/LangueDeLInvitation", "langues dans lesquelles les gabarits d'invitation sont rédigés "
                    + "(fr-CA, en-CA), chacune liée à son fichier de messages (US-644)"),
            Map.entry("usager/PartDeLInvitation", "parts d'une invitation qu'un message porte — le lien ou le code —, "
                    + "chacune avec son gabarit et sa règle de canal (US-644)"),
            Map.entry("identite/MotifDeSuspension", "motifs de suspension d'un compte que le code sait lever ou "
                    + "maintenir — fusion de dossiers, fin du suivi, décès, inaptitude —, chacun lié à son geste de "
                    + "rétablissement (US-647, US-645, US-646)"),
            Map.entry("usager/MotifDeFinDeRepresentation", "motifs de fin d'une représentation que le code pose — "
                    + "retrait par l'équipe, échéance de revue dépassée, seuil d'âge atteint (US-646)"),
            Map.entry("usager/EtatDeLaRepresentation", "états d'une représentation que le code calcule de son lien, "
                    + "de son échéance de revue et de sa fin (US-646)"),
            Map.entry("identite/ModeDeVerificationDIdentite", "modes de vérification d'identité que le code sait "
                    + "exiger avant la réinitialisation du second facteur — en personne, par questions (US-645)"),
            Map.entry("usager/FinDuSuiviDuCompte.Decision", "décisions que le calcul de la fin du suivi produit — "
                    + "aucune, suspendre, réactiver —, chacune liée à un geste sur le compte (US-645)"),
            Map.entry("usager/FinDuSuiviDuCompte.EtatDuCompte", "états du compte que le calcul de la fin du suivi "
                    + "distingue — actif, suspendu pour la fin du suivi, autre (US-645)"),
            Map.entry("identite/NatureDAvisAuCompte", "natures d'avis au compte que le code sait rédiger — dossier "
                    + "regroupé, autre compte suspendu, fusion annulée —, chacune avec son libellé (US-647)"),
            Map.entry("identite/EffetDeLaFusionSurLesComptes", "effets d'une fusion sur les comptes que le calcul "
                    + "produit — aucun, redirigé, suspendu, rétabli — affichés au personnel (US-647)"),
            Map.entry("usager/OrigineDeLInvitation", "origines d'une invitation que le code distingue — geste du "
                    + "personnel ou demande de l'usager —, la seconde imposant le second facteur (US-643, US-650)"),
            Map.entry("usager/EtatDeLaDemandeDAcces", "états qu'une demande d'accès au portail reçoit de ses gestes — "
                    + "en attente, acceptée, rejetée —, chacun décidant de ce que la file permet encore (US-650)"),
            // ADR-0243 : chaque présentation est un comportement du code; le choix entre elles est un paramètre de
            // l'établissement, non cette liste.
            Map.entry("usager/PresentationDesFusions", "présentations d'un dossier fusionné que le code sait rendre — "
                    + "redirection, vue regroupée —, retenue par le paramètre presentationDesDossiersFusionnes (US-637)"),
            Map.entry("sante/IssueDAdministration", "issues d'une administration (prévue, donnée, non donnée), chacune"
                    + " décidant des champs exigés et de l'acte soumis au champ d'exercice (ADR-0176)"),
            Map.entry("usager/Periodicite", "unités de mesure des heures autorisées (semaine, mois), chacune avec son "
                    + "plafond du calendrier : non une liste de l'établissement (ADR-0174)"),
            Map.entry("usager/HistoriqueDesAutorisationsDHeures.Etat", "états qu'une autorisation d'heures reçoit du "
                    + "calcul, un jour donné : à venir, en vigueur, échue, remplacée (ADR-0174)"),
            Map.entry("usager/ChampRsipa", "renseignements que la lecture d'un fichier du RSIPA sait lire, au code; leurs "
                    + "colonnes sont nommées par l'établissement (ADR-0177)"),
            Map.entry("usager/EncodageRsipa", "encodages que la lecture d'un fichier du RSIPA décode (ADR-0177)"),
            Map.entry("usager/SeparateurRsipa", "séparateurs que la lecture d'un fichier du RSIPA découpe (ADR-0177)"),
            Map.entry("usager/EcritureDesDatesRsipa", "écritures de jour que la lecture d'un fichier du RSIPA connaît, "
                    + "sans motif libre (ADR-0177)"),
            Map.entry("usager/MotifRsipa", "motifs qu'une ligne d'un fichier du RSIPA reçoit de la lecture ou de "
                    + "l'appariement, au code (ADR-0177)"),
            Map.entry("usager/IssueRsipa.Nature", "issues qu'une ligne d'un fichier du RSIPA reçoit du calcul : à verser, "
                    + "déjà versée, ambiguë, rejetée (ADR-0177)"),
            Map.entry("interfacage/FaitICLSC.Nature", "natures de statistique que l'addenda 1 fixe (Q23) : "
                    + "intervention ou correction, que le message HL7 porte (ADR-0170)"),
            Map.entry("interfacage/FaitICLSC.TypeDIntervention", "directe ou indirecte, que l'addenda 1 nomme (Q23); "
                    + "l'attribut « direct » du mode d'intervention, référentiel de l'établissement, en décide (ADR-0170)"),
            Map.entry("interfacage/NatureDeSituation", "changements de situation que le Devis nomme (critère 5.4) et "
                    + "le congé temporaire des ADT A21 et A22 (critère 19.9, ADR-0232); les codes qui les lisent sont "
                    + "des paramètres de l'établissement (ADR-0063)"),
            Map.entry("interfacage/FaitRecuDICLSC.Nature", "natures de fait que le format de réception d'I-CLSC porte "
                    + "(ADR-0112)"),
            Map.entry("interfacage/FaitICLSCPropose.Issue", "issues d'une décision que le code réalise : accepter "
                    + "ou écarter (ADR-0112)"),
            Map.entry("interfacage/ChangementDeSituation.Issue", "issues d'une décision que le code réalise : suspendre "
                    + "ou écarter (ADR-0063)"),
            Map.entry("piecejointe/FormatDeFichier", "formats que le code sait reconnaître à leurs premiers octets "
                    + "(critère 3.7, ADR-0061) : une signature par format, non une liste de l'établissement"),
            Map.entry("piecejointe/FormatDeFichier.Famille", "familles de formats que l'attribut « formats » d'une "
                    + "catégorie désigne (ADR-0061)"),
            Map.entry("cles/NatureDEvenementDeCle", "étapes du cycle de vie d'une clé que le code réalise (Devis 16.10, "
                    + "ADR-0060) : génération, rotation, destruction"),
            Map.entry("questionnaire/StatutDeSaisie", "en cours, puis finalisée en fiche ou abandonnée, une fois : "
                    + "transitions codées de la saisie progressive (critère 4.5, ADR-0032), verrouillées en base (079)"),
            Map.entry("intervention/StatutDeBrouillon", "en cours, puis inscrit en note ou supprimé, une fois : "
                    + "transitions codées du brouillon de note (critère 4.5, ADR-0057), verrouillées en base (100)"),
            Map.entry("intervention/VersionDeGabarit.Etat", "proposée, retrait prévu ou retirée : position d'une "
                    + "version de gabarit par rapport à son retrait daté, calculée (critère 4.10, ADR-0219)"),
            Map.entry("donnees/AlgorithmeDeLaCle", "familles d'algorithmes OpenPGP et seuils de force fixés par la norme (NIST SP 800-57) et refusés par le domaine (ADR-0083) : une liste éditable affaiblirait le chiffrement"),
            Map.entry("donnees/SituationDeLaDemande", "position d'une demande par rapport au délai de l'organisme, calculée"),
            Map.entry("donnees/SituationDeLExtraction", "position de l'extraction de fin de contrat par rapport au délai de 30 jours (Contrat 10.06), calculée"),
            Map.entry("donnees/SituationDeLInstruction", "position d'une instruction de destruction par rapport à son échéance, calculée"),
            Map.entry("donnees/SortDesSessions", "constat inscrit au journal d'effacement par la destruction elle-même (FONC-S06, FONC-S07), non une saisie : ses deux valeurs disent ce que le traitement a fait"),
            Map.entry("suivi/EtatSuivi", "US-208"),
            Map.entry("tache/EtatTache", "US-208"),
            Map.entry("mesure/StatutMesureAttendue", "US-208"),
            Map.entry("sante/StatutConsultation", "US-208"),
            Map.entry("sante/StatutProbleme", "US-208"),
            Map.entry("sante/StatutAllergie", "US-208"),
            Map.entry("sante/StatutAllergiqueDuDossier.Etat", "US-208"),
            Map.entry("sante/HistoriqueDesAdministrations.Etat", "états qu'une administration reçoit du calcul : à faire,"
                    + " réalisée, consignée, corrigée par addendum (ADR-0176)"),
            Map.entry("parc/EtatAppareil", "US-208"),
            Map.entry("communication/EtatAppel", "US-208"),
            Map.entry("communication/sonnerie/VoieDeSonnerie", "voies de sonnerie : un adaptateur codé par voie "
                    + "(APNs VoIP, FCM), chacune avec son format de jeton (US-634, ADR-0251)"),
            Map.entry("communication/sonnerie/SignalDeSonnerie.Geste", "sonner ou taire : déduit de l'état de l'appel "
                    + "par la règle de sonnerie, lu par l'application mobile (US-634, ADR-0251)"),
            Map.entry("communication/echanges/EtatDeLAppelDeFil", "US-208 — sonne, en cours, terminé, manqué : les "
                    + "transitions sont celles de la session d'appel (ADR-0182)"),
            Map.entry("communication/echanges/EtatDeLInvite", "US-208 — invité, présent, parti, ignoré (ADR-0182)"),
            Map.entry("interpretation/RevueProfessionnelle.Statut", "US-208"),
            Map.entry("consentement/EtatDuConsentement", "état calculé par la dernière déclaration de l'historique"
                    + " d'un consentement par finalité (ADR-0028), jamais saisi"),
            Map.entry("plan/EtatDeLElement", "US-208 — actif, atteint, cessé : le code exige le résultat atteint de"
                    + " l'un et le motif de l'autre (ElementDuPlan.Suivi), et la comparaison en tire « atteint » et"
                    + " « cessé » (ADR-0030)"),
            Map.entry("conservation/SituationDeLEpuration", "position d'une proposition d'épuration calculée de"
                    + " sa décision (ADR-0036), jamais saisie"),
            Map.entry("soutien/SituationDeLAcces", "situation d'un accès de soutien calculée de ses décisions et de"
                    + " l'horloge (ADR-0037), jamais saisie : l'expiration n'est le geste de personne"),
            Map.entry("travaux/EtatDeLaFenetre", "planifiée ou annulée, déduit de l'annulation signée (ADR-0187),"
                    + " jamais saisi"),
            Map.entry("billetterie/EtatDuBillet", "état d'une demande de soutien déduit de son historique (ADR-0105),"
                    + " jamais saisi : chaque fait exige l'état où il survient"),
            Map.entry("incident/RespectDeLaCible", "position d'un incident au regard de la cible de sa gravité,"
                    + " calculée de ses instants et de l'horloge (ADR-0100), jamais saisie"),
            Map.entry("signature/EtatDeSignature", "état calculé des actes d'un document et de la règle figée à"
                    + " sa signature (ADR-0041), jamais saisi"),
            Map.entry("plan/SituationDeLaVersion", "situation calculée par les dates d'entrée en vigueur des"
                    + " versions d'un plan (ADR-0030), jamais saisie"));

    /** Ne fait que raccourcir : migrer une liste, c'est la retirer d'ici et baisser le plafond. */
    private static final Map<String, String> A_MIGRER = Map.of();

    /**
     * 21 au départ; {@code TypeIntervention} est devenu le référentiel « type-d-intervention »;
     * {@code NatureAppel} le référentiel « nature-d-appel », {@code CanalCommunication} et
     * {@code RoleCorrespondant} ont été reclassées techniques;
     * {@code SourceDeLaMedication}, {@code CategorieAllergie}, {@code Criticite} et
     * {@code NiveauDUrgence} sont devenus des référentiels à attributs (Liquibase 059);
     * {@code Profession} le référentiel « profession » (Liquibase 061), {@code OrigineTache} et
     * {@code SourceUsager} ont été reclassées techniques (provenances posées par le code);
     * {@code Disposition} est devenue le référentiel « motif-de-fermeture-d-alerte » (Liquibase 066),
     * {@code FamilleAppareil} et {@code SerieDeQuestions} ont été reclassées techniques (catalogue de
     * modèles décodés, gabarits de contenu); {@code TypeBeneficiaire} est devenue le référentiel
     * « type-de-beneficiaire » à attribut titreDuCorrespondant (Liquibase 068), et
     * {@code NiveauDePreoccupation} a été reclassée technique (sortie de l'aide à l'interprétation);
     * {@code Role} et {@code NiveauAlerte} ont été reclassées techniques après migration partielle
     * (ADR-0108) : libellés, délais et rôles de l'établissement administrés, valeurs sémantiques codées.
     */
    private static final int PLAFOND_A_MIGRER = 0;

    private static Set<String> enumerationsDuDomaine() throws IOException {
        Set<String> trouvees = new TreeSet<>();
        try (Stream<Path> fichiers = Files.walk(DOMAINE)) {
            for (Path fichier : fichiers.filter(chemin -> chemin.toString().endsWith(".java")).toList()) {
                String relatif = DOMAINE.relativize(fichier).toString().replace('\\', '/').replace(".java", "");
                String classe = relatif.substring(relatif.lastIndexOf('/') + 1);
                Matcher correspondance = ENUMERATION.matcher(Files.readString(fichier));
                while (correspondance.find()) {
                    String nom = correspondance.group(1);
                    trouvees.add(nom.equals(classe) ? relatif : relatif + "." + nom);
                }
            }
        }
        return trouvees;
    }

    @Test
    @DisplayName("chaque énumération du domaine est classée, et chaque classement désigne une énumération qui existe")
    void toutesClassees() throws IOException {
        Set<String> trouvees = enumerationsDuDomaine();
        Set<String> classees = new TreeSet<>(TECHNIQUES.keySet());
        classees.addAll(CYCLES_DE_VIE.keySet());
        classees.addAll(A_MIGRER.keySet());

        assertThat(trouvees).as("énumérations du domaine lues").hasSizeGreaterThan(40);
        assertThat(trouvees).as("énumérations non classées : un référentiel, ou une raison de ne pas l'être")
                .isSubsetOf(classees);
        assertThat(classees).as("classements orphelins : l'énumération a disparu, retirez-la de la liste")
                .isSubsetOf(trouvees);
    }

    @Test
    @DisplayName("la liste des énumérations à migrer ne s'allonge pas")
    void cliquet() {
        assertThat(A_MIGRER).as("plafond des listes métier encore en dur").hasSizeLessThanOrEqualTo(PLAFOND_A_MIGRER);
        // Disjonction, et non doesNotContainAnyElementsOf : la liste à migrer est vide depuis ADR-0108.
        assertThat(java.util.Collections.disjoint(TECHNIQUES.keySet(), A_MIGRER.keySet()))
                .as("une énumération à migrer n'est pas aussi technique").isTrue();
        assertThat(java.util.Collections.disjoint(CYCLES_DE_VIE.keySet(), A_MIGRER.keySet()))
                .as("une énumération à migrer n'est pas aussi un cycle de vie").isTrue();
    }
}
