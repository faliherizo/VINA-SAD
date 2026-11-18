package ca.vinaitsolution.telesoin.application.tache;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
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
import ca.vinaitsolution.telesoin.domain.tache.HistoriqueDeTache;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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

    private static final String CONSULTER = "telesurveillance.taches.consulter";

    private final DepotTaches depot;
    private final DepotEpisodesSuivi depotEpisodes;
    private final PorteeDesEquipes portee;
    private final DepotUsagers depotUsagers;
    private final CyclesDeVie cycles;
    private final Clock horloge;

    public GererLesTaches(DepotTaches depot, DepotEpisodesSuivi depotEpisodes,
                          DepotOrganisation depotOrganisation, DepotUsagers depotUsagers,
                          CyclesDeVie cycles, Clock horloge) {
        this.cycles = cycles;
        this.depot = depot;
        this.depotEpisodes = depotEpisodes;
        this.portee = new PorteeDesEquipes(depotOrganisation);
        this.depotUsagers = depotUsagers;
        this.horloge = horloge;
    }

    /** Une transition que la personne peut emprunter depuis l'état courant (DYN-08). */
    public record VueTransition(String code, String libelle, boolean motifExige) {
    }

    /** Transition demandée, et son motif quand elle en exige un. */
    public record Passage(String transition, String motif) {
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
                           String etatDuCycle, List<VueTransition> transitions) {
    }

    /**
     * Un pas de l'historique d'une tâche, nommé dans les termes de la version du cycle qu'elle suit.
     * La ligne d'ouverture n'a ni état de départ ni transition.
     */
    public record VueEtapeDeTache(String de, String libelleDe, String vers, String libelleVers,
                                  String transition, String libelleTransition, int versionDuCycle,
                                  String auteur, Instant survenueA, String motif) {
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
        contexte.exigerPermission("telesurveillance.taches.gerer",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);

        if (commande.faitDeclencheur() != null) {
            var dejaOuverte = depot.ouverteFor(contexte, commande.faitDeclencheur());
            if (dejaOuverte.isPresent()) {
                return dejaOuverte.get().identifiant().toString();
            }
        }

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, commande.usager())
                .orElseThrow(() -> new RegleMetierViolee(
                        "Cet usager n'a aucun suivi ouvert : la tâche n'aurait pas de porteur."));

        IdentifiantEquipe equipe = episode.equipeResponsable().orElse(null);
        String assigne = commande.assigneA();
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
        return tache.identifiant().toString();
    }

    /**
     * Fait avancer une tâche selon le cycle de vie qu'elle a retenu (DYN-08).
     *
     * <p>La permission vient de la transition configurée par l'établissement, non d'un rôle codé :
     * c'est ce qui permet de réserver « Valider » au médecin sans livraison.
     */
    @Journalise(ActeJournalise.FAIRE_AVANCER_UNE_TACHE)
    public void transiter(ContexteAutorisation contexte, String identifiant, Passage passage) {
        Tache tache = charger(contexte, identifiant);
        DefinitionDeCycleDeVie cycle = cycleDe(tache);
        TransitionDuCycle transition = cycle.transition(passage.transition(), tache.position().etat());
        if (!contexte.possedePermission(transition.permission())) {
            throw new AccesRefuse("Permission requise absente : " + transition.permission());
        }
        tache.transiter(cycle, new Tache.Passage(passage.transition(), passage.motif(),
                contexte.identifiantUtilisateur(), horloge.instant()));
        depot.enregistrer(tache);
    }

    /**
     * L'historique conservé d'une tâche, dans l'ordre (DYN-08).
     *
     * <p>Mêmes habilitations et même portée que la file : une adresse saisie à la main ne doit pas
     * ouvrir l'historique d'une tâche que la file a cachée.
     */
    public VueHistorique historique(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        Tache tache = depot.tache(contexte, cle(identifiant))
                .orElseThrow(() -> new RessourceIntrouvable("Tâche introuvable : " + identifiant));
        portee.exiger(contexte, CONSULTER, tache.equipeAssignee());
        DefinitionDeCycleDeVie cycle = cycleDe(tache);
        HistoriqueDeTache historique = depot.historique(contexte, tache.identifiant());
        return new VueHistorique(historique.transitions().stream().map(pas -> versVue(pas, cycle)).toList(),
                historique.estComplet(tache.position()));
    }

    private static VueEtapeDeTache versVue(TransitionDeTache pas, DefinitionDeCycleDeVie cycle) {
        return new VueEtapeDeTache(pas.de(), pas.estOrigine() ? null : cycle.etat(pas.de()).libelle(),
                pas.vers(), cycle.etat(pas.vers()).libelle(), pas.transition(),
                pas.estOrigine() ? null : cycle.transition(pas.transition(), pas.de()).libelle(),
                pas.versionDuCycle(), pas.auteur(), pas.survenueA(), pas.motif());
    }

    public void reassigner(ContexteAutorisation contexte, String identifiant, String intervenant) {
        Tache tache = charger(contexte, identifiant);
        tache.assigner(intervenant, tache.equipeAssignee().orElse(null));
        depot.enregistrer(tache);
    }

    public Page<VueTache> file(ContexteAutorisation contexte, DepotTaches.CritereTaches critere,
                               Pagination pagination) {
        contexte.exigerPermission(CONSULTER,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PARC);
        Instant maintenant = horloge.instant();
        Page<Tache> page = depot.file(contexte,
                critere == null ? DepotTaches.CritereTaches.aucun() : critere,
                portee.de(contexte, CONSULTER), pagination);
        Map<IdentifiantUsager, String> noms = nommer(contexte, page.elements());
        Map<Integer, DefinitionDeCycleDeVie> parVersion = new java.util.HashMap<>();
        return page.transformer(tache -> versVue(tache, noms, maintenant, new Cycle(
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
        contexte.exigerPermission("telesurveillance.taches.compter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        return depot.compteurs(contexte, portee.de(contexte, "telesurveillance.taches.compter"));
    }

    private Tache charger(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission("telesurveillance.taches.gerer",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
        Tache tache = depot.tache(contexte, cle(identifiant))
                .orElseThrow(() -> new RessourceIntrouvable("Tâche introuvable : " + identifiant));
        contexte.exigerMemeEtablissement(tache.etablissement());
        return tache;
    }

    private static UUID cle(String identifiant) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException identifiantMalForme) {
            throw new RessourceIntrouvable("Tâche introuvable : " + identifiant);
        }
    }

    private DefinitionDeCycleDeVie cycleDe(Tache tache) {
        return cycles.version(tache.etablissement(), CycleDeVieDesTaches.OBJET, tache.position().version());
    }

    /** Le cycle d'une tâche et la personne qui la regarde : de quoi dire ce qu'elle peut en faire. */
    private record Cycle(DefinitionDeCycleDeVie definition, ContexteAutorisation contexte) {

        List<VueTransition> offertes(Tache tache) {
            return definition.offertes(tache.position().etat(), permission -> contexte.possedePermission(permission))
                    .stream().map(t -> new VueTransition(t.code(), t.libelle(), t.motifExige())).toList();
        }
    }

    private static VueTache versVue(Tache tache, Map<IdentifiantUsager, String> noms,
                                    Instant maintenant, Cycle cycle) {
        return new VueTache(tache.identifiant().toString(), tache.usager().toString(),
                // « Personne suivie » plutôt qu'un identifiant technique : une file ne doit jamais
                // afficher un UUID, même quand le registre n'a rien rendu.
                noms.getOrDefault(tache.usager(), "Personne suivie"),
                tache.libelle(), tache.echeance(), tache.assigneA().orElse(null),
                tache.equipeAssignee().map(equipe -> equipe.valeur().toString()).orElse(null),
                tache.etat().name(), cycle.definition().etat(tache.position().etat()).libelle(),
                tache.origine().name(), tache.origine().libelle(), tache.estEnRetardA(maintenant),
                tache.motifDeCloture().orElse(null), tache.creePar(), tache.creeeA(),
                tache.position().etat(), cycle.offertes(tache));
    }
}
