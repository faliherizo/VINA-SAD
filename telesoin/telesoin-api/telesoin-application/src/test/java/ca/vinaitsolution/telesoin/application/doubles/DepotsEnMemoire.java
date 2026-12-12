package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotConsentementsDAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.sante.ProduitDuRepertoire;
import ca.vinaitsolution.telesoin.domain.sante.RepertoireDesProduits;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.util.Collection;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.time.Instant;
import java.util.ArrayList;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.parc.Appareil;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.communication.Conversation;
import ca.vinaitsolution.telesoin.domain.communication.DepotAppels;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.education.DepotEducation;
import ca.vinaitsolution.telesoin.domain.education.FicheEducative;
import ca.vinaitsolution.telesoin.domain.education.RemiseFiche;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.objetconnecte.AppairageAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.objetconnecte.TrameRecue;
import java.time.Duration;
import ca.vinaitsolution.telesoin.domain.suivi.EtatPersisteEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.alerte.EtatPersisteAlerte;
import ca.vinaitsolution.telesoin.domain.rappel.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.rappel.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotProvenanceQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProvenanceQuestionnaire;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Doubles en mémoire des ports du domaine, partagés par les tests de la couche application.
 *
 * <p>Ce ne sont pas des simulacres vides : ils reproduisent le comportement observable attendu des
 * vrais dépôts — cloisonnement par établissement, lecture datée des seuils, filtrage des candidates
 * au rapprochement. Un test qui passe ici passe donc aussi contre l'implantation JPA, et l'écart
 * éventuel entre les deux est ce que les tests d'intégration sur PostgreSQL vérifient.
 *
 * <p>Les mutualiser évite surtout qu'ils divergent d'un fichier de test à l'autre, ce qui les
 * rendrait peu à peu complaisants.
 */
public final class DepotsEnMemoire {

    private DepotsEnMemoire() {
    }

    public static class Mesures implements DepotMesures {

        public final List<Mesure> contenu = new ArrayList<>();

        @Override
        public void enregistrer(Mesure mesure) {
            contenu.add(mesure);
        }

        @Override
        public List<Mesure> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       Parametre parametre, Instant depuis, Instant jusqua) {
            return contenu.stream()
                    .filter(mesure -> mesure.usager().equals(usager))
                    .filter(mesure -> mesure.etablissement().equals(contexte.etablissement()))
                    .filter(mesure -> mesure.parametre() == parametre)
                    .filter(mesure -> !mesure.priseA().isBefore(depuis) && !mesure.priseA().isAfter(jusqua))
                    .toList();
        }

        @Override
        public List<Mesure> dernieresMesures(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             int limite) {
            return contenu.stream()
                    .filter(mesure -> mesure.usager().equals(usager))
                    .filter(mesure -> mesure.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(Mesure::priseA).reversed())
                    .limit(limite)
                    .toList();
        }

