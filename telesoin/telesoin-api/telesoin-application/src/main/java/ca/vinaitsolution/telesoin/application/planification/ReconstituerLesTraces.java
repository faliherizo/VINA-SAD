package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Compte;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Declencheur;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace.Issue;
import ca.vinaitsolution.telesoin.domain.route.RouteSansTrace;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reprendre les tracés manquants (critère 6.3, ADR-0144) : les routes des plans antérieurs au tracé (ADR-0104) — ou
 * que le moteur d'itinéraires n'a pu tracer à la planification — reçoivent après coup le chemin qu'elles suivent sur
 * le réseau routier, par lots bornés. Seule la géométrie s'ajoute, à côté de la version du plan : la séquence, les
 * heures et les trajets planifiés ne changent pas.
 *
 * <p>Chaque route reprise est consignée aussitôt, quelle qu'en soit l'issue : la reprise est idempotente — une route
 * consignée ne se reprend plus — et un passage interrompu reprend au suivant là où il s'est arrêté. Un moteur qui cesse
 * de répondre arrête le passage sans rien consigner de la route en cours. Sans service d'itinéraires configuré, la
 * reprise ne fait rien et le dit. Chaque passage est journalisé avec son bilan.
 *
 * <p>Points de passage : le point de service du port d'attache de l'intervenant (à défaut celui de son équipe), les
 * lieux de ses visites dans l'ordre planifié, puis le retour — les lieux déjà localisés seulement, sans nouvel appel au
 * géocodeur. Seules des coordonnées partent vers le moteur.
 */
public class ReconstituerLesTraces {

    /** Lancer une reprise : permission propre, qu'aucun rôle de départ ne contient (refus par défaut). */
    public static final String PERMISSION = "planification.traces.reconstituer";
    static final String ORDONNANCEUR = "ordonnanceur";

    private final AccesALaPlanification acces;
    private final Registres registres;
    private final ServiceDItineraires itineraires;
    private final TailleDeLot lot;

    /** Les tracés consignés et leur journal, les lieux localisés, les ports d'attache, les établissements. */
    public record Registres(DepotTracesReconstituees traces, DepotLieux lieux, DepotPortsDAttache portsDAttache,
                            DepotEtablissements etablissements) {
    }

    /** Le service d'itinéraires configuré pour l'environnement, ou aucun. */
    public record ServiceDItineraires(Optional<TraceDeRoute.Calcul> calcul) {

        public static ServiceDItineraires absent() {
            return new ServiceDItineraires(Optional.empty());
        }

        public static ServiceDItineraires de(TraceDeRoute.Calcul calcul) {
            return new ServiceDItineraires(Optional.of(calcul));
        }
    }

    /** Le bilan d'un passage, tel que l'écran le montre. */
    public record VueBilan(String identifiant, String declencheur, String statut, String debut, String fin,
                           int reconstituees, int sansChemin, int lieuxInconnus) {
    }

    public ReconstituerLesTraces(SourcesDeLaPlanification sources, Registres registres,
                                 ServiceDItineraires itineraires, TailleDeLot lot) {
        this.acces = new AccesALaPlanification(sources);
        this.registres = registres;
        this.itineraires = itineraires;
        this.lot = lot;
    }

    /** Un passage dans l'établissement de la personne, qui détient la permission de reprise. */
    @Journalise(ActeJournalise.RECONSTITUER_LES_TRACES)
    public VueBilan reconstituer(ContexteAutorisation contexte) {
        contexte.exigerPermission(PERMISSION);
        return vue(reprendre(contexte, Declencheur.EXPLOITATION, contexte.identifiantUtilisateur()));
    }

    /** Un passage dans chaque établissement actif; rend le nombre de tracés reconstitués, pour le journal technique. */
    public int pourLOrdonnanceur() {
        int reconstitues = 0;
        for (Etablissement etablissement : registres.etablissements().tous()) {
            if (etablissement.actif()) {
                reconstitues += reprendre(ContexteAutorisation.systeme(etablissement.identifiant()),
                        Declencheur.ORDONNANCEUR, ORDONNANCEUR).compte().reconstituees();
            }
        }
        return reconstitues;
    }

    private BilanDeReprise reprendre(ContexteAutorisation contexte, Declencheur declencheur, String par) {
        BilanDeReprise.Passage passage = new BilanDeReprise.Passage(acces.nouvelIdentifiant(),
                contexte.etablissement(), declencheur, par, maintenant(contexte));
        BilanDeReprise bilan = itineraires.calcul().map(calcul -> lot(contexte, passage, calcul))
                .orElseGet(() -> BilanDeReprise.sansMoteur(passage));
        registres.traces().journaliser(bilan);
        return bilan;
    }

