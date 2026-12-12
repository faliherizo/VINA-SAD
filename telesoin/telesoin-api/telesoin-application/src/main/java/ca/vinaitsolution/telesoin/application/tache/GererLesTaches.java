package ca.vinaitsolution.telesoin.application.tache;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import ca.vinaitsolution.telesoin.domain.tache.HistoriqueDeTache;
import ca.vinaitsolution.telesoin.domain.tache.NoteDeRealisation;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Gestion des tâches de suivi (section 8 de l'avis).
 *
 * <p>Décision d'architecture AD-25. Une tâche a toujours un porteur : à défaut d'intervenant nommé,
 * l'équipe responsable de l'épisode. Le repli est automatique parce qu'une tâche sans porteur
 * encombre la liste de tout le monde en n'étant le problème de personne.
 *
 * <p>Les tâches dérivées d'un fait — une alerte, un appareil en défaut — sont
 * <strong>dédupliquées sur ce fait</strong> : réévaluer la même alerte ne crée pas une seconde
 * tâche. Sans cela, la file se remplirait de doublons et cesserait d'être lue, ce qui est la seule
 * façon certaine de rendre une liste de tâches inutile.
 *
 * <p><strong>Portée</strong> (FONC-T01). À portée d'équipe, la file et ses compteurs ne portent que
 * sur les tâches dont l'équipe porteuse est une équipe active de la personne — celle de l'épisode à
 * l'ouverture de la tâche. Une tâche sans équipe relève de l'établissement et reste hors de vue.
 */
public class GererLesTaches {

    private static final String CONSULTER = "prise-en-charge.taches.consulter";

    private final DepotTaches depot;
    private final DepotEpisodesSuivi depotEpisodes;
    private final PorteeDesEquipes portee;
    private final DepotUsagers depotUsagers;
    private static final String GERER = "prise-en-charge.taches.gerer";

    private final CyclesDeVie cycles;
    private final MotifDeReassignation motifDeReassignation;
    private final PorteursDeTaches porteursAdmissibles;
    private final CalendrierDesEtablissements calendrier;
    private final Clock horloge;

    /**
     * Les règles de l'établissement que suivent les tâches : leur cycle de vie (DYN-08), l'exigence
     * d'un motif à la réassignation, et son calendrier — le fuseau où se lit l'heure d'une réalisation
     * (Devis 5.7).
     */
    public record Regles(CyclesDeVie cycles, MotifDeReassignation motifDeReassignation,
                         CalendrierDesEtablissements calendrier, PorteursDeTaches porteurs) {
    }

    public GererLesTaches(DepotTaches depot, DepotEpisodesSuivi depotEpisodes,
                          DepotOrganisation depotOrganisation, DepotUsagers depotUsagers,
                          Regles regles, Clock horloge) {
        this.cycles = regles.cycles();
        this.motifDeReassignation = regles.motifDeReassignation();
        this.calendrier = regles.calendrier();
        this.porteursAdmissibles = regles.porteurs();
        this.depot = depot;
        this.depotEpisodes = depotEpisodes;
        this.portee = new PorteeDesEquipes(depotOrganisation);
        this.depotUsagers = depotUsagers;
        this.horloge = horloge;
    }

    /**
     * Une transition que la personne peut emprunter depuis l'état courant (DYN-08).
     *
     * @param realisationExigee vrai si elle achève la tâche (nature « Faite ») : l'écran demande
     *                          alors la note de réalisation (Devis 5.7)
     */
    public record VueTransition(String code, String libelle, boolean motifExige, boolean realisationExigee) {
    }

    /** Transition demandée, son motif quand elle en exige un, et la réalisation quand elle achève la tâche. */
    public record Passage(String transition, String motif, Realisation realisation) {

        /** Un passage qui n'achève pas la tâche. */
        public Passage(String transition, String motif) {
            this(transition, motif, null);
        }
    }

    /**
     * La réalisation documentée à l'achèvement (Devis 5.7, ADR-0052).
     *
     * @param constat        ce qui a été fait ou constaté
     * @param dureeEnMinutes la durée réelle; {@code null} si elle n'a pas été notée
     * @param realiseeLe     date et heure de la réalisation, au fuseau de l'établissement — c'est l'heure
     *                       que lit la personne sur place; {@code null} pour « à l'instant »
     */
    public record Realisation(String constat, Integer dureeEnMinutes, LocalDateTime realiseeLe) {

        NoteDeRealisation versNote(ZoneId fuseau, Instant maintenant) {
            return new NoteDeRealisation(constat, dureeEnMinutes,
                    realiseeLe == null ? maintenant : realiseeLe.atZone(fuseau).toInstant());
        }
    }

    /**
     * La note de réalisation telle que l'historique la montre : la date et l'heure au fuseau de
     * l'établissement, que l'écran affiche telles quelles, et l'instant pour qui en a besoin.
     */
    public record VueRealisation(String constat, Integer dureeEnMinutes, LocalDateTime realiseeLe,
                                 String fuseau, Instant realiseeA) {
    }

    /**
     * Réassignation demandée : l'intervenant à qui confier la tâche — aucun pour la rendre à son
     * équipe — et le motif, exigé selon la règle de l'établissement.
     */
    public record Reassignation(String intervenant, String motif) {
    }

    public record CommandeOuverture(IdentifiantUsager usager, String libelle, Instant echeance,
                                    String assigneA, OrigineTache origine, UUID faitDeclencheur) {
    }

    /**
     * Une tâche, telle que la file l'affiche.
     *
     * <p>Le <strong>nom</strong> de la personne concernée y figure, et pas seulement son
     * identifiant : une file qui annonce « Rappeler pour la saturation » sans dire de qui il s'agit
     * oblige à ouvrir chaque tâche pour savoir laquelle presse. C'est l'information qui décide de
     * l'ordre dans lequel on travaille.
     */
    public record VueTache(String identifiant, String usager, String nomUsager, String libelle,
                           Instant echeance, String assigneA, String equipeAssignee, String etat,
                           String libelleEtat, String origine, String libelleOrigine,
                           boolean enRetard, String motifDeCloture, String creePar, Instant creeeA,
                           String etatDuCycle, List<VueTransition> transitions,
                           boolean motifDeReassignationExige, boolean aVoir) {
    }

    /** Nature d'un pas de l'historique : l'écran ne la devine pas à partir de champs absents. */
    public enum NatureDEtape { OUVERTURE, TRANSITION, REASSIGNATION }

    /**
     * Un pas de l'historique d'une tâche, nommé dans les termes de la version du cycle qu'elle suit.
     * La ligne d'ouverture n'a ni état de départ ni transition; la réassignation n'a pas de
     * transition, reste dans son état et dit qui portait la tâche et qui la porte — un intervenant
     * absent signifiant l'équipe seule.
     */
    public record VueEtapeDeTache(NatureDEtape nature, String de, String libelleDe, String vers,
                                  String libelleVers, String transition, String libelleTransition,
                                  int versionDuCycle, String auteur, Instant survenueA, String motif,
                                  String intervenantAvant, String intervenantApres, VueRealisation realisation) {
    }

    /**
     * L'historique d'une tâche, et s'il est complet : une tâche ouverte avant sa conservation n'a
     * que sa ligne d'ouverture, et l'écran doit le dire plutôt que de laisser croire qu'elle a été
     * close sans étape.
     */
    public record VueHistorique(List<VueEtapeDeTache> transitions, boolean complet) {
    }

    @Journalise(ActeJournalise.OUVRIR_TACHE)
    public String ouvrir(ContexteAutorisation contexte, CommandeOuverture commande) {
        contexte.exigerPermission("prise-en-charge.taches.gerer",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);

        if (commande.faitDeclencheur() != null) {
            var dejaOuverte = depot.ouverteFor(contexte, commande.faitDeclencheur());
            if (dejaOuverte.isPresent()) {
                return dejaOuverte.get().identifiant().toString();
            }
        }

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, commande.usager())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.tache.usager-aucun-suivi-ouvert-tache-aurait-porteur",
                        "Cet usager n'a aucun suivi ouvert : la tâche n'aurait pas de porteur."));

        IdentifiantEquipe equipe = episode.equipeResponsable().orElse(null);
        String assigne = commande.assigneA();
        exigerUnPorteurAdmissible(contexte, assigne);
        if ((assigne == null || assigne.isBlank()) && equipe == null) {
            // Ni intervenant nommé, ni équipe sur l'épisode : la tâche revient à son auteur, qui
            // sait au moins pourquoi il l'a créée.
            assigne = contexte.identifiantUtilisateur();
        }

        Tache tache = Tache.ouvrir(new Tache.Ouverture(commande.usager(), contexte.etablissement(),
                commande.libelle(), commande.echeance(), assigne, equipe, commande.origine(),
                commande.faitDeclencheur(), contexte.identifiantUtilisateur()),
                cycles.enVigueur(contexte.etablissement(), CycleDeVieDesTaches.OBJET), horloge.instant());

        depot.enregistrer(tache);
        if (tache.origine() == OrigineTache.MANUELLE) {
            // Qui crée la tâche l'a sous les yeux : elle n'est « à voir » que pour les autres (US-632). Une tâche
            // née d'une alerte ou d'un questionnaire reste à voir pour tous, même pour la personne dont le geste
            // l'a déclenchée sans qu'elle la lise.
            depot.consignerLaConsultation(contexte, tache.identifiant(), tache.creeeA());
        }
        return tache.identifiant().toString();
    }

    /**
     * Ouverture d'une tâche confiée à une équipe nommée, hors de tout épisode de suivi.
     *
     * @param equipe équipe porteuse — celle de l'intervention planifiée, par exemple
     */
    public record CommandeDEquipe(IdentifiantUsager usager, IdentifiantEquipe equipe, String libelle,
                                  Instant echeance, OrigineTache origine, UUID faitDeclencheur) {
    }

    /**
     * Ouvre une tâche portée par une équipe nommée (ADR-0050) : une saisie de terrain en conflit doit être
     * réconciliée par l'équipe qui a planifié la visite, que l'usager ait ou non un suivi ouvert — les
     * visites à domicile ne relèvent pas toutes de la télésurveillance. Dédupliquée sur son fait, comme
     * {@link #ouvrir}.
     */
    @Journalise(ActeJournalise.OUVRIR_TACHE)
    public String ouvrirPourLEquipe(ContexteAutorisation contexte, CommandeDEquipe commande) {
        contexte.exigerPermission("prise-en-charge.taches.gerer",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        if (commande.equipe() == null) {
            throw new RegleMetierViolee("refus.application.tache.tache-confiee-equipe-nomme-equipe",
                    "Une tâche confiée à une équipe nomme cette équipe.");
        }
        Optional<Tache> dejaOuverte = commande.faitDeclencheur() == null ? Optional.empty()
                : depot.ouverteFor(contexte, commande.faitDeclencheur());
        if (dejaOuverte.isPresent()) {
            return dejaOuverte.get().identifiant().toString();
        }
        Tache tache = Tache.ouvrir(new Tache.Ouverture(commande.usager(), contexte.etablissement(),
                commande.libelle(), commande.echeance(), null, commande.equipe(), commande.origine(),
                commande.faitDeclencheur(), contexte.identifiantUtilisateur()),
                cycles.enVigueur(contexte.etablissement(), CycleDeVieDesTaches.OBJET), horloge.instant());
        depot.enregistrer(tache);
        return tache.identifiant().toString();
    }

    /**
     * Fait avancer une tâche selon le cycle de vie qu'elle a retenu (DYN-08).
     *
     * <p>La permission vient de la transition configurée par l'établissement, non d'un rôle codé :
     * c'est ce qui permet de réserver « Valider » au médecin sans livraison. Même portée d'équipe
     * que la réassignation : une adresse saisie à la main ne doit pas faire avancer une tâche que
     * la file a cachée.
     */
    @Journalise(ActeJournalise.FAIRE_AVANCER_UNE_TACHE)
    public void transiter(ContexteAutorisation contexte, String identifiant, Passage passage) {
        Tache tache = charger(contexte, identifiant);
        portee.exiger(contexte, GERER, tache.equipeAssignee());
        DefinitionDeCycleDeVie cycle = cycleDe(tache);
        TransitionDuCycle transition = cycle.transition(passage.transition(), tache.position().etat());
        if (!contexte.possedePermission(transition.permission())) {
            throw new AccesRefuse("refus.application.tache.permission-requise-absente",
                    "Permission requise absente : {{transition}}",
                    ParametreDeRefus.texte("transition", String.valueOf(transition.permission())));
        }
        Instant maintenant = horloge.instant();
        NoteDeRealisation note = passage.realisation() == null ? null
                : passage.realisation().versNote(fuseauDe(tache), maintenant);
        tache.transiter(cycle, new Tache.Passage(passage.transition(), passage.motif(),
                contexte.identifiantUtilisateur(), maintenant, note));
        depot.enregistrer(tache);
        depot.consignerLaConsultation(contexte, tache.identifiant(), maintenant);
    }

    /** Le fait qu'un geste résout : l'origine de la tâche et le fait qui l'a fait naître (ADR-0084). */
    public record FaitResolu(OrigineTache origine, UUID fait) {
    }

    /**
     * Achève la tâche qu'un geste d'un autre module vient de résoudre (ADR-0084) : la décision sur une saisie de
     * terrain en conflit achève la tâche de réconciliation que ce conflit avait ouverte.
     *
     * <p>Le droit est celui du geste, que son cas d'utilisation a déjà vérifié : la personne qui réconcilie n'a pas
     * à tenir la gestion des tâches. C'est pourquoi la tâche doit être exactement celle du fait résolu — même
     * origine, même fait déclencheur —, sans quoi rien n'est achevé. Le pas emprunté est le premier que le cycle
     * de la tâche offre vers un état de nature « Faite », avec le constat pour note de réalisation.
     *
     * @return vrai si la tâche est achevée; faux si elle était déjà close ou si son cycle n'offre aucun pas qui
     *         l'achève depuis son état — elle s'achève alors depuis la file
     */
    @Journalise(ActeJournalise.FAIRE_AVANCER_UNE_TACHE)
    public boolean acheverParLeGeste(ContexteAutorisation contexte, UUID identifiant, FaitResolu resolu,
                                     String constat) {
        Tache tache = depot.tache(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.tache.tache-introuvable",
                        "Tâche introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        contexte.exigerMemeEtablissement(tache.etablissement());
        if (tache.origine() != resolu.origine() || !tache.faitDeclencheur().map(resolu.fait()::equals).orElse(false)) {
            throw new RegleMetierViolee("refus.application.tache.geste-resout-tache-nee-meme-fait",
                    "Ce geste ne résout pas cette tâche : elle n'est pas née du même fait.");
        }
        DefinitionDeCycleDeVie cycle = cycleDe(tache);
        Optional<TransitionDuCycle> achevement = cycle.offertes(tache.position().etat(), permission -> true).stream()
                .filter(transition -> EtatTache.FAITE.name().equals(cycle.etat(transition.vers()).nature()))
                .findFirst();
        if (achevement.isEmpty()) {
            return false;
        }
        Instant maintenant = horloge.instant();
        tache.transiter(cycle, new Tache.Passage(achevement.get().code(), "Résolue par son geste",
                contexte.identifiantUtilisateur(), maintenant, new NoteDeRealisation(constat, null, maintenant)));
        depot.enregistrer(tache);
        return true;
    }

    /**
     * L'historique conservé d'une tâche, dans l'ordre (DYN-08).
     *
     * <p>Mêmes habilitations et même portée que la file : une adresse saisie à la main ne doit pas
     * ouvrir l'historique d'une tâche que la file a cachée.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_TACHES)
    public VueHistorique historique(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        Tache tache = depot.tache(contexte, cle(identifiant))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.tache.tache-introuvable",
                        "Tâche introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        portee.exiger(contexte, CONSULTER, tache.equipeAssignee());
        DefinitionDeCycleDeVie cycle = cycleDe(tache);
        HistoriqueDeTache historique = depot.historique(contexte, tache.identifiant());
        ZoneId fuseau = fuseauDe(tache);
        return new VueHistorique(historique.transitions().stream().map(pas -> versVue(pas, cycle, fuseau)).toList(),
                historique.estComplet(tache.position()));
    }

    private ZoneId fuseauDe(Tache tache) {
        return calendrier.horlogeDe(tache.etablissement()).getZone();
    }

    private static VueEtapeDeTache versVue(TransitionDeTache pas, DefinitionDeCycleDeVie cycle, ZoneId fuseau) {
        NatureDEtape nature = natureDe(pas);
        Optional<TransitionDeTache.ChangementDePorteur> porteurs = Optional.ofNullable(pas.reassignation());
        return new VueEtapeDeTache(nature, pas.de(), pas.estOrigine() ? null : cycle.etat(pas.de()).libelle(),
                pas.vers(), cycle.etat(pas.vers()).libelle(), pas.transition(),
                nature == NatureDEtape.TRANSITION ? cycle.transition(pas.transition(), pas.de()).libelle() : null,
                pas.versionDuCycle(), pas.auteur(), pas.survenueA(), pas.motif(),
                porteurs.map(TransitionDeTache.ChangementDePorteur::intervenantAvant).orElse(null),
                porteurs.map(TransitionDeTache.ChangementDePorteur::intervenantApres).orElse(null),
                pas.noteDeRealisation().map(note -> new VueRealisation(note.constat(), note.dureeEnMinutes(),
                        LocalDateTime.ofInstant(note.realiseeA(), fuseau), fuseau.getId(), note.realiseeA()))
                        .orElse(null));
    }

    private static NatureDEtape natureDe(TransitionDeTache pas) {
        if (pas.estOrigine()) {
            return NatureDEtape.OUVERTURE;
        }
        return pas.estReassignation() ? NatureDEtape.REASSIGNATION : NatureDEtape.TRANSITION;
    }

    /**
     * Confie la tâche à un autre intervenant, ou la rend à son équipe (Devis 2.7, 5.5).
     *
     * <p>Le passage est tracé deux fois, pour deux lectures : une ligne d'historique de la tâche,
     * qui dit qui la portait, qui la porte, qui l'a décidé, quand et pourquoi — c'est ce que lit
     * l'équipe —, et l'acte au journal d'utilisation, que lit l'audit. Mêmes habilitations que les
     * autres gestes sur la tâche, et même portée d'équipe que sa lecture : une adresse saisie à la
     * main ne doit pas déplacer une tâche que la file a cachée.
     */
    @Journalise(ActeJournalise.REASSIGNER_UNE_TACHE)
    public void reassigner(ContexteAutorisation contexte, String identifiant, Reassignation demande) {
        Tache tache = charger(contexte, identifiant);
        portee.exiger(contexte, GERER, tache.equipeAssignee());
        exigerUnPorteurAdmissible(contexte, demande.intervenant());
        Instant maintenant = horloge.instant();
        tache.reassigner(new Tache.Reassignation(demande.intervenant(), demande.motif(),
                        contexte.identifiantUtilisateur(), maintenant),
                motifDeReassignation.estExige(tache.etablissement()));
        depot.enregistrer(tache);
        depot.consignerLaConsultation(contexte, tache.identifiant(), maintenant);
    }

    /**
     * Consigne que la personne a ouvert la tâche (US-632) : la pastille « Tâches » compte celles qu'elle n'a pas
     * encore ouvertes, et doit tomber dès qu'elle en ouvre une — sur le poste comme sur le téléphone.
     *
     * <p>Mêmes habilitations et même portée que l'historique, qui est l'ouverture d'une tâche sur le poste : une
     * adresse saisie à la main ne doit pas faire « voir » une tâche que la file a cachée. Le pilote, qui lit sans
     * gérer, consigne aussi : la pastille est la sienne, non celle de l'équipe.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_TACHES)
    public void consulter(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        Tache tache = depot.tache(contexte, cle(identifiant))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.tache.tache-introuvable",
                        "Tâche introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        portee.exiger(contexte, CONSULTER, tache.equipeAssignee());
        depot.consignerLaConsultation(contexte, tache.identifiant(), horloge.instant());
    }

    /** Un porteur nommé doit pouvoir traiter la tâche; n'en nommer aucun la laisse à son équipe. */
    private void exigerUnPorteurAdmissible(ContexteAutorisation contexte, String porteur) {
        if (porteur == null || porteur.isBlank() || porteursAdmissibles.peutRecevoir(contexte, porteur)) {
            return;
        }
        throw new RegleMetierViolee("refus.application.tache.porteur-non-admissible",
                "« {{porteur}} » ne peut pas recevoir de tâche : seule une personne de l'établissement qui gère "
                        + "les tâches le peut, jamais l'usager ni son proche.",
                ParametreDeRefus.texte("porteur", porteur.strip()));
    }

    @Journalise(ActeJournalise.CONSULTER_LES_TACHES)
    public Page<VueTache> file(ContexteAutorisation contexte, DepotTaches.CritereTaches critere,
                               Pagination pagination) {
        contexte.exigerPermission(CONSULTER,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PARC);
        Instant maintenant = horloge.instant();
        Page<Tache> page = depot.file(contexte,
                critere == null ? DepotTaches.CritereTaches.aucun() : critere,
                portee.de(contexte, CONSULTER), pagination);
        Lecture lecture = new Lecture(nommer(contexte, page.elements()), maintenant,
                motifDeReassignation.estExige(contexte.etablissement()),
                page.elements().isEmpty() ? Set.of() : depot.consulteesParmi(contexte,
                        page.elements().stream().map(Tache::identifiant).toList()));
        Map<Integer, DefinitionDeCycleDeVie> parVersion = new java.util.HashMap<>();
        return page.transformer(tache -> versVue(tache, lecture, new Cycle(
                parVersion.computeIfAbsent(tache.position().version(), version -> cycleDe(tache)), contexte)));
    }

    /**
     * Nomme les personnes concernées, en une seule interrogation du registre.
     *
     * <p>Un nom lu par ligne produirait vingt-cinq allers-retours pour afficher une page de file.
     * Le registre filtre sur l'établissement : une tâche d'un autre locataire ne serait de toute
     * façon pas dans la page.
     */
    private Map<IdentifiantUsager, String> nommer(ContexteAutorisation contexte,
                                                  List<Tache> taches) {
        Set<IdentifiantUsager> identifiants = taches.stream()
                .map(Tache::usager)
                .collect(Collectors.toSet());
        if (identifiants.isEmpty()) {
            return Map.of();
        }
        return depotUsagers.parIdentifiants(contexte, identifiants).stream()
                .collect(Collectors.toMap(Usager::identifiant, Usager::nomAffichage,
                        (un, autre) -> un));
    }

    public DepotTaches.CompteursTaches compteurs(ContexteAutorisation contexte) {
        // Mêmes habilitations que la file : montrer une file sans ses compteurs, ou l'inverse,
        // produit un écran dont la moitié est refusée — et l'utilisateur en conclut une panne.
        // L'extraction n'y figure plus (DYN-09) : la porte du transport la lui refusait déjà.
        contexte.exigerPermission("prise-en-charge.taches.compter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        return depot.compteurs(contexte, portee.de(contexte, "prise-en-charge.taches.compter"));
    }

    private Tache charger(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission(GERER,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        Tache tache = depot.tache(contexte, cle(identifiant))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.tache.tache-introuvable",
                        "Tâche introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        contexte.exigerMemeEtablissement(tache.etablissement());
        return tache;
    }

    private static UUID cle(String identifiant) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException identifiantMalForme) {
            throw new RessourceIntrouvable("refus.application.tache.tache-introuvable",
                    "Tâche introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }

    private DefinitionDeCycleDeVie cycleDe(Tache tache) {
        return cycles.version(tache.etablissement(), CycleDeVieDesTaches.OBJET, tache.position().version());
    }

    /** Le cycle d'une tâche et la personne qui la regarde : de quoi dire ce qu'elle peut en faire. */
    private record Cycle(DefinitionDeCycleDeVie definition, ContexteAutorisation contexte) {

        List<VueTransition> offertes(Tache tache) {
            return definition.offertes(tache.position().etat(), permission -> contexte.possedePermission(permission))
                    .stream().map(t -> new VueTransition(t.code(), t.libelle(), t.motifExige(),
                            EtatTache.FAITE.name().equals(definition.etat(t.vers()).nature()))).toList();
        }
    }

    /**
     * Ce qu'une page de la file partage entre ses lignes, lu une fois : les noms, l'instant de
     * lecture et la règle du motif de réassignation, qui ne varie pas d'une tâche à l'autre.
     */
    private record Lecture(Map<IdentifiantUsager, String> noms, Instant maintenant,
                           boolean motifDeReassignationExige, Set<UUID> consultees) {

        /** Une tâche close n'attend plus personne : elle n'est jamais « à voir » (US-632). */
        boolean aVoir(Tache tache) {
            return estOuverte(tache) && !consultees.contains(tache.identifiant());
        }
    }

    private static boolean estOuverte(Tache tache) {
        return tache.etat() == EtatTache.A_FAIRE || tache.etat() == EtatTache.EN_COURS;
    }

    private static VueTache versVue(Tache tache, Lecture lecture, Cycle cycle) {
        return new VueTache(tache.identifiant().toString(), tache.usager().toString(),
                // « Personne suivie » plutôt qu'un identifiant technique : une file ne doit jamais
                // afficher un UUID, même quand le registre n'a rien rendu.
                lecture.noms().getOrDefault(tache.usager(), "Personne suivie"),
                tache.libelle(), tache.echeance(), tache.assigneA().orElse(null),
                tache.equipeAssignee().map(equipe -> equipe.valeur().toString()).orElse(null),
                tache.etat().name(), cycle.definition().etat(tache.position().etat()).libelle(),
                tache.origine().name(), tache.origine().libelle(), tache.estEnRetardA(lecture.maintenant()),
                tache.motifDeCloture().orElse(null), tache.creePar(), tache.creeeA(),
                tache.position().etat(), cycle.offertes(tache), lecture.motifDeReassignationExige(),
                lecture.aVoir(tache));
    }
}