        @Override
        public List<Mesure> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          Pagination pagination) {
            return contenu.stream()
                    .filter(x -> x.usager().equals(usager))
                    .filter(x -> x.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(Mesure::priseA).thenComparing(Mesure::identifiant))
                    .skip(pagination.decalage())
                    .limit(pagination.taillePage())
                    .toList();
        }
    }

    public static class MesuresAttendues implements DepotMesuresAttendues {

        public final List<MesureAttendue> contenu = new ArrayList<>();

        @Override
        public void enregistrer(MesureAttendue attendue) {
            contenu.removeIf(existante -> existante.identifiant().equals(attendue.identifiant()));
            contenu.add(copie(attendue));
        }

        /** Copiée à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static MesureAttendue copie(MesureAttendue attendue) {
            return MesureAttendue.reconstituer(attendue.identifiant(),
                    new PlanificationMesure(attendue.usager(), attendue.etablissement(),
                            attendue.parametre(), attendue.echeance(),
                            attendue.tolerance(), attendue.numeroVersionProtocole()),
                    new EtatPersisteOccurrence(attendue.statut(), attendue.resolueA().orElse(null),
                            attendue.mesureRattachee().orElse(null), null));
        }

        @Override
        public void enregistrerToutes(List<MesureAttendue> lot) {
            lot.forEach(this::enregistrer);
        }

        @Override
        public List<MesureAttendue> candidatesPourRapprochement(IdentifiantUsager usager,
                                                                Parametre parametre, Instant prisA) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.usager().equals(usager))
                    .filter(occurrence -> occurrence.parametre() == parametre)
                    .filter(occurrence -> occurrence.fenetre().contient(prisA))
                    .filter(occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE
                            || occurrence.statut() == StatutMesureAttendue.NON_PRISE)
                    .map(MesuresAttendues::copie)
                    .toList();
        }

        @Override
        public List<MesureAttendue> echuesNonResolues(Instant maintenant, int limite) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE)
                    .filter(occurrence -> maintenant.isAfter(occurrence.fenetre().fin()))
                    .limit(limite)
                    .map(MesuresAttendues::copie)
                    .toList();
        }

        @Override
        public List<MesureAttendue> recentes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             Parametre parametre, int limite) {
            return recentesDe(contexte, usager, Integer.MAX_VALUE).stream()
                    .filter(occurrence -> occurrence.parametre() == parametre)
                    .limit(limite)
                    .toList();
        }

        @Override
        public List<MesureAttendue> recentesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                               int limite) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.usager().equals(usager))
                    .filter(occurrence -> occurrence.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(MesureAttendue::echeance).reversed())
                    .limit(limite)
                    .toList();
        }

        @Override
        public Optional<MesureAttendue> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.identifiant().equals(identifiant))
                    .filter(occurrence -> occurrence.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }
    }

    public static class Alertes implements DepotAlertes {

        public final List<Alerte> contenu = new ArrayList<>();

        /** Instantané reconstitué : voir la note du dépôt de parc. */
        @Override
        public void enregistrer(Alerte alerte) {
            contenu.removeIf(existante -> existante.identifiant().equals(alerte.identifiant()));
            contenu.add(copie(alerte));
        }

        /**
         * Copiée à l'écriture <strong>et</strong> à la lecture.
         *
         * <p>La copie à la seule écriture ne suffit pas : le cas d'utilisation lit l'alerte, la
         * fait changer d'état, et si l'appel à {@code enregistrer} disparaissait, la mutation
         * resterait visible dans la liste — le test passerait sur une écriture qui n'a pas eu lieu.
         */
        static Alerte copie(Alerte alerte) {
            return Alerte.reconstituer(alerte.identifiant(), alerte.signalement(),
                    alerte.genereeA(),
                    new EtatPersisteAlerte(alerte.etat(),
                            alerte.intervenantResponsable().orElse(null),
                            alerte.disposition().orElse(null),
                            alerte.estFauxPositif(),
                            // L'alerte n'expose que les délais, non les instants : on les
                            // recalcule depuis la génération, ce qui restitue exactement la même
                            // valeur.
                            alerte.delaiAvantConsultation().map(alerte.genereeA()::plus)
                                    .orElse(null),
                            alerte.delaiAvantPriseEnCharge().map(alerte.genereeA()::plus)
                                    .orElse(null),
                            alerte.delaiAvantFermeture().map(alerte.genereeA()::plus)
                                    .orElse(null),
                            List.copyOf(alerte.transitions())));
        }

        @Override
        public Optional<Alerte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(alerte -> alerte.identifiant().equals(identifiant))
                    .filter(alerte -> alerte.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(Alertes::copie);
        }

        // Reproduit le tri de la requête réelle : depuis la pagination, c'est la base qui
        // ordonne, et un double qui ne trierait pas laisserait passer une régression d'ordre.
        @Override
        public Page<Alerte> fileOuverte(ContexteAutorisation contexte,
                                        java.util.Set<ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte> niveaux,
                                        PorteeDeLecture portee, Pagination pagination) {
            List<Alerte> ouvertes = contenu.stream()
                    .filter(alerte -> alerte.etablissement().equals(contexte.etablissement()))
                    .filter(alerte -> !alerte.etat().estTerminal())
                    .filter(alerte -> portee.couvre(alerte.equipeResponsable()))
                    .filter(alerte -> niveaux == null || niveaux.isEmpty()
                            || niveaux.contains(alerte.niveau()))
                    .sorted(java.util.Comparator
                            .comparingInt((Alerte alerte) -> alerte.niveau().priorite()).reversed()
                            .thenComparing(Alerte::genereeA))
                    .map(Alertes::copie)
                    .toList();

            List<Alerte> tranche = ouvertes.stream()
                    .skip(pagination.decalage())
                    .limit(pagination.taillePage())
                    .toList();

            return Page.de(tranche, pagination, ouvertes.size());
        }

        @Override
        public CompteursAlertes compteurs(ContexteAutorisation contexte, PorteeDeLecture portee) {
            List<Alerte> ouvertes = contenu.stream()
                    .filter(alerte -> alerte.etablissement().equals(contexte.etablissement()))
                    .filter(alerte -> !alerte.etat().estTerminal())
                    .filter(alerte -> portee.couvre(alerte.equipeResponsable()))
                    .toList();

            return new CompteursAlertes(
                    ouvertes.size(),
                    ouvertes.stream().filter(alerte -> alerte.niveau().priorite() >= 3).count(),
                    ouvertes.stream()
                            .filter(alerte -> alerte.etat()
                                    == ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte.GENEREE)
                            .count(),
                    ouvertes.stream().map(Alerte::genereeA)
                            .min(java.time.Instant::compareTo).orElse(null));
        }

        @Override
        public List<Alerte> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
            return contenu.stream()
                    .filter(alerte -> alerte.usager().equals(usager))
                    .filter(alerte -> alerte.etablissement().equals(contexte.etablissement()))
                    .limit(limite)
                    .map(Alertes::copie)
                    .toList();
        }

        @Override
        public List<Alerte> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          Pagination pagination) {
            return contenu.stream()
                    .filter(x -> x.usager().equals(usager))
                    .filter(x -> x.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(Alerte::genereeA).thenComparing(Alerte::identifiant))
                    .skip(pagination.decalage())
                    .limit(pagination.taillePage())
                    .map(Alertes::copie)
                    .toList();
        }
    }

    public static class Episodes implements DepotEpisodesSuivi {

        public final List<EpisodeSuivi> contenu = new ArrayList<>();

        /** Instantané reconstitué : voir la note du dépôt de parc. */
        @Override
        public void enregistrer(EpisodeSuivi episode) {
            contenu.removeIf(existant -> existant.identifiant().equals(episode.identifiant()));
            contenu.add(copie(episode));
        }

        /** Copié à l'écriture et à la lecture : voir la note du dépôt de parc. */
        static EpisodeSuivi copie(EpisodeSuivi episode) {
            // Comme le dépôt JPA, qui garde l'équipe courante et non celle de l'ouverture : une réattribution
            // (ADR-0058) survit à l'enregistrement.
            OuvertureEpisode ouverture = episode.ouverture();
            OuvertureEpisode courante = new OuvertureEpisode(ouverture.usager(), ouverture.etablissement(),
                    ouverture.protocole(), episode.equipeResponsable().orElse(null));
            return EpisodeSuivi.reconstituer(episode.identifiant(), courante,
                    new EtatPersisteEpisode(episode.etat(), episode.activeA(),
                            episode.clotureA().orElse(null), List.copyOf(episode.transitions())));
        }

        @Override
        public Optional<EpisodeSuivi> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(episode -> episode.identifiant().equals(identifiant))
                    .filter(episode -> episode.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(Episodes::copie);
        }

        @Override
        public Optional<EpisodeSuivi> episodeOuvert(IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(episode -> episode.usager().equals(usager))
                    .filter(episode -> !episode.etat().estTerminal())
                    .findFirst()
                    .map(Episodes::copie);
        }

        @Override
        public Optional<EpisodeSuivi> episodeOuvertDe(ContexteAutorisation contexte,
                                                      IdentifiantUsager usager) {
            return episodeOuvert(usager)
                    .filter(episode -> episode.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public Page<EpisodeSuivi> cohorte(ContexteAutorisation contexte, CritereCohorte criteres,
                                          PorteeDeLecture portee, Pagination pagination) {
            List<EpisodeSuivi> retenus = contenu.stream()
                    .filter(episode -> episode.etablissement().equals(contexte.etablissement()))
                    .filter(episode -> portee.couvre(episode.equipeResponsable()))
                    .filter(episode -> !criteres.filtreParEtat()
                            || criteres.etats().contains(episode.etat()))
                    .filter(episode -> criteres.protocoleEventuel()
                            .map(protocole -> episode.protocole().map(ProtocoleDuSuivi::code)
                                    .filter(protocole::equals).isPresent()).orElse(true))
                    .filter(episode -> criteres.termeEventuel().map(terme ->
                            episode.protocole().map(ProtocoleDuSuivi::code).orElse("").toLowerCase()
                                    .contains(terme.toLowerCase())
                                    || criteres.usagersNommes().contains(episode.usager())
                                    || criteres.usagerExact()
                                            .map(identifiant -> identifiant.equals(episode.usager().valeur()))
                                            .orElse(false)).orElse(true))
                    .sorted(java.util.Comparator.comparing(EpisodeSuivi::activeA).reversed())
                    .map(Episodes::copie)
                    .toList();

            List<EpisodeSuivi> tranche = retenus.stream()
                    .skip(pagination.decalage())
                    .limit(pagination.taillePage())
                    .toList();

            return Page.de(tranche, pagination, retenus.size());
        }

        @Override
        public long compterUsagersUniques(ContexteAutorisation contexte) {
            return contenu.stream()
                    .filter(episode -> episode.etablissement().equals(contexte.etablissement()))
                    .map(EpisodeSuivi::usager)
                    .distinct()
                    .count();
        }

        @Override
        public long compterSuivisDansLEtat(ContexteAutorisation contexte, EtatSuivi etat) {
            return contenu.stream()
                    .filter(episode -> episode.etablissement().equals(contexte.etablissement()))
                    .filter(episode -> episode.etat() == etat)
                    .count();
        }
    }

    /** Restitue la version de seuils en vigueur à une date donnée — cœur du régime versionné. */
    public static class Protocoles implements DepotProtocoles {

        public final TreeMap<Instant, JeuDeSeuils> versions = new TreeMap<>();
        public List<RegleAlerte> regles = List.of();

        @Override
        public List<RegleAlerte> reglesApplicables(String codeProtocole, int numeroVersion) {
            return regles;
        }

        @Override
        public Optional<JeuDeSeuils> seuilsEnVigueur(IdentifiantUsager usager, Instant aLaDate) {
            return Optional.ofNullable(versions.floorEntry(aLaDate)).map(Map.Entry::getValue);
        }

        @Override
        public void enregistrerSeuils(JeuDeSeuils seuils) {
            versions.put(seuils.entreeEnVigueur(), seuils);
        }
    }

    public static class Consentements implements DepotConsentements {

        public final List<Consentement> contenu = new ArrayList<>();

        @Override
        public void enregistrer(Consentement consentement) {
            // Remplacement, non ajout : un dépôt qui empile une ligne de plus à chaque écriture
            // laisserait passer une mise à jour qui n'a pas eu lieu.
            contenu.removeIf(existant -> existant.identifiant().equals(consentement.identifiant()));
            contenu.add(copie(consentement));
        }

        /**
         * Copié à l'écriture et à la lecture : voir la note du dépôt des problèmes.
         *
         * <p>La révocation est le geste qui compte ici. Une révocation appliquée en mémoire et non
         * écrite laisserait le proche continuer d'accéder au dossier après que l'usager l'a
         * retirée — et c'est l'engagement de révocabilité immédiate qui tomberait, pas seulement
         * un test.
         */
        static Consentement copie(Consentement consentement) {
            return Consentement.reconstituer(consentement.identifiant(), consentement.usager(),
                    consentement.etablissement(),
                    new Consentement.Beneficiaire(consentement.beneficiaire(),
                            consentement.typeBeneficiaire(), consentement.portee()),
                    new Consentement.Octroi(consentement.accordeA(), consentement.recueilliPar(),
                            consentement.revoqueA().orElse(null),
                            consentement.motifRevocation().orElse(null)));
        }

        @Override
        public Optional<Consentement> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(consentement -> consentement.identifiant().equals(identifiant))
                    .filter(consentement -> consentement.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(Consentements::copie);
        }

        @Override
        public List<Consentement> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(consentement -> consentement.usager().equals(usager))
                    .filter(consentement -> consentement.etablissement().equals(contexte.etablissement()))
                    .map(Consentements::copie)
                    .toList();
        }

        @Override
        public List<Consentement> dontBeneficie(String beneficiaire) {
            return contenu.stream()
                    .filter(consentement -> consentement.beneficiaire().equals(beneficiaire))
                    .map(Consentements::copie)
                    .toList();
        }
    }

    /** Registre des usagers en mémoire — le nécessaire pour l'âge et le sexe. */
    public static class Usagers implements DepotUsagers {

        public final List<Usager> contenu = new ArrayList<>();

        @Override
        public void enregistrer(Usager usager) {
            contenu.removeIf(existant -> existant.identifiant().equals(usager.identifiant()));
            contenu.add(usager);
        }

        @Override
        public Optional<Usager> parIdentifiant(ContexteAutorisation contexte,
                                               IdentifiantUsager identifiant) {
            return contenu.stream()
                    .filter(usager -> usager.identifiant().equals(identifiant))
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public Optional<Usager> parNam(ContexteAutorisation contexte, NumeroAssuranceMaladie nam) {
            return contenu.stream()
                    .filter(usager -> nam.equals(usager.nam()))
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public Page<Usager> rechercher(ContexteAutorisation contexte, String terme,
                                       Pagination pagination) {
            List<Usager> retenus = contenu.stream()
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .filter(usager -> correspond(usager, terme))
                    .toList();
            return new Page<>(retenus, pagination.numeroPage(), pagination.taillePage(),
                    retenus.size());
        }

        /** Même règle que la base : nom, prénom ou NAM contient le terme, sans égard à la casse ni aux accents. */
        private static boolean correspond(Usager usager, String terme) {
            if (terme == null || terme.isBlank()) {
                return true;
            }
            String motif = plier(terme.trim());
            return plier(usager.nom()).contains(motif) || plier(usager.prenom()).contains(motif)
                    || plier(usager.identite().nam().valeur()).contains(motif);
        }

        private static String plier(String texte) {
            return java.text.Normalizer.normalize(texte == null ? "" : texte, java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
        }

        @Override
        public Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination,
                                       Restriction restriction) {
            List<Usager> retenus = contenu.stream()
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .filter(usager -> restriction.retient(usager.identifiant()))
                    .toList();
            return new Page<>(retenus, pagination.numeroPage(), pagination.taillePage(), retenus.size());
        }

        /** Compte des appels : un écran qui nomme cinquante fils ne doit pas faire cinquante appels. */
        public int interrogationsParIdentifiants;

        @Override
        public List<Usager> parIdentifiants(ContexteAutorisation contexte,
                                            Collection<IdentifiantUsager> identifiants) {
            interrogationsParIdentifiants++;
            return contenu.stream()
                    .filter(usager -> identifiants.contains(usager.identifiant()))
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .toList();
        }
    }

    /**
     * Synthèses en mémoire.
     *
     * <p>{@code statuer} remplace sans toucher au contenu rédigé, comme l'adaptateur JPA : un double
     * qui réenregistrerait l'agrégat entier laisserait passer une réécriture silencieuse du texte.
     */
    public static class Syntheses implements DepotSyntheses {

        public final List<SyntheseClinique> contenu = new ArrayList<>();
        private final Episodes episodes;

        public Syntheses() {
            this(new Episodes());
        }

        /** Les épisodes disent l'équipe responsable de chaque usager, que consulte la portée d'équipe. */
        public Syntheses(Episodes episodes) {
            this.episodes = episodes;
        }

        @Override
        public void enregistrer(SyntheseClinique synthese) {
            contenu.add(synthese);
        }

        @Override
        public void statuer(SyntheseClinique synthese) {
            for (int rang = 0; rang < contenu.size(); rang++) {
                if (contenu.get(rang).identifiant().equals(synthese.identifiant())) {
                    contenu.set(rang, synthese);
                    return;
                }
            }
        }

        @Override
        public Optional<SyntheseClinique> parIdentifiant(ContexteAutorisation contexte,
                                                         UUID identifiant) {
            return contenu.stream()
                    .filter(synthese -> synthese.identifiant().equals(identifiant))
                    .filter(synthese -> synthese.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public List<SyntheseClinique> parUsager(ContexteAutorisation contexte,
                                                IdentifiantUsager usager, int limite) {
            return contenu.stream()
                    .filter(synthese -> synthese.usager().equals(usager))
                    .filter(synthese -> synthese.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(SyntheseClinique::redigeeA).reversed())
                    .limit(limite)
                    .toList();
        }

        @Override
        public List<SyntheseClinique> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          Pagination pagination) {
            return contenu.stream()
                    .filter(x -> x.usager().equals(usager))
                    .filter(x -> x.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(SyntheseClinique::redigeeA).thenComparing(SyntheseClinique::identifiant))
                    .skip(pagination.decalage())
                    .limit(pagination.taillePage())
                    .toList();
        }

        @Override
        public List<SyntheseClinique> enAttenteDeRevue(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                       int limite) {
            return contenu.stream()
                    .filter(synthese -> !synthese.estStatuee())
                    .filter(synthese -> synthese.etablissement().equals(contexte.etablissement()))
                    .filter(synthese -> portee.couvre(episodes.episodeOuvert(synthese.usager())
                            .flatMap(EpisodeSuivi::equipeResponsable)))
                    .sorted(Comparator.comparing((SyntheseClinique synthese) ->
                            synthese.niveau().gravite()).reversed()
                            .thenComparing(Comparator.comparing(SyntheseClinique::redigeeA).reversed()))
                    .limit(limite)
                    .toList();
        }
    }

    /** Décisions de consentement à l'aide automatisée — une par usager, la dernière l'emporte. */
    public static final class ConsentementsDAide implements DepotConsentementsDAideAutomatisee {

        public final Map<IdentifiantUsager, ConsentementALAideAutomatisee> contenu =
                new java.util.HashMap<>();

        @Override
        public void enregistrer(ConsentementALAideAutomatisee consentement) {
            contenu.put(consentement.usager(), consentement);
        }

        @Override
        public Optional<ConsentementALAideAutomatisee> pour(ContexteAutorisation contexte,
                                                            IdentifiantUsager usager) {
            return Optional.ofNullable(contenu.get(usager))
                    .filter(decision -> decision.etablissement().equals(contexte.etablissement()));
        }
    }

    /** Problèmes de santé en mémoire. Le remplacement sur identifiant reproduit l'écriture JPA. */
    public static class Problemes implements DepotProblemes {

        public final List<ProblemeDeSante> contenu = new ArrayList<>();

        @Override
        public void enregistrer(ProblemeDeSante probleme) {
            contenu.removeIf(existant -> existant.identifiant().equals(probleme.identifiant()));
            contenu.add(copie(probleme));
        }

        /**
         * Copié à l'écriture <strong>et</strong> à la lecture.
         *
         * <p>Sans la copie en lecture, le cas d'utilisation lit l'agrégat, le fait changer d'état,
         * et l'oubli de {@code enregistrer} reste invisible : l'objet muté est celui que la liste
         * détient déjà. Le test passerait alors sur une écriture qui n'a jamais eu lieu.
         */
        static ProblemeDeSante copie(ProblemeDeSante probleme) {
            return ProblemeDeSante.reconstituer(probleme.identifiant(),
                    new ProblemeDeSante.Description(probleme.usager(), probleme.etablissement(),
                            probleme.libelle(), probleme.codification().orElse(null),
                            probleme.constateA(), probleme.precision().orElse(null)),
                    new ProblemeDeSante.Consignation(probleme.consignePar(), probleme.consigneA()),
                    new ProblemeDeSante.EtatPersiste(probleme.statut(),
                            probleme.resoluA().orElse(null), probleme.resoluPar().orElse(null),
                            probleme.motifDErreur().orElse(null),
                            probleme.marqueErronePar().orElse(null)));
        }

        @Override
        public Optional<ProblemeDeSante> parIdentifiant(ContexteAutorisation contexte,
                                                        UUID identifiant) {
            return contenu.stream()
                    .filter(probleme -> probleme.identifiant().equals(identifiant))
                    .filter(probleme -> probleme.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(Problemes::copie);
        }

        @Override
        public List<ProblemeDeSante> duDossier(ContexteAutorisation contexte,
                                               IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(probleme -> probleme.usager().equals(usager))
                    .filter(probleme -> probleme.etablissement().equals(contexte.etablissement()))
                    .map(Problemes::copie)
                    .toList();
        }
    }

    /** Allergies et statut allergique en mémoire. */
    public static class Allergies implements DepotAllergies {

        public final List<AllergieOuIntolerance> contenu = new ArrayList<>();
        public final Map<IdentifiantUsager, StatutAllergiqueDuDossier> statuts =
                new java.util.HashMap<>();

        @Override
        public void enregistrer(AllergieOuIntolerance allergie) {
            contenu.removeIf(existante -> existante.identifiant().equals(allergie.identifiant()));
            contenu.add(copie(allergie));
        }

        /** Copiée à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static AllergieOuIntolerance copie(AllergieOuIntolerance allergie) {
            return AllergieOuIntolerance.reconstituer(allergie.identifiant(),
                    new AllergieOuIntolerance.Declaration(allergie.usager(),
                            allergie.etablissement(), allergie.substance(), allergie.categorie(),
                            allergie.criticite(), allergie.reaction().orElse(null)),
                    allergie.consigneePar(), allergie.consigneeA(),
                    new AllergieOuIntolerance.EtatPersiste(allergie.criticite(),
                            allergie.reaction().orElse(null), allergie.statut(),
                            allergie.reviseeA().orElse(null), allergie.reviseePar().orElse(null),
                            allergie.motifDeRevision().orElse(null)));
        }

        @Override
        public Optional<AllergieOuIntolerance> parIdentifiant(ContexteAutorisation contexte,
                                                              UUID identifiant) {
            return contenu.stream()
                    .filter(allergie -> allergie.identifiant().equals(identifiant))
                    .filter(allergie -> allergie.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(Allergies::copie);
        }

        @Override
        public List<AllergieOuIntolerance> duDossier(ContexteAutorisation contexte,
                                                     IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(allergie -> allergie.usager().equals(usager))
                    .filter(allergie -> allergie.etablissement().equals(contexte.etablissement()))
                    .map(Allergies::copie)
                    .toList();
        }

        @Override
        public void enregistrerLeStatut(StatutAllergiqueDuDossier statut) {
            statuts.put(statut.usager(), statut);
        }

        @Override
        public Optional<StatutAllergiqueDuDossier> statut(ContexteAutorisation contexte,
                                                          IdentifiantUsager usager) {
            return Optional.ofNullable(statuts.get(usager))
                    .filter(statut -> statut.etablissement().equals(contexte.etablissement()));
        }
    }

    /** Profil médicamenteux en mémoire. */
    public static class Medication implements DepotMedication {

        public final List<LigneDeMedication> contenu = new ArrayList<>();

        @Override
        public void enregistrer(LigneDeMedication ligne) {
            contenu.removeIf(existante -> existante.identifiant().equals(ligne.identifiant()));
            contenu.add(copie(ligne));
        }

        /** Copiée à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static LigneDeMedication copie(LigneDeMedication ligne) {
            return LigneDeMedication.reconstituer(ligne.identifiant(),
                    new LigneDeMedication.Prescription(ligne.usager(), ligne.etablissement(),
                            ligne.codeProduit().orElse(null), ligne.denominationSaisie(),
                            ligne.posologie(), ligne.voie(), ligne.source(),
                            ligne.prescripteur().orElse(null), ligne.debutA()),
                    new LigneDeMedication.Consignation(ligne.consigneePar(), ligne.consigneeA(),
                            ligne.derogationAllergie().orElse(null)),
                    new LigneDeMedication.EtatPersiste(ligne.finA().orElse(null),
                            ligne.motifDArret().orElse(null), ligne.arreteePar().orElse(null)));
        }

        @Override
        public Optional<LigneDeMedication> parIdentifiant(ContexteAutorisation contexte,
                                                          UUID identifiant) {
            return contenu.stream()
                    .filter(ligne -> ligne.identifiant().equals(identifiant))
                    .filter(ligne -> ligne.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(Medication::copie);
        }

        @Override
        public List<LigneDeMedication> duDossier(ContexteAutorisation contexte,
                                                 IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(ligne -> ligne.usager().equals(usager))
                    .filter(ligne -> ligne.etablissement().equals(contexte.etablissement()))
                    .map(Medication::copie)
                    .toList();
        }
    }

    /** Consultations en mémoire, de la plus récemment réalisée à la plus ancienne. */
    public static class Consultations implements DepotConsultations {

        public final List<Consultation> contenu = new ArrayList<>();

        @Override
        public void enregistrer(Consultation consultation) {
            contenu.removeIf(existante ->
                    existante.identifiant().equals(consultation.identifiant()));
            contenu.add(copie(consultation));
        }

        /** Copiée à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static Consultation copie(Consultation consultation) {
            return Consultation.reconstituer(consultation.identifiant(),
                    new Consultation.Ouverture(consultation.usager(), consultation.etablissement(),
                            consultation.type(), consultation.motif(), consultation.realiseeA(),
                            consultation.auteur(), consultation.signesVitaux(),
                            consultation.referentiel().orElse(null),
                            consultation.consultationRectifiee().orElse(null)),
                    consultation.consigneeA(),
                    new Consultation.EtatPersiste(consultation.statut(),
                            consultation.constat().orElse(null),
                            consultation.niveauDUrgence().orElse(null),
                            consultation.suite().orElse(null),
                            consultation.closeA().orElse(null),
                            consultation.contexteFige().orElse(null),
                            consultation.rectifieePar().orElse(null)));
        }

        @Override
        public Optional<Consultation> parIdentifiant(ContexteAutorisation contexte,
                                                     UUID identifiant) {
            return contenu.stream()
                    .filter(consultation -> consultation.identifiant().equals(identifiant))
                    .filter(consultation ->
                            consultation.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(Consultations::copie);
        }

        @Override
        public List<Consultation> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            int limite) {
            return contenu.stream()
                    .filter(consultation -> consultation.usager().equals(usager))
                    .filter(consultation ->
                            consultation.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(Consultation::realiseeA).reversed())
                    .limit(limite)
                    .map(Consultations::copie)
                    .toList();
        }

        @Override
        public List<Consultation> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                   Pagination pagination) {
            return contenu.stream()
                    .filter(consultation -> consultation.usager().equals(usager))
                    .filter(consultation -> consultation.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(Consultation::realiseeA).thenComparing(Consultation::identifiant))
                    .skip(pagination.decalage())
                    .limit(pagination.taillePage())
                    .map(Consultations::copie)
                    .toList();
        }
    }

    /**
     * Répertoire des produits en mémoire.
     *
     * <p>Sans contexte d'autorisation, comme le vrai : c'est un référentiel public (AD-35), et le
     * double ne doit pas laisser croire qu'il est cloisonné.
     */
    public static final class Produits implements RepertoireDesProduits {

        public final List<ProduitDuRepertoire> contenu = new ArrayList<>();

        @Override
        public List<ProduitDuRepertoire> rechercher(String terme, int limite) {
            String recherche = terme.toLowerCase(java.util.Locale.FRENCH);
            return contenu.stream()
                    .filter(produit -> produit.denomination().toLowerCase(java.util.Locale.FRENCH)
                            .contains(recherche))
                    .limit(limite)
                    .toList();
        }

        @Override
        public Optional<ProduitDuRepertoire> parCode(String code) {
            return contenu.stream().filter(produit -> produit.code().equals(code)).findFirst();
        }
    }

    public static class Questionnaires implements DepotQuestionnaires {

        public final List<VersionQuestionnaire> versions = new ArrayList<>();
        public final List<ReponseQuestionnaire> reponses = new ArrayList<>();
        public final Map<String, List<String>> rattachements = new java.util.HashMap<>();

        /** Le cloisonnement des versions se prouve sur PostgreSQL; ce double tient un seul établissement. */
        @Override
        public Optional<VersionQuestionnaire> versionEnVigueur(IdentifiantEtablissement etablissement,
                                                               String codeQuestionnaire, Instant aLaDate) {
            return versions.stream()
                    .filter(version -> version.code().equals(codeQuestionnaire))
                    .filter(version -> !version.entreeEnVigueur().isAfter(aLaDate))
                    .max(Comparator.comparing(VersionQuestionnaire::entreeEnVigueur));
        }

        @Override
        public Optional<VersionQuestionnaire> version(IdentifiantEtablissement etablissement,
                                                      String codeQuestionnaire, int numeroVersion) {
            return versions.stream()
                    .filter(version -> version.code().equals(codeQuestionnaire))
                    .filter(version -> version.numeroVersion() == numeroVersion)
                    .findFirst();
        }

        @Override
        public List<VersionQuestionnaire> pourProtocole(IdentifiantEtablissement etablissement,
                                                        VersionDeProtocole protocole, Instant aLaDate) {
            return rattachements.getOrDefault(protocole.code(), List.of()).stream()
                    .map(code -> versionEnVigueur(etablissement, code, aLaDate))
                    .flatMap(Optional::stream)
                    .toList();
        }

        @Override
        public List<VersionQuestionnaire> enVigueurPour(IdentifiantEtablissement etablissement,
                                                        ca.vinaitsolution.telesoin.domain.questionnaire.Destination destination,
                                                        Instant aLaDate) {
            return versions.stream().map(VersionQuestionnaire::code).distinct()
                    .map(code -> versionEnVigueur(etablissement, code, aLaDate))
                    .flatMap(Optional::stream)
                    .filter(version -> version.destination() == destination)
                    .toList();
        }

        @Override
        public void enregistrerReponse(ReponseQuestionnaire reponse) {
            reponses.add(reponse);
        }

        @Override
        public List<ReponseQuestionnaire> reponsesDe(ContexteAutorisation contexte,
                                                     IdentifiantUsager usager, int limite) {
            return reponses.stream()
                    .filter(reponse -> reponse.usager().equals(usager))
                    .filter(reponse -> reponse.etablissement().equals(contexte.etablissement()))
                    .limit(limite)
                    .toList();
        }

        @Override
        public Optional<ReponseQuestionnaire> reponse(ContexteAutorisation contexte, UUID identifiant) {
            return reponses.stream()
                    .filter(reponse -> reponse.identifiant().equals(identifiant))
                    .filter(reponse -> reponse.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }
    }

    /**
     * Tâches en mémoire.
     *
     * <p>Le dédoublonnage par fait déclencheur est reproduit fidèlement : c'est lui qui empêche
     * qu'une même réponse, corrigée deux fois, empile trois fois la même consigne dans la file de
     * l'intervenante. Un double qui l'ignorerait laisserait passer précisément le défaut qu'on
     * cherche à écarter.
     */
    public static class Taches implements DepotTaches {

        public final List<Tache> contenu = new ArrayList<>();
        /** Historique en ajout seul, comme en base : une ligne déjà consignée n'est jamais réécrite. */
        public final java.util.Map<UUID, List<ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache>> historiques =
                new java.util.HashMap<>();

        /** Instantané reconstitué : voir la note du dépôt de parc. */
        @Override
        public void enregistrer(Tache tache) {
            contenu.removeIf(existante -> existante.identifiant().equals(tache.identifiant()));
            contenu.add(copie(tache));
            var historique = historiques.computeIfAbsent(tache.identifiant(), cle -> new ArrayList<>());
            tache.transitionsEmpruntees().stream()
                    .filter(transition -> historique.stream().noneMatch(deja -> deja.identifiant().equals(transition.identifiant())))
                    .forEach(historique::add);
        }

        @Override
        public ca.vinaitsolution.telesoin.domain.tache.HistoriqueDeTache historique(ContexteAutorisation contexte,
                                                                                     UUID tache) {
            boolean visible = contenu.stream().anyMatch(existante -> existante.identifiant().equals(tache)
                    && existante.etablissement().equals(contexte.etablissement()));
            return new ca.vinaitsolution.telesoin.domain.tache.HistoriqueDeTache(
                    visible ? historiques.getOrDefault(tache, List.of()) : List.of());
        }

        /** Copiée à l'écriture et à la lecture : voir la note du dépôt de parc. */
        static Tache copie(Tache tache) {
            return Tache.reconstituer(tache.identifiant(), tache.usager(),
                    tache.etablissement(), tache.origine(), tache.faitDeclencheur().orElse(null),
                    tache.creePar(), tache.creeeA(),
                    new Tache.EtatPersisteTache(tache.etat(), tache.position(), tache.libelle(), tache.echeance(),
                            tache.assigneA().orElse(null), tache.equipeAssignee().orElse(null),
                            new Tache.Cloture(tache.motifDeCloture().orElse(null), tache.cloturePar().orElse(null),
                                    tache.clotureeA().orElse(null))));
        }

        @Override
        public Optional<Tache> tache(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(tache -> tache.identifiant().equals(identifiant))
                    .filter(tache -> tache.etablissement().equals(contexte.etablissement()))
                    .findFirst()
                    .map(DepotsEnMemoire.Taches::copie);
        }

        @Override
        public Page<Tache> file(ContexteAutorisation contexte, CritereTaches critere,
                                PorteeDeLecture portee, Pagination pagination) {
            List<Tache> retenues = contenu.stream()
                    .filter(tache -> tache.etablissement().equals(contexte.etablissement()))
                    .filter(tache -> portee.couvre(tache.equipeAssignee()))
                    .filter(tache -> critere.etat() == null || tache.etat() == critere.etat())
                    .filter(tache -> critere.usager() == null
                            || tache.usager().equals(critere.usager()))
                    .map(DepotsEnMemoire.Taches::copie)
                    .toList();
            return new Page<>(retenues, pagination.numeroPage(), pagination.taillePage(),
                    retenues.size());
        }

        @Override
        public Optional<Tache> ouverteFor(ContexteAutorisation contexte, UUID faitDeclencheur) {
            if (faitDeclencheur == null) {
                return Optional.empty();
            }
            return contenu.stream()
                    // `faitDeclencheur()` rend un Optional : le comparer directement à un UUID
                    // était toujours faux, et le double ne dédoublonnait donc rien — il validait
                    // un dédoublonnage qu'il ne reproduisait pas.
                    .filter(tache -> tache.faitDeclencheur().filter(faitDeclencheur::equals).isPresent())
                    .filter(tache -> tache.etat() != EtatTache.FAITE
                            && tache.etat() != EtatTache.ANNULEE)
                    .findFirst()
                    .map(DepotsEnMemoire.Taches::copie);
        }

        @Override
        public CompteursTaches compteurs(ContexteAutorisation contexte, PorteeDeLecture portee) {
            List<Tache> ouvertes = contenu.stream()
                    .filter(tache -> tache.etablissement().equals(contexte.etablissement()))
                    .filter(tache -> portee.couvre(tache.equipeAssignee()))
                    .filter(tache -> tache.etat() == EtatTache.A_FAIRE || tache.etat() == EtatTache.EN_COURS)
                    .toList();
            Set<String> vues = consultations.getOrDefault(contexte.identifiantUtilisateur(), Set.of());
            return new CompteursTaches(ouvertes.size(), 0, 0,
                    ouvertes.stream().filter(tache -> !vues.contains(cleDeConsultation(contexte, tache.identifiant())))
                            .count());
        }

        /** Les ouvertures consignées, par personne (US-632) : la clé porte l'établissement, comme la ligne en base. */
        public final java.util.Map<String, Set<String>> consultations = new java.util.HashMap<>();

        @Override
        public void consignerLaConsultation(ContexteAutorisation contexte, UUID tache, java.time.Instant consulteeA) {
            consultations.computeIfAbsent(contexte.identifiantUtilisateur(), personne -> new java.util.HashSet<>())
                    .add(cleDeConsultation(contexte, tache));
        }

        @Override
        public Set<UUID> consulteesParmi(ContexteAutorisation contexte, java.util.Collection<UUID> taches) {
            Set<String> vues = consultations.getOrDefault(contexte.identifiantUtilisateur(), Set.of());
            return taches.stream().filter(tache -> vues.contains(cleDeConsultation(contexte, tache)))
                    .collect(java.util.stream.Collectors.toSet());
        }

        private static String cleDeConsultation(ContexteAutorisation contexte, UUID tache) {
            return contexte.etablissement().code() + "/" + tache;
        }
    }

    /**
     * Organisation : territoires, points de service, équipes.
     *
     * <p>Le cloisonnement par établissement est reproduit ici parce que c'est lui qu'on vérifie :
     * un double qui rendrait tout, quel que soit le contexte, ferait passer des tests d'isolation
     * qui ne prouvent rien.
     */
    public static class Organisation implements DepotOrganisation {

        private final Map<String, Territoire> territoires = new LinkedHashMap<>();
        private final Map<String, PointDeService> points = new LinkedHashMap<>();
        private final Map<IdentifiantEquipe, Equipe> equipes = new LinkedHashMap<>();

        @Override
        public void enregistrerTerritoire(Territoire territoire) {
            territoires.put(cle(territoire.etablissement(), territoire.code()), territoire);
        }

        @Override
        public void enregistrerPointDeService(PointDeService pointDeService) {
            points.put(cle(pointDeService.etablissement(), pointDeService.code()), pointDeService);
        }

        @Override
        public void enregistrerEquipe(Equipe equipe) {
            equipes.put(equipe.identifiant(), copie(equipe));
        }

        /**
         * Copiée à l'écriture et à la lecture : voir la note du dépôt des problèmes. Une équipe se
         * fait renommer, désactiver, et gagner ou perdre des membres — autant de mutations qu'une
         * référence partagée rendrait persistantes sans qu'aucune écriture ait lieu.
         */
        static Equipe copie(Equipe equipe) {
            return Equipe.reconstituer(equipe.identifiant(), equipe.etablissement(),
                    equipe.codePointDeService(), equipe.libelle(), Set.copyOf(equipe.membres()),
                    equipe.estActive());
        }

        @Override
        public List<Territoire> territoires(ContexteAutorisation contexte) {
            return territoires.values().stream()
                    .filter(territoire -> territoire.etablissement().equals(contexte.etablissement()))
                    .toList();
        }

        @Override
        public List<PointDeService> pointsDeService(ContexteAutorisation contexte,
                                                    String codeTerritoire) {
            return points.values().stream()
                    .filter(point -> point.etablissement().equals(contexte.etablissement()))
                    .filter(point -> codeTerritoire == null
                            || codeTerritoire.equals(point.codeTerritoire()))
                    .toList();
        }

        @Override
        public List<Equipe> equipes(ContexteAutorisation contexte, String codePointDeService) {
            return equipes.values().stream()
                    .filter(equipe -> equipe.etablissement().equals(contexte.etablissement()))
                    .filter(equipe -> codePointDeService == null
                            || codePointDeService.equals(equipe.codePointDeService()))
                    .map(Organisation::copie)
                    .toList();
        }

        @Override
        public List<Equipe> equipesDe(ContexteAutorisation contexte, String identifiantUtilisateur) {
            return equipes.values().stream()
                    .filter(equipe -> equipe.etablissement().equals(contexte.etablissement()))
                    .filter(equipe -> equipe.membres().contains(identifiantUtilisateur))
                    .map(Organisation::copie)
                    .toList();
        }

        @Override
        public Optional<Equipe> equipe(ContexteAutorisation contexte, IdentifiantEquipe identifiant) {
            return Optional.ofNullable(equipes.get(identifiant))
                    .filter(equipe -> equipe.etablissement().equals(contexte.etablissement()))
                    .map(Organisation::copie);
        }

        @Override
        public Optional<Territoire> territoire(ContexteAutorisation contexte, String code) {
            return Optional.ofNullable(territoires.get(cle(contexte.etablissement(), code)));
        }

        @Override
        public Optional<PointDeService> pointDeService(ContexteAutorisation contexte, String code) {
            return Optional.ofNullable(points.get(cle(contexte.etablissement(), code)));
        }

        /* Le code se normalise comme dans l'adaptateur JPA : la casse ne crée pas de doublon. */
        private static String cle(IdentifiantEtablissement etablissement, String code) {
            return etablissement.code() + "/" + (code == null ? null : code.trim().toUpperCase());
        }
    }

    /**
     * Parc d'appareils.
     *
     * <p>Les compteurs sont calculés, non stockés : c'est ce que la section 12 demande — savoir
     * combien d'appareils sont en réserve à un instant, et combien de fois le parc a tourné.
     */
    public static class Parc implements DepotParc {

        public final List<Appareil> contenu = new ArrayList<>();

        /*
         * Un instantané reconstitué, jamais la référence.
         *
         * Un double qui garde l'objet rendu par une lecture précédente le voit muter en place :
         * l'état paraît enregistré même quand le cas d'utilisation oublie d'appeler cette
         * méthode. Le test passerait, et le défaut n'apparaîtrait qu'avec une vraie base — au
         * premier redémarrage, sur un appareil dont l'attribution a disparu.
         */
        @Override
        public void enregistrer(Appareil appareil) {
            contenu.removeIf(existant ->
                    existant.numeroDeSerie().equals(appareil.numeroDeSerie())
                            && existant.etablissement().equals(appareil.etablissement()));
            contenu.add(copie(appareil));
        }

        /*
         * Copié à l'écriture *et* à la lecture.
         *
         * Copier seulement à l'écriture ne suffit pas : la lecture rendrait l'instance stockée,
         * que le cas d'utilisation mute en place. L'état paraîtrait enregistré même sans appel à
         * enregistrer — et le défaut n'apparaîtrait qu'avec une vraie base, au premier
         * redémarrage.
         */
        static Appareil copie(Appareil appareil) {
            return Appareil.reconstituer(appareil.numeroDeSerie(), appareil.etablissement(),
                    appareil.famille(), appareil.modele(), appareil.entreEnParcA(),
                    new Appareil.EtatPersisteAppareil(appareil.etat(),
                            appareil.usagerCourant().orElse(null),
                            appareil.attribueA().orElse(null),
                            appareil.motifDuDernierChangement().orElse(null),
                            appareil.reattributions()));
        }

        @Override
        public Optional<Appareil> parNumeroDeSerie(ContexteAutorisation contexte,
                                                   String numeroDeSerie) {
            String recherche = numeroDeSerie == null ? "" : numeroDeSerie.trim().toUpperCase();
            return contenu.stream()
                    .filter(appareil -> appareil.etablissement().equals(contexte.etablissement()))
                    .filter(appareil -> appareil.numeroDeSerie().equals(recherche))
                    .map(Parc::copie)
                    .findFirst();
        }

        @Override
        public Page<Appareil> inventaire(ContexteAutorisation contexte, EtatAppareil etat,
                                         FamilleAppareil famille, Pagination pagination) {
            List<Appareil> retenus = contenu.stream()
                    .filter(appareil -> appareil.etablissement().equals(contexte.etablissement()))
                    .filter(appareil -> etat == null || appareil.etat() == etat)
                    .filter(appareil -> famille == null || appareil.famille() == famille)
                    .toList();
            return Page.de(retenus, pagination, retenus.size());
        }

        @Override
        public List<Appareil> chezLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(appareil -> appareil.etablissement().equals(contexte.etablissement()))
                    .filter(appareil -> appareil.usagerCourant().filter(usager::equals).isPresent())
                    .toList();
        }

        @Override
        public CompteursParc compteurs(ContexteAutorisation contexte) {
            List<Appareil> siens = contenu.stream()
                    .filter(appareil -> appareil.etablissement().equals(contexte.etablissement()))
                    .toList();
            return new CompteursParc(
                    siens.size(),
                    siens.stream().filter(appareil -> appareil.etat().estChezLUsager()).count(),
                    siens.stream().filter(appareil -> appareil.etat().estDisponible()).count(),
                    siens.stream().mapToInt(Appareil::reattributions).sum(),
                    siens.stream().filter(appareil -> appareil.etat() == EtatAppareil.EN_DEFAUT
                            || appareil.etat() == EtatAppareil.PERDU).count());
        }
    }

    /**
     * Rédaction des protocoles : brouillons librement modifiables, versions publiées immuables.
     *
     * <p>Les versions sont conservées <strong>toutes</strong>, jamais remplacées : c'est ce qui
     * permet à une mesure retransmise d'être évaluée avec les seuils de son époque.
     */
    public static class RedactionProtocoles implements DepotRedactionProtocoles {

        private final Map<String, BrouillonProtocole> brouillons = new LinkedHashMap<>();
        public final List<VersionPubliee> publiees = new ArrayList<>();

        @Override
        public void enregistrerBrouillon(BrouillonProtocole brouillon) {
            brouillons.put(cle(brouillon.etablissement(), brouillon.code()), copie(brouillon));
        }

        /** Copié à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static BrouillonProtocole copie(BrouillonProtocole brouillon) {
            return BrouillonProtocole.reconstituer(brouillon.code(), brouillon.etablissement(),
                    brouillon.libelle(), List.copyOf(brouillon.parametres()),
                    List.copyOf(brouillon.regles()), List.copyOf(brouillon.questionnaires()),
                    brouillon.modifiePar(), brouillon.modifieA());
        }

        @Override
        public Optional<BrouillonProtocole> brouillon(ContexteAutorisation contexte, String code) {
            return Optional.ofNullable(brouillons.get(cle(contexte.etablissement(), code)))
                    .map(RedactionProtocoles::copie);
        }

        @Override
        public Page<BrouillonProtocole> brouillons(ContexteAutorisation contexte,
                                                   Pagination pagination) {
            List<BrouillonProtocole> siens = brouillons.values().stream()
                    .filter(brouillon -> brouillon.etablissement().equals(contexte.etablissement()))
                    .toList();
            return Page.de(siens, pagination, siens.size());
        }

        @Override
        public void publier(VersionPubliee version) {
            publiees.add(version);
        }

        @Override
        public int prochainNumeroDeVersion(ContexteAutorisation contexte, String code) {
            return versions(contexte, code).stream()
                    .mapToInt(VersionPubliee::numeroVersion).max().orElse(0) + 1;
        }

        @Override
        public List<VersionPubliee> versions(ContexteAutorisation contexte, String code) {
            return publiees.stream()
                    .filter(version -> version.etablissement().equals(contexte.etablissement()))
                    .filter(version -> version.code().equals(code))
                    .toList();
        }

        @Override
        public Optional<VersionPubliee> version(ContexteAutorisation contexte, String code,
                                                int numeroVersion) {
            return versions(contexte, code).stream()
                    .filter(version -> version.numeroVersion() == numeroVersion)
                    .findFirst();
        }

        private static String cle(IdentifiantEtablissement etablissement, String code) {
            return etablissement.code() + "/" + code;
        }
    }

    /** Rédaction des questionnaires — même régime que les protocoles (AD-22). */
    public static final class RedactionQuestionnaires implements DepotRedactionQuestionnaires {

        private final Map<String, BrouillonQuestionnaire> brouillons = new LinkedHashMap<>();
        private final Map<String, List<VersionQuestionnaire>> publiees = new LinkedHashMap<>();

        @Override
        public void enregistrerBrouillon(BrouillonQuestionnaire brouillon) {
            brouillons.put(cle(brouillon.etablissement(), brouillon.code()), copie(brouillon));
        }

        /** Copié à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static BrouillonQuestionnaire copie(BrouillonQuestionnaire brouillon) {
            return BrouillonQuestionnaire.reconstituer(brouillon.code(), brouillon.etablissement(),
                    brouillon.titre(), List.copyOf(brouillon.questions()),
                    brouillon.modifiePar(), brouillon.modifieA()).destineA(brouillon.destination())
                    .enrichiDe(brouillon.sections(), brouillon.validations(), brouillon.applicabilite());
        }

        @Override
        public Optional<BrouillonQuestionnaire> brouillon(ContexteAutorisation contexte,
                                                          String code) {
            return Optional.ofNullable(brouillons.get(cle(contexte.etablissement(), code)))
                    .map(RedactionQuestionnaires::copie);
        }

        @Override
        public Page<BrouillonQuestionnaire> brouillons(ContexteAutorisation contexte,
                                                       Pagination pagination) {
            List<BrouillonQuestionnaire> siens = brouillons.values().stream()
                    .filter(brouillon -> brouillon.etablissement().equals(contexte.etablissement()))
                    .map(RedactionQuestionnaires::copie)
                    .toList();
            return Page.de(siens, pagination, siens.size());
        }

        @Override
        public void abandonnerBrouillon(ContexteAutorisation contexte, String code) {
            brouillons.remove(cle(contexte.etablissement(), code));
        }

        @Override
        public void publier(ContexteAutorisation contexte, VersionQuestionnaire version) {
            publiees.computeIfAbsent(cle(contexte.etablissement(), version.code()),
                    inexistant -> new ArrayList<>()).add(version);
        }

        @Override
        public int prochainNumeroDeVersion(ContexteAutorisation contexte, String code) {
            return versions(contexte, code).stream()
                    .mapToInt(VersionQuestionnaire::numeroVersion).max().orElse(0) + 1;
        }

        @Override
        public List<VersionQuestionnaire> versions(ContexteAutorisation contexte, String code) {
            return publiees.getOrDefault(cle(contexte.etablissement(), code), List.of());
        }

        private static String cle(IdentifiantEtablissement etablissement, String code) {
            return etablissement.code() + "/" + code;
        }
    }

    /** Sessions d'appel média. */
    public static class Appels implements DepotAppels {

        public final List<SessionAppel> contenu = new ArrayList<>();

        /** Instantané reconstitué : voir la note du dépôt de parc. */
        @Override
        public void enregistrer(SessionAppel session) {
            contenu.removeIf(existant -> existant.identifiant().equals(session.identifiant()));
            contenu.add(copie(session));
        }

        /** Copiée à l'écriture et à la lecture : voir la note du dépôt de parc. */
        static SessionAppel copie(SessionAppel session) {
            return SessionAppel.reconstituer(session.identifiant(), session.usager(),
                    session.etablissement(), session.nature(), session.avecVideo(),
                    session.ouvertPar(), session.ouvertA(), session.alerteLiee().orElse(null),
                    new SessionAppel.EtatPersisteAppel(session.etat(),
                            Set.copyOf(session.participants()), session.demarreA().orElse(null),
                            session.termineA().orElse(null)));
        }

        @Override
        public Optional<SessionAppel> appel(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(session -> session.identifiant().equals(identifiant))
                    .filter(session -> session.etablissement().equals(contexte.etablissement()))
                    .map(Appels::copie)
                    .findFirst();
        }

        @Override
        public List<SessionAppel> appelsOuvertsDe(ContexteAutorisation contexte,
                                                  IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(session -> session.usager().equals(usager))
                    .filter(session -> session.etablissement().equals(contexte.etablissement()))
                    .filter(session -> !session.etat().estTerminal())
                    .map(Appels::copie)
                    .toList();
        }

        @Override
        public Page<SessionAppel> historique(ContexteAutorisation contexte,
                                             IdentifiantUsager usager, Pagination pagination) {
            List<SessionAppel> siens = contenu.stream()
                    .filter(session -> session.usager().equals(usager))
                    .filter(session -> session.etablissement().equals(contexte.etablissement()))
                    .map(Appels::copie)
                    .toList();
            return Page.de(siens, pagination, siens.size());
        }

        @Override
        public CompteursAppels compteurs(ContexteAutorisation contexte, Instant depuis) {
            List<SessionAppel> siens = contenu.stream()
                    .filter(session -> session.etablissement().equals(contexte.etablissement()))
                    .filter(session -> !session.ouvertA().isBefore(depuis))
                    .toList();
            return new CompteursAppels(siens.size(),
                    siens.stream().filter(session -> session.demarreA().isPresent()).count(),
                    siens.stream().filter(session -> session.etat() == EtatAppel.MANQUE).count(),
                    Duration.ZERO);
        }

        @Override
        public List<SessionAppel> appelsOuvertsExpires(Instant maintenant, int lot) {
            return contenu.stream().filter(session -> session.aSonneDansLeVide(maintenant))
                    .limit(lot).map(Appels::copie).toList();
        }

        @Override
        public List<SessionAppel> appelsEnCoursAbandonnes(Instant maintenant, int lot) {
            return contenu.stream().filter(session -> session.estAbandonneA(maintenant))
                    .limit(lot).map(Appels::copie).toList();
        }
    }

    /** Émetteur de jetons média — rend un jeton lisible, sans joindre aucun serveur. */
    public static final class JetonsMedia implements EmetteurJetonMedia {

        @Override
        public JetonAccesMedia emettre(SessionAppel session, String participant,
                                       boolean peutPublier) {
            return new JetonAccesMedia("jeton-" + participant,
                    "salle-" + session.identifiant(), session.ouvertA().plusSeconds(3600),
                    "wss://media.exemple.test", peutPublier);
        }

        @Override
        public JetonAccesMedia emettrePourLaSalle(String nomDeSalle, String participant, boolean peutPublier) {
            return new JetonAccesMedia("jeton-" + participant, nomDeSalle, java.time.Instant.parse(
                    "2030-01-01T00:00:00Z"), "wss://media.exemple.test", peutPublier);
        }
    }

    /** Messagerie et envois de notification. */
    public static final class Communication implements DepotCommunication {

        public final List<Message> messages = new ArrayList<>();
        public final List<EnvoiNotification> envois = new ArrayList<>();
        private final Episodes episodes;

        public Communication() {
            this(new Episodes());
        }

        /** Les épisodes disent l'équipe responsable de chaque usager, que consulte la portée d'équipe. */
        public Communication(Episodes episodes) {
            this.episodes = episodes;
        }

        @Override
        public void enregistrerMessage(Message message) {
            messages.removeIf(existant -> existant.identifiant().equals(message.identifiant()));
            messages.add(message);
        }

        @Override
        public Page<Message> fil(ContexteAutorisation contexte, IdentifiantUsager usager,
                                 Pagination pagination) {
            List<Message> siens = siens(contexte, usager);
            return Page.de(siens, pagination, siens.size());
        }

        @Override
        public List<Message> messagesNonLus(ContexteAutorisation contexte,
                                            IdentifiantUsager usager) {
            return siens(contexte, usager).stream()
                    .filter(message -> message.luA() == null).toList();
        }

        @Override
        public Optional<Message> message(ContexteAutorisation contexte, UUID identifiant) {
            return messages.stream()
                    .filter(message -> message.identifiant().equals(identifiant))
                    .filter(message -> message.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public List<Conversation> conversations(ContexteAutorisation contexte, String lecteur,
                                                PorteeDeLecture portee, int limite) {
            return messages.stream()
                    .filter(message -> message.etablissement().equals(contexte.etablissement()))
                    .map(Message::usager).distinct()
                    .filter(usager -> portee.couvre(episodes.episodeOuvert(usager)
                            .flatMap(EpisodeSuivi::equipeResponsable)))
                    .limit(limite)
                    .map(usager -> new Conversation(usager,
                            (int) messagesNonLus(contexte, usager).stream()
                                    .filter(message -> !message.auteur().equals(lecteur))
                                    .filter(message -> message.seLitDuCoteDe(Message.RoleAuteur.de(contexte)))
                                    .count(),
                            siens(contexte, usager).getLast().envoyeA(),
                            siens(contexte, usager).getLast().auteur(),
                            siens(contexte, usager).getLast().contenu()))
                    .toList();
        }

        @Override
        public void consignerEnvoi(EnvoiNotification envoi) {
            envois.add(envoi);
        }

        @Override
        public List<UUID> occurrencesDejaRappelees(IdentifiantUsager usager, Instant depuis) {
            return envois.stream()
                    .filter(envoi -> envoi.usager().equals(usager))
                    .filter(envoi -> !envoi.emisA().isBefore(depuis))
                    .filter(EnvoiNotification::remis)
                    .map(EnvoiNotification::occurrence)
                    .filter(java.util.Objects::nonNull)
                    .toList();
        }

        private List<Message> siens(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return messages.stream()
                    .filter(message -> message.usager().equals(usager))
                    .filter(message -> message.etablissement().equals(contexte.etablissement()))
                    .toList();
        }
    }

    /** Appairages d'objets connectés et archive des trames. */
    public static class ObjetsConnectes implements DepotObjetsConnectes {

        public final List<AppairageAppareil> appairages = new ArrayList<>();
        public final List<TrameArchivee> archive = new ArrayList<>();

        @Override
        public void enregistrerAppairage(AppairageAppareil appairage) {
            appairages.removeIf(existant ->
                    existant.numeroDeSerie().equals(appairage.numeroDeSerie())
                            && existant.appairéA().equals(appairage.appairéA()));
            appairages.add(copie(appairage));
        }

        /** Copié à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static AppairageAppareil copie(AppairageAppareil appairage) {
            return AppairageAppareil.reconstituer(appairage.numeroDeSerie(),
                    appairage.codeModele(), appairage.usager(), appairage.etablissement(),
                    appairage.appairePar(), appairage.appairéA(),
                    appairage.termineA().orElse(null), appairage.motifDeFin().orElse(null));
        }

        @Override
        public Optional<AppairageAppareil> appairageActif(String numeroDeSerie) {
            String recherche = numeroDeSerie == null ? "" : numeroDeSerie.trim().toUpperCase();
            return appairages.stream()
                    .filter(appairage -> appairage.numeroDeSerie().equals(recherche))
                    .filter(appairage -> appairage.termineA().isEmpty())
                    .findFirst()
                    .map(ObjetsConnectes::copie);
        }

        @Override
        public Optional<AppairageAppareil> appairageActif(ContexteAutorisation contexte,
                                                          String numeroDeSerie) {
            return appairageActif(numeroDeSerie)
                    .filter(appairage -> appairage.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<AppairageAppareil> appairagesDe(ContexteAutorisation contexte,
                                                    IdentifiantUsager usager) {
            return appairages.stream()
                    .filter(appairage -> appairage.usager().equals(usager))
                    .filter(appairage -> appairage.etablissement().equals(contexte.etablissement()))
                    .map(ObjetsConnectes::copie)
                    .toList();
        }

        @Override
        public Page<AppairageAppareil> appairages(ContexteAutorisation contexte,
                                                  Pagination pagination) {
            List<AppairageAppareil> siens = appairages.stream()
                    .filter(appairage -> appairage.etablissement().equals(contexte.etablissement()))
                    .map(ObjetsConnectes::copie)
                    .toList();
            return Page.de(siens, pagination, siens.size());
        }

        @Override
        public void archiverLaTrame(TrameRecue trame, String etablissement, String resultat) {
            archive.add(new TrameArchivee(trame.numeroDeSerieAppareil(), trame.codeModele(),
                    java.util.HexFormat.of().formatHex(trame.charge()), trame.recueA(), resultat));
        }

        @Override
        public Page<TrameArchivee> trames(ContexteAutorisation contexte, String numeroDeSerie,
                                          Pagination pagination) {
            List<TrameArchivee> retenues = archive.stream()
                    .filter(trame -> numeroDeSerie == null
                            || trame.numeroDeSerie().equalsIgnoreCase(numeroDeSerie))
                    .toList();
            return Page.de(retenues, pagination, retenues.size());
        }
    }

    /** Bibliothèque de fiches éducatives et remises aux usagers. */
    public static class Education implements DepotEducation {

        public final List<FicheEducative> fiches = new ArrayList<>();
        public final List<RemiseFiche> remises = new ArrayList<>();

        @Override
        public void publierFiche(FicheEducative fiche) {
            fiches.add(fiche);
        }

        @Override
        public Optional<FicheEducative> ficheCourante(ContexteAutorisation contexte, String code) {
            return siennes(contexte, code).stream()
                    .max(Comparator.comparingInt(FicheEducative::numeroVersion));
        }

        @Override
        public Optional<FicheEducative> fiche(ContexteAutorisation contexte, String code,
                                              int numeroVersion) {
            return siennes(contexte, code).stream()
                    .filter(fiche -> fiche.numeroVersion() == numeroVersion).findFirst();
        }

        @Override
        public Page<FicheEducative> bibliotheque(ContexteAutorisation contexte,
                                                 Pagination pagination) {
            List<FicheEducative> courantes = fiches.stream()
                    .filter(fiche -> fiche.etablissement().equals(contexte.etablissement()))
                    .map(FicheEducative::code).distinct()
                    .map(code -> ficheCourante(contexte, code).orElseThrow())
                    .toList();
            return Page.de(courantes, pagination, courantes.size());
        }

        @Override
        public int prochainNumeroDeVersion(ContexteAutorisation contexte, String code) {
            return siennes(contexte, code).stream()
                    .mapToInt(FicheEducative::numeroVersion).max().orElse(0) + 1;
        }

        @Override
        public void enregistrerRemise(RemiseFiche remise) {
            remises.removeIf(existante -> existante.identifiant().equals(remise.identifiant()));
            remises.add(remise);
        }

        @Override
        public Optional<RemiseFiche> remise(ContexteAutorisation contexte, UUID identifiant) {
            return remises.stream()
                    .filter(remise -> remise.identifiant().equals(identifiant))
                    .filter(remise -> remise.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public List<RemiseFiche> remisesDe(ContexteAutorisation contexte,
                                           IdentifiantUsager usager) {
            return remises.stream()
                    .filter(remise -> remise.usager().equals(usager))
                    .filter(remise -> remise.etablissement().equals(contexte.etablissement()))
                    .toList();
        }

        private List<FicheEducative> siennes(ContexteAutorisation contexte, String code) {
            return fiches.stream()
                    .filter(fiche -> fiche.etablissement().equals(contexte.etablissement()))
                    .filter(fiche -> fiche.code().equals(code))
                    .toList();
        }
    }

    /** Notes d'intervention consignées au dossier. */
    public static class Interventions implements DepotInterventions {

        public final List<NoteIntervention> contenu = new ArrayList<>();

        @Override
        public void consigner(NoteIntervention note) {
            contenu.add(note);
        }

        @Override
        public Optional<NoteIntervention> note(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(note -> note.identifiant().equals(identifiant))
                    .filter(note -> note.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public Page<NoteIntervention> notesDe(ContexteAutorisation contexte,
                                              IdentifiantUsager usager, Pagination pagination) {
            List<NoteIntervention> siennes = contenu.stream()
                    .filter(note -> note.usager().equals(usager))
                    .filter(note -> note.etablissement().equals(contexte.etablissement()))
                    .toList();
            return Page.de(siennes, pagination, siennes.size());
        }

        @Override
        public ChargeIntervention charge(ContexteAutorisation contexte, Instant debut,
                                         Instant fin) {
            List<NoteIntervention> retenues = contenu.stream()
                    .filter(note -> note.etablissement().equals(contexte.etablissement()))
                    .filter(note -> !note.realiseeA().isBefore(debut)
                            && !note.realiseeA().isAfter(fin))
                    .toList();
            return new ChargeIntervention(retenues.size(),
                    retenues.stream().map(NoteIntervention::duree)
                            .filter(java.util.Objects::nonNull)
                            .reduce(Duration.ZERO, Duration::plus),
                    retenues.stream().map(NoteIntervention::usager).distinct().count());
        }

        public final List<ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote> addenda = new ArrayList<>();

        @Override
        public void ajouterAddenda(ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote complement) {
            addenda.add(complement);
        }

        @Override
        public List<ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote> addendaDe(
                ContexteAutorisation contexte, java.util.Collection<UUID> notes) {
            return addenda.stream()
                    .filter(complement -> complement.etablissement().equals(contexte.etablissement()))
                    .filter(complement -> notes.contains(complement.note()))
                    .toList();
        }
    }

    /** Journal d'utilisation. */
    public static final class Journal implements DepotJournal {

        public final List<EntreeJournal> contenu = new ArrayList<>();

        @Override
        public void consigner(EntreeJournal entree) {
            contenu.add(entree);
        }

        @Override
        public long compterAuteursActifs(ContexteAutorisation contexte, Instant depuis,
                                         Instant jusqua) {
            return retenues(contexte, depuis, jusqua).stream()
                    .map(EntreeJournal::auteur).distinct().count();
        }

        @Override
        public Map<ActeJournalise, Long> repartitionParActe(ContexteAutorisation contexte,
                                                            Instant depuis, Instant jusqua) {
            Map<ActeJournalise, Long> repartition = new LinkedHashMap<>();
            retenues(contexte, depuis, jusqua)
                    .forEach(entree -> repartition.merge(entree.acte(), 1L, Long::sum));
            return repartition;
        }

        @Override
        public List<CompteurAuteur> actesParAuteur(ContexteAutorisation contexte, Instant depuis,
                                                   Instant jusqua, int limite) {
            Map<String, long[]> parAuteur = new LinkedHashMap<>();
            for (EntreeJournal entree : retenues(contexte, depuis, jusqua)) {
                long[] compteurs = parAuteur.computeIfAbsent(entree.auteur(),
                        inexistant -> new long[2]);
                compteurs[1]++;
                if (entree.acte().estClinique()) {
                    compteurs[0]++;
                }
            }
            return parAuteur.entrySet().stream()
                    .map(entree -> new CompteurAuteur(entree.getKey(), entree.getValue()[0],
                            entree.getValue()[1]))
                    .sorted(Comparator.comparingLong(CompteurAuteur::actesTotaux).reversed())
                    .limit(limite)
                    .toList();
        }

        @Override
        public Page<EntreeJournal> consulter(ContexteAutorisation contexte, Instant depuis,
                                             Instant jusqua, Pagination pagination) {
            List<EntreeJournal> retenues = retenues(contexte, depuis, jusqua);
            return Page.de(retenues.stream().skip(pagination.decalage()).limit(pagination.taillePage())
                    .toList(), pagination, retenues.size());
        }

        private List<EntreeJournal> retenues(ContexteAutorisation contexte, Instant depuis,
                                             Instant jusqua) {
            return contenu.stream()
                    .filter(entree -> entree.etablissement().equals(contexte.etablissement()))
                    .filter(entree -> !entree.survenuA().isBefore(depuis)
                            && !entree.survenuA().isAfter(jusqua))
                    .toList();
        }
    }

    /**
     * Réglage des rappels — une entrée par établissement.
     *
     * <p>Vide par défaut, ce qui est l'état normal d'un établissement qui n'a rien fixé : le cas
     * d'utilisation doit alors retomber sur le réglage par défaut, non se taire.
     */
    public static class Reglages implements DepotReglageDesRappels {

        private final Map<String, ReglageDesRappels> contenu = new LinkedHashMap<>();
        private final ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements calendrier;

        /** Tous les établissements à l'heure de l'Est. */
        public Reglages() {
            this(etablissement -> java.time.Clock.system(java.time.ZoneId.of("America/Toronto")));
        }

        public Reglages(ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements calendrier) {
            this.calendrier = calendrier;
        }

        @Override
        public void enregistrer(ReglageDesRappels reglage) {
            contenu.put(reglage.etablissement().code(), reglage);
        }

        /**
         * Comme l'adaptateur JPA : un fuseau non imposé se relit au calendrier de l'établissement,
         * de sorte qu'un changement de son fuseau s'applique sans réenregistrer l'horaire.
         */
        @Override
        public Optional<ReglageDesRappels> reglageDe(ContexteAutorisation contexte) {
            return Optional.ofNullable(contenu.get(contexte.etablissement().code()))
                    .map(reglage -> reglage.fuseauImpose() ? reglage
                            : new ReglageDesRappels(reglage.etablissement(),
                                    reglage.debutDeLaJournee(), reglage.finDeLaJournee(),
                                    reglage.avance(), reglage.grace(),
                                    calendrier.horlogeDe(reglage.etablissement()).getZone(), false));
        }
    }

    /** Provenance des questionnaires — une entrée par établissement et par code. */
    public static class Provenances implements DepotProvenanceQuestionnaires {

        private final Map<String, ProvenanceQuestionnaire> contenu = new LinkedHashMap<>();

        @Override
        public void enregistrer(ProvenanceQuestionnaire provenance) {
            contenu.put(cle(provenance.etablissement(), provenance.code()), provenance);
        }

        @Override
        public Optional<ProvenanceQuestionnaire> provenanceDe(ContexteAutorisation contexte,
                                                              String code) {
            return Optional.ofNullable(contenu.get(cle(contexte.etablissement(), code)));
        }

        @Override
        public List<ProvenanceQuestionnaire> toutes(ContexteAutorisation contexte) {
            return contenu.values().stream()
                    .filter(provenance ->
                            provenance.etablissement().equals(contexte.etablissement()))
                    .toList();
        }

        private static String cle(IdentifiantEtablissement etablissement, String code) {
            return etablissement.code() + "/" + code;
        }
    }

    /**
     * Registre des comptes d'un établissement.
     *
     * <p>La lecture filtre par établissement, comme le fait la vraie requête : un décompte de
     * licences qui remonterait les comptes du voisin ferait payer à un établissement les accès d'un
     * autre.
     */
    /** Registre des établissements; l'agrégat est immuable, aucune copie n'est nécessaire. */
    public static class Etablissements
            implements ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements {

        private final Map<IdentifiantEtablissement,
                ca.vinaitsolution.telesoin.domain.tenant.Etablissement> contenu = new LinkedHashMap<>();

        @Override
        public List<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> tous() {
            return List.copyOf(contenu.values());
        }

        @Override
        public Optional<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> parIdentifiant(
                IdentifiantEtablissement identifiant) {
            return Optional.ofNullable(contenu.get(identifiant));
        }

        @Override
        public void enregistrer(ca.vinaitsolution.telesoin.domain.tenant.Etablissement etablissement) {
            contenu.put(etablissement.identifiant(), etablissement);
        }
    }

    public static class Comptes implements DepotComptes,
            ca.vinaitsolution.telesoin.domain.identite.AnnuaireDesAdministrateurs {

        private final Map<String, CompteUtilisateur> contenu = new LinkedHashMap<>();

        public Comptes avec(CompteUtilisateur compte) {
            contenu.put(compte.identifiant(), copie(compte));
            return this;
        }

        /** Copié à l'écriture et à la lecture : voir la note du dépôt des problèmes. */
        static CompteUtilisateur copie(CompteUtilisateur compte) {
            return CompteUtilisateur.reconstituer(compte.identifiant(), compte.identifiantMetier(),
                    compte.etablissement(), compte.nomAffichage(), compte.roles(), compte.creeA(),
                    new CompteUtilisateur.EtatPersiste(compte.empreinteMotDePasse(),
                            compte.estActif(), compte.echecsConsecutifs(),
                            compte.verrouilleJusqua().orElse(null),
                            compte.derniereConnexion().orElse(null),
                            compte.motDePasseAChanger()));
        }

        @Override
        public Optional<CompteUtilisateur> parIdentifiantDeConnexion(String identifiant) {
            return Optional.ofNullable(contenu.get(identifiant)).map(Comptes::copie);
        }

        @Override
        public List<CompteUtilisateur> deLEtablissement(ContexteAutorisation contexte,
                                                        IdentifiantEtablissement etablissement) {
            contexte.exigerMemeEtablissement(etablissement);
            return contenu.values().stream()
                    .filter(compte -> compte.etablissement().equals(etablissement))
                    .map(Comptes::copie)
                    .toList();
        }

        @Override
        public List<CompteUtilisateur> administrateursDe(IdentifiantEtablissement etablissement) {
            return contenu.values().stream()
                    .filter(compte -> compte.etablissement().equals(etablissement))
                    .filter(compte -> compte.roles().contains(
                            ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_ADMINISTRATION))
                    .sorted(java.util.Comparator.comparing(CompteUtilisateur::nomAffichage))
                    .map(Comptes::copie)
                    .toList();
        }

        @Override
        public void enregistrer(CompteUtilisateur compte) {
            contenu.put(compte.identifiant(), copie(compte));
        }
    }
}
