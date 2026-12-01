package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotConsentementsDAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.sante.LectureDuDossierDeSante;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Produit une synthèse d'aide à l'interprétation sur une fenêtre du dossier.
 *
 * <p>Trois responsabilités, et une seule qui compte : <strong>assembler ce que le rédacteur a le
 * droit de voir</strong>. Le choix du rédacteur — modèle distant ou règles locales — appartient à la
 * configuration ; la lecture qu'il produit est validée par le domaine ; ce qui lui est transmis est
 * décidé ici, et rien de plus n'y entre jamais.
 *
 * <p>La fenêtre est bornée, et c'est délibéré : donner l'historique complet ferait produire des
 * lectures dont plus personne ne peut retrouver l'origine, et dont le coût croît sans limite avec
 * l'ancienneté du suivi.
 */
public class InterpreterLeDossier {

    /** Quatorze jours : deux cycles hebdomadaires de questionnaire, assez pour voir une tendance. */
    public static final int JOURS_PAR_DEFAUT = 14;
    public static final int JOURS_MAXIMUM = 90;

    /**
     * Délai en deçà duquel une nouvelle demande rend la lecture précédente plutôt que d'en produire
     * une autre.
     *
     * <p>Sans cela, trois personnes ouvrant le même dossier dans la même minute produiraient trois
     * lectures presque identiques, à relire séparément — et facturées trois fois. Le seuil est court :
     * il protège du doublon, non du travail légitime.
     */
    public static final Duration DELAI_ENTRE_DEUX_LECTURES = Duration.ofMinutes(10);

    private static final int MESURES_MAXIMUM = 120;
    private static final int REPONSES_MAXIMUM = 12;
    private static final int ALERTES_MAXIMUM = 15;
    private static final int OCCURRENCES_MAXIMUM = 120;

    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotMesures depotMesures;
    private final DepotMesuresAttendues depotMesuresAttendues;
    private final DepotQuestionnaires depotQuestionnaires;
    private final DepotAlertes depotAlertes;
    private final DepotProtocoles depotProtocoles;
    private final DepotUsagers depotUsagers;
    private final PorteeDAccesAuDossier acces;
    private final DepotSyntheses depotSyntheses;
    private final DepotConsentementsDAideAutomatisee depotConsentementsDAide;
    private final LectureDuDossierDeSante dossierDeSante;
    private final RedacteurSousAutorisation interprete;
    private final CalendrierDesEtablissements calendrier;

    public InterpreterLeDossier(Depots depots, DepotSyntheses depotSyntheses,
                                DepotConsentementsDAideAutomatisee depotConsentementsDAide,
                                LectureDuDossierDeSante dossierDeSante,
                                RedacteurSousAutorisation interprete,
                                CalendrierDesEtablissements calendrier) {
        this.depotEpisodes = depots.episodes();
        this.depotMesures = depots.mesures();
        this.depotMesuresAttendues = depots.mesuresAttendues();
        this.depotQuestionnaires = depots.questionnaires();
        this.depotAlertes = depots.alertes();
        this.depotProtocoles = depots.protocoles();
        this.depotUsagers = depots.usagers();
        this.acces = depots.acces();
        this.depotSyntheses = depotSyntheses;
        this.depotConsentementsDAide = depotConsentementsDAide;
        this.dossierDeSante = dossierDeSante;
        this.interprete = interprete;
        this.calendrier = calendrier;
    }

    /**
     * Dépôts nécessaires à l'assemblage, regroupés.
     *
     * <p>Huit ports dans une signature de constructeur ne se relisent pas et se permutent à
     * l'insu de tous ; le regroupement nomme chacun d'eux à l'appel. Le titre d'accès au dossier
     * y figure à la place des consentements qu'il lit (FONC-T01) : c'est lui qui borne la demande à
     * l'équipe.
     */
    public record Depots(DepotEpisodesSuivi episodes, DepotMesures mesures,
                         DepotMesuresAttendues mesuresAttendues, DepotQuestionnaires questionnaires,
                         DepotAlertes alertes, DepotProtocoles protocoles, DepotUsagers usagers,
                         PorteeDAccesAuDossier acces) {
    }