    private BilanDeReprise lot(ContexteAutorisation contexte, BilanDeReprise.Passage passage,
                               TraceDeRoute.Calcul calcul) {
        Compte compte = Compte.AUCUNE;
        boolean moteurEnDefaut = false;
        for (RouteSansTrace route : registres.traces().sansTrace(contexte, lot)) {
            try {
                ReconstitutionDeTrace faite = reconstituer(contexte, route, calcul);
                compte = registres.traces().consigner(contexte, faite) ? compte.plus(faite.issue()) : compte;
            } catch (IllegalStateException moteur) {
                // Le moteur ne répond plus : rien n'est consigné pour cette route, le passage suivant la reprendra.
                moteurEnDefaut = true;
                break;
            }
        }
        return BilanDeReprise.conclure(passage, maintenant(contexte), compte, lot, moteurEnDefaut);
    }

    private ReconstitutionDeTrace reconstituer(ContexteAutorisation contexte, RouteSansTrace route,
                                               TraceDeRoute.Calcul calcul) {
        Optional<List<Coordonnees>> passages = passages(contexte, route);
        if (passages.isEmpty()) {
            return ReconstitutionDeTrace.sansTrace(route, Issue.LIEUX_INCONNUS, maintenant(contexte));
        }
        Optional<TraceDeRoute> trace = calcul.par(passages.get());
        Instant le = maintenant(contexte);
        return trace.map(calcule -> ReconstitutionDeTrace.reconstituee(route, calcule, le))
                .orElseGet(() -> ReconstitutionDeTrace.sansTrace(route, Issue.SANS_CHEMIN, le));
    }

    /** Départ, visites dans l'ordre planifié, retour au départ; aucun si un seul lieu n'est pas localisé. */
    private Optional<List<Coordonnees>> passages(ContexteAutorisation contexte, RouteSansTrace route) {
        Optional<Coordonnees> depart = depart(contexte, route);
        if (depart.isEmpty()) {
            return Optional.empty();
        }
        Map<UUID, Coordonnees> lieux = lieuxDesVisites(contexte, route);
        List<Coordonnees> passages = new ArrayList<>();
        passages.add(depart.get());
        route.visites().forEach(visite -> passages.add(lieux.get(visite)));
        passages.add(depart.get());
        return passages.contains(null) ? Optional.empty() : Optional.of(passages);
    }

    private Optional<Coordonnees> depart(ContexteAutorisation contexte, RouteSansTrace route) {
        Optional<Equipe> equipe = acces.sources().organisation().equipe(contexte, route.equipe());
        if (equipe.isEmpty()) {
            return Optional.empty();
        }
        String code = registres.portsDAttache().de(contexte, route.intervenant()).map(PortDAttache::codeUnite)
                .orElse(equipe.get().codePointDeService());
        return acces.sources().organisation().pointDeService(contexte, code).map(PointDeService::adresse)
                .flatMap(adresse -> localise(contexte, adresse));
    }

    /** Le lieu localisé de chaque visite de la route, toutes occurrences du jour comprises (réalisées, annulées). */
    private Map<UUID, Coordonnees> lieuxDesVisites(ContexteAutorisation contexte, RouteSansTrace route) {
        ZoneId fuseau = acces.fuseau(contexte);
        Intervalle journee = new Intervalle(route.jour().atStartOfDay(fuseau).toInstant(),
                route.jour().plusDays(1).atStartOfDay(fuseau).toInstant());
        Set<UUID> visites = Set.copyOf(route.visites());
        List<OccurrenceDIntervention> occurrences = acces.sources().interventions()
                .deLEquipe(contexte, route.equipe(), journee).stream()
                .filter(occurrence -> visites.contains(occurrence.identifiant())).toList();
        Map<UUID, InterventionPlanifiee> interventions = acces.sources().interventions().interventions(
                contexte, occurrences.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        Map<UUID, Coordonnees> lieux = new HashMap<>();
        for (OccurrenceDIntervention occurrence : occurrences) {
            Optional.ofNullable(interventions.get(occurrence.intervention()))
                    .map(intervention -> intervention.caracteristiques().lieu())
                    .flatMap(adresse -> localise(contexte, adresse))
                    .ifPresent(lieu -> lieux.put(occurrence.identifiant(), lieu));
        }
        return lieux;
    }

    /** Une adresse déjà localisée à la planification; aucune autrement, sans appeler le géocodeur. */
    private Optional<Coordonnees> localise(ContexteAutorisation contexte, String adresse) {
        if (adresse == null || adresse.isBlank()) {
            return Optional.empty();
        }
        return registres.lieux().lieu(contexte.etablissement(), new AdresseNormalisee(adresse));
    }

    private Instant maintenant(ContexteAutorisation contexte) {
        return acces.horloge(contexte).instant();
    }

    private static VueBilan vue(BilanDeReprise bilan) {
        return new VueBilan(bilan.identifiant().toString(), bilan.declencheur().name(), bilan.statut().name(),
                bilan.debut().toString(), bilan.fin().toString(), bilan.compte().reconstituees(),
                bilan.compte().sansChemin(), bilan.compte().lieuxInconnus());
    }
}