    /**
     * Demande de lecture.
     *
     * <p>Le <strong>motif</strong> est facultatif et change beaucoup : « elle tousse depuis trois
     * jours » ne se lit pas comme un bilan de routine. Il est borné, parce qu'un motif de deux
     * pages n'est plus un motif mais une observation clinique, qui a sa place dans une note
     * d'intervention.
     */
    public record Commande(IdentifiantUsager usager, SyntheseClinique.Declencheur declencheur,
                           int joursDeFenetre, String motif) {

        public static final int LONGUEUR_MAXIMALE_DU_MOTIF = 300;

        public Commande(IdentifiantUsager usager, SyntheseClinique.Declencheur declencheur,
                        int joursDeFenetre) {
            this(usager, declencheur, joursDeFenetre, null);
        }

        public Commande {
            if (usager == null || declencheur == null) {
                throw new RegleMetierViolee("refus.application.interpretation.demande-porte-usager-declencheur",
                        "La demande porte un usager et son déclencheur.");
            }
            if (joursDeFenetre <= 0) {
                joursDeFenetre = JOURS_PAR_DEFAUT;
            }
            if (joursDeFenetre > JOURS_MAXIMUM) {
                throw new RegleMetierViolee("refus.application.interpretation.fenetre-lue-depasse-jours",
                        "La fenêtre lue ne dépasse pas {{joursMaximum}} jours.",
                        ParametreDeRefus.texte("joursMaximum", String.valueOf(JOURS_MAXIMUM)));
            }
            if (motif != null && motif.length() > LONGUEUR_MAXIMALE_DU_MOTIF) {
                throw new RegleMetierViolee("refus.application.interpretation.motif-demande-depasse-caracteres",
                        "Le motif de la demande ne dépasse pas {{longueurMaximaleDuMotif}} caractères.",
                        ParametreDeRefus.texte("longueurMaximaleDuMotif", String.valueOf(LONGUEUR_MAXIMALE_DU_MOTIF)));
            }
            motif = motif == null || motif.isBlank() ? null : motif.strip();
        }
    }

    @Journalise(ActeJournalise.PRODUIRE_SYNTHESE)
    public SyntheseClinique executer(ContexteAutorisation contexte, Commande commande) {
        Instant maintenant = calendrier.horlogeDe(contexte.etablissement()).instant();
        acces.exigerLAcces(contexte, commande.usager(), AccesAuDossier.Action.DEMANDER_UNE_SYNTHESE);

        // Avant le consentement et la lecture récente : sans autorisation en vigueur, aucune lecture d'un
        // modèle n'est demandée, ni resservie comme si elle venait d'être produite (FONC-S13, ADR-0020).
        interprete.exigerPour(contexte.etablissement());
        exigerLeConsentement(contexte, commande.usager());

        Optional<SyntheseClinique> recente = lectureRecente(contexte, commande.usager(), maintenant);
        if (recente.isPresent()) {
            return recente.get();
        }

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, commande.usager())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interpretation.aucun-episode-suivi-ouvert-dossier-telesuivi-lire",
                        "Aucun épisode de suivi ouvert : il n'y a pas de dossier de télésuivi à lire."));
        contexte.exigerMemeEtablissement(episode.etablissement());

        DonneesAInterpreter donnees =
                assembler(contexte, commande, episode, maintenant);
        if (!donnees.estInterpretable()) {
            // Les parenthèses ne sont pas décoratives : sans elles, « formatted » ne s'appliquait
            // qu'au second littéral, et le message affichait « %d » à l'utilisateur.
            throw new RegleMetierViolee("refus.application.interpretation.aucune-mesure-reponse-ni-alerte-derniers-jours",
                    "Aucune mesure, réponse ni alerte sur les {{commande}} derniers jours : il n'y a rien à interpréter.",
                    ParametreDeRefus.texte("commande", String.valueOf(commande.joursDeFenetre())));
        }

        SyntheseClinique synthese = SyntheseClinique.produire(donnees,
                interprete.rediger(contexte.etablissement(), donnees), commande.declencheur(), maintenant);
        depotSyntheses.enregistrer(synthese);
        return synthese;
    }

    /**
     * Vérifie que la personne a consenti à ce qu'une aide automatisée relise son dossier.
     *
     * <p>Le refus est le comportement par défaut : sans décision consignée, aucune lecture. Le
     * message distingue les deux cas — jamais sollicitée, ou refus exprimé — parce qu'ils appellent
     * deux conduites différentes : demander, ou respecter.
     *
     * <p>Le consentement est évalué <strong>contre le rédacteur effectivement configuré</strong>.
     * Une personne peut accepter une relecture locale et refuser que ses données quittent
     * l'établissement ; changer de rédacteur ne doit pas contourner ce refus en silence.
     */
    private void exigerLeConsentement(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Optional<ConsentementALAideAutomatisee> decision =
                depotConsentementsDAide.pour(contexte, usager);
        if (decision.isEmpty()) {
            throw new AccesRefuse("refus.application.interpretation.aucune-decision-consentement-aide-automatisee-consignee-personne",
                    "Aucune décision de consentement à l'aide automatisée n'est consignée pour "
                            + "cette personne. Recueillez-la avant de demander une lecture.");
        }
        boolean transmet = interprete.transmetHorsDuParc(contexte.etablissement());
        if (!decision.get().autorise(transmet)) {
            throw transmet && decision.get().accorde()
                    ? new AccesRefuse("refus.application.interpretation.relecture-acceptee-sans-sortie-des-donnees",
                    "Cette personne accepte une relecture automatisée, mais refuse que ses "
                            + "données sortent de l'établissement. Le rédacteur retenu transmet "
                            + "hors du parc : la lecture n'est pas produite.")
                    : new AccesRefuse("refus.application.interpretation.aide-automatisee-refusee",
                    "Cette personne a refusé l'aide automatisée sur son dossier.");
        }
    }

    /**
     * Lecture assez récente pour être resservie.
     *
     * <p>Seulement si elle n'a pas encore été statuée : une synthèse déjà relue par quelqu'un a
     * rempli son office, et en redemander une est un geste clinique légitime.
     */
    private Optional<SyntheseClinique> lectureRecente(ContexteAutorisation contexte,
                                                      IdentifiantUsager usager, Instant maintenant) {
        return depotSyntheses.parUsager(contexte, usager, 1).stream()
                .filter(synthese -> !synthese.estStatuee())
                .filter(synthese -> synthese.redigeeA()
                        .isAfter(maintenant.minus(DELAI_ENTRE_DEUX_LECTURES)))
                .findFirst();
    }

    private DonneesAInterpreter assembler(ContexteAutorisation contexte, Commande commande,
                                          EpisodeSuivi episode, Instant maintenant) {
        Instant debut = maintenant.minus(Duration.ofDays(commande.joursDeFenetre()));
        Optional<JeuDeSeuils> seuils = depotProtocoles.seuilsEnVigueur(commande.usager(), maintenant);

        return new DonneesAInterpreter(commande.usager(), episode.etablissement(),
                episode.protocole().map(ProtocoleDuSuivi::code).orElse(null), debut, maintenant, commande.motif(),
                profil(contexte, commande.usager(), maintenant),
                points(contexte, commande.usager(), debut, seuils),
                reponses(contexte, commande.usager(), debut, maintenant),
                alertes(contexte, commande.usager(), debut),
                adherence(contexte, commande.usager(), debut),
                // Le dossier de santé passe par son unique porte de lecture (AD-36) : aucun agrégat
                // du contexte voisin n'entre ici, seulement un résumé figé et sans identifiant.
                dossierDeSante.resume(contexte, commande.usager()));
    }

    /**
     * Âge et sexe, et rien d'autre.
     *
     * <p>Le sexe se lit sur le numéro d'assurance maladie, qui l'encode ; le numéro lui-même ne sort
     * jamais d'ici. Une fiche absente du registre n'empêche pas la lecture : un épisode de suivi
     * peut précéder le registre, et refuser d'interpréter pour cette raison priverait d'aide un
     * dossier bien réel.
     */
    private DonneesAInterpreter.ProfilSommaire profil(ContexteAutorisation contexte,
                                                      IdentifiantUsager usager, Instant maintenant) {
        Optional<Usager> fiche = depotUsagers.parIdentifiant(contexte, usager);
        if (fiche.isEmpty()) {
            return new DonneesAInterpreter.ProfilSommaire(0, null);
        }
        Usager trouve = fiche.get();
        LocalDate naissance = trouve.dateDeNaissance();
        // L'âge change à minuit au calendrier de l'établissement, non en UTC : la veille de son
        // anniversaire, passé 19 h à Montréal, l'UTC lui donnait déjà son nouvel âge.
        LocalDate aujourdHui = LocalDate.ofInstant(maintenant,
                calendrier.horlogeDe(contexte.etablissement()).getZone());
        int age = naissance == null ? 0 : (int) ChronoUnit.YEARS.between(naissance, aujourdHui);
        String sexe = trouve.nam() == null ? null : (trouve.nam().estFeminin() ? "féminin" : "masculin");
        return new DonneesAInterpreter.ProfilSommaire(Math.max(0, age), sexe);
    }

    private List<DonneesAInterpreter.PointObserve> points(ContexteAutorisation contexte,
                                                          IdentifiantUsager usager, Instant debut,
                                                          Optional<JeuDeSeuils> seuils) {
        List<DonneesAInterpreter.PointObserve> points = new ArrayList<>();
        for (Mesure mesure : depotMesures.dernieresMesures(contexte, usager, MESURES_MAXIMUM)) {
            if (mesure.priseA().isBefore(debut)) {
                continue;
            }
            Optional<Seuil> seuil = seuils.flatMap(jeu -> jeu.pour(mesure.parametre()));
            points.add(new DonneesAInterpreter.PointObserve(
                    mesure.parametre().libelle(), mesure.valeur(), mesure.unite().symbole(),
                    mesure.priseA(), seuil.map(Seuil::description).orElse(null),
                    seuil.map(borne -> borne.estDepasse(mesure.valeur())).orElse(false)));
        }
        points.sort(Comparator.comparing(DonneesAInterpreter.PointObserve::priseA));
        return points;
    }

    /**
     * Réponses aux questionnaires, rendues en libellés.
     *
     * <p>Les codes de question — {@code q_dyspnee_repos} — ne s'interprètent pas : c'est le libellé
     * effectivement présenté à l'usager qui porte le sens, et c'est celui de la <em>version</em>
     * répondue, non de la version courante.
     */
    private List<DonneesAInterpreter.ReponseObservee> reponses(ContexteAutorisation contexte,
                                                               IdentifiantUsager usager,
                                                               Instant debut, Instant maintenant) {
        List<DonneesAInterpreter.ReponseObservee> observees = new ArrayList<>();
        for (ReponseQuestionnaire reponse
                : depotQuestionnaires.reponsesDe(contexte, usager, REPONSES_MAXIMUM)) {
            if (reponse.repondueA().isBefore(debut)) {
                continue;
            }
            Optional<VersionQuestionnaire> version = depotQuestionnaires
                    .versionEnVigueur(reponse.etablissement(), reponse.codeQuestionnaire(),
                            reponse.repondueA());
            observees.add(new DonneesAInterpreter.ReponseObservee(
                    reponse.codeQuestionnaire(),
                    version.map(VersionQuestionnaire::titre).orElse(reponse.codeQuestionnaire()),
                    reponse.repondueA(),
                    lignes(reponse, version)));
        }
        observees.sort(Comparator.comparing(DonneesAInterpreter.ReponseObservee::repondueA));
        return observees;
    }

    private List<DonneesAInterpreter.LigneDeReponse> lignes(ReponseQuestionnaire reponse,
                                                            Optional<VersionQuestionnaire> version) {
        List<DonneesAInterpreter.LigneDeReponse> lignes = new ArrayList<>();
        reponse.reponses().forEach((code, valeur) -> lignes.add(new DonneesAInterpreter.LigneDeReponse(
                version.flatMap(connue -> connue.question(code)).map(Question::libelle).orElse(code),
                valeur)));
        lignes.sort(Comparator.comparing(DonneesAInterpreter.LigneDeReponse::question));
        return lignes;
    }

    private List<DonneesAInterpreter.AlerteObservee> alertes(ContexteAutorisation contexte,
                                                             IdentifiantUsager usager, Instant debut) {
        return depotAlertes.parUsager(contexte, usager, ALERTES_MAXIMUM).stream()
                .filter(alerte -> !alerte.genereeA().isBefore(debut))
                .sorted(Comparator.comparing(Alerte::genereeA))
                .map(alerte -> new DonneesAInterpreter.AlerteObservee(alerte.niveau().name(),
                        alerte.motif(), alerte.genereeA(), alerte.etat().name()))
                .toList();
    }

    private DonneesAInterpreter.AdherenceObservee adherence(ContexteAutorisation contexte,
                                                            IdentifiantUsager usager, Instant debut) {
        List<MesureAttendue> occurrences =
                depotMesuresAttendues.recentesDe(contexte, usager, OCCURRENCES_MAXIMUM);
        int satisfaites = 0;
        int nonPrises = 0;
        int prisesNonTransmises = 0;
        for (MesureAttendue occurrence : occurrences) {
            if (occurrence.echeance().isBefore(debut)) {
                continue;
            }
            if (occurrence.statut() == StatutMesureAttendue.SATISFAITE) {
                satisfaites++;
            } else if (occurrence.statut() == StatutMesureAttendue.NON_PRISE) {
                nonPrises++;
            } else if (occurrence.statut() == StatutMesureAttendue.PRISE_NON_TRANSMISE) {
                prisesNonTransmises++;
            }
        }
        return new DonneesAInterpreter.AdherenceObservee(
                satisfaites + nonPrises + prisesNonTransmises, satisfaites, nonPrises,
                prisesNonTransmises);
    }
}
