package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConsigne;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.CategoriesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.ModificationDeRoute;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Planifier les routes d'une équipe pour un jour (critères 6.1, 6.2, 6.5, 6.6, 6.7; ADR-0062) : les interventions
 * prévues de l'équipe, leurs lieux localisés, les intervenants disponibles ce jour-là — leur quart, leurs compétences
 * encore valides ce jour-là (ADR-0185), leur point de départ —, les verrous du répartiteur; l'optimiseur propose, et
 * la proposition s'ajoute au plan comme une version qui ne se réécrit pas. Ce qui n'a pu être placé est nommé avec sa raison, pour le répartiteur.
 *
 * <p>Seules des coordonnées et des durées quittent la plateforme : ni nom d'usager ni rien du dossier.
 */
public class PlanifierLesRoutes {

    private final AccesALaPlanification acces;
    private final Moteurs moteurs;
    private final Registres registres;
    private final EcritureNotifiee ecriture;

    /**
     * Le géocodeur, le moteur d'itinéraires — sa matrice et ses tracés (ADR-0104) — et l'optimiseur.
     */
    public record Moteurs(Geocodeur geocodeur, MatriceDeDeplacements.Calcul matrices, PlanDeRoutes.Optimiseur optimiseur,
                          TraceDeRoute.Calcul traces) {
    }

    /** Les lieux déjà localisés, les plans et verrous, les ports d'attache. */
    public record Registres(DepotLieux lieux, DepotRoutes routes, DepotPortsDAttache portsDAttache,
                            Composition composition) {

        /** Sans règle de composition : les compétences seules. */
        public Registres(DepotLieux lieux, DepotRoutes routes, DepotPortsDAttache portsDAttache) {
            this(lieux, routes, portsDAttache, Composition.LIBRE);
        }
    }

    /**
     * La profession et la qualité de prestataire externe de chacun, et ce que l'établissement en fait (critère 6.1,
     * ADR-0119).
     */
    public record Composition(CategoriesDesIntervenants categories,
                              Function<ContexteAutorisation, CompositionDesRoutes> regles) {

        public static final Composition LIBRE = new Composition(CategoriesDesIntervenants.AUCUNE,
                contexte -> CompositionDesRoutes.LIBRE);
    }

    public PlanifierLesRoutes(SourcesDeLaPlanification sources, Moteurs moteurs, Registres registres,
                              EcritureNotifiee ecriture) {
        this.acces = new AccesALaPlanification(sources);
        this.moteurs = moteurs;
        this.registres = registres;
        this.ecriture = ecriture;
    }

    /**
     * Une étape d'une route, telle que l'écran la montre, avec les consignes de sécurité en vigueur de l'usager
     * visité (critère 3.5, ADR-0051) : l'intervenant les voit avant de partir.
     */
    public record VueEtape(String occurrence, String lieu, String arrivee, String depart, long trajetMinutes,
                           double distanceKm, double latitude, double longitude, List<VueConsigne> consignes) {
    }

    /**
     * La route d'un intervenant : ses étapes, son départ, ses totaux, et son tracé sur le réseau routier en polyligne
     * encodée (précision 5; ADR-0104) — {@code null} pour une route sans tracé, que la carte relie alors en segments.
     * Un tracé repris après coup (ADR-0144) dit quand il a été reconstitué : {@code traceReconstitueLe}, {@code null}
     * pour un tracé calculé à la planification.
     */
    public record VueRoute(String intervenant, double departLatitude, double departLongitude, List<VueEtape> etapes,
                           double distanceKm, long trajetMinutes, String trace, String traceReconstitueLe) {
    }

    /** Une intervention restée hors des routes, et pourquoi. */
    public record VueNonAffectee(String occurrence, String lieu, String raison, String enClair) {
    }

    /** Une version du plan de routes d'une équipe pour un jour. */
    public record VuePlan(String identifiant, String equipe, String jour, int version, String origine, String par,
                          String le, List<VueRoute> routes, List<VueNonAffectee> nonAffectees, Map<String, String> verrous) {
    }

    @Journalise(ActeJournalise.OPTIMISER_LES_ROUTES)
    public VuePlan optimiser(ContexteAutorisation contexte, UUID equipe, LocalDate jour, String motif) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        Equipe lue = acces.equipe(contexte, equipe, AccesALaPlanification.PLANIFIER);
        Lecture lecture = lire(contexte, lue, jour);
        PlanDeRoutes plan = moteurs.optimiseur().optimiser(lecture.probleme(),
                moteurs.matrices().entre(lecture.probleme().points()));
        List<PlanDeRoutes.NonAffectee> nonAffectees = new ArrayList<>(plan.nonAffectees());
        lecture.introuvables().forEach(occurrence -> nonAffectees.add(new PlanDeRoutes.NonAffectee(occurrence,
                RaisonDeNonAffectation.LIEU_INTROUVABLE)));
        int numero = registres.routes().derniere(contexte, lue.identifiant(), jour).map(VersionDePlan::numero)
                .orElse(0) + 1;
        VersionDePlan.Origine origine = numero == 1 ? VersionDePlan.Origine.OPTIMISATION
                : motif == null || motif.isBlank() ? VersionDePlan.Origine.RELANCE : VersionDePlan.Origine.REAFFECTATION;
        VersionDePlan version = new VersionDePlan(acces.nouvelIdentifiant(), contexte.etablissement(),
                lue.identifiant(), jour, numero, origine, contexte.identifiantUtilisateur(),
                acces.horloge(contexte).instant(), motif, tracer(new PlanDeRoutes(plan.routes(), nonAffectees),
                lecture.probleme()));
        ajouter(contexte, lue, version);
        return vue(version, lecture);
    }

    /**
     * Modifier à la main la route d'un intervenant (critère 6.2, ADR-0073) : l'ordre de ses visites, et celles qu'il
     * y amène d'une autre route ou des non affectées. Les heures se recalculent; la modification ajoute une version.
     */
    @Journalise(ActeJournalise.MODIFIER_UNE_ROUTE)
    public VuePlan modifier(ContexteAutorisation contexte, UUID equipe, LocalDate jour, String intervenant,
                            List<UUID> ordre, String motif) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        Equipe lue = acces.equipe(contexte, equipe, AccesALaPlanification.PLANIFIER);
        VersionDePlan derniere = registres.routes().derniere(contexte, lue.identifiant(), jour)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.planification.aucun-plan-routes-jour-optimisez-abord-routes",
                        "Aucun plan de routes pour ce jour : optimisez d'abord les "
                        + "routes."));
        Lecture lecture = lire(contexte, lue, jour);
        PlanDeRoutes plan = ModificationDeRoute.modifier(derniere.plan(), lecture.probleme(),
                moteurs.matrices().entre(lecture.probleme().points()), intervenant, ordre);
        VersionDePlan version = new VersionDePlan(acces.nouvelIdentifiant(), contexte.etablissement(),
                lue.identifiant(), jour, derniere.numero() + 1, VersionDePlan.Origine.MODIFICATION,
                contexte.identifiantUtilisateur(), acces.horloge(contexte).instant(),
                motif == null || motif.isBlank() ? null : motif.strip(), tracer(plan, lecture.probleme()));
        ajouter(contexte, lue, version);
        return vue(version, lecture);
    }

    /**
     * Ajoute la version au plan et, si elle laisse des interventions hors des routes, le signale aux responsables
     * de l'équipe — ceux de ses membres qui la planifient, et l'auteur de la version — dans la même transaction
     * (critère 6.7, ADR-0095).
     */
    private void ajouter(ContexteAutorisation contexte, Equipe equipe, VersionDePlan version) {
        ecriture.transaction().executer(() -> {
            registres.routes().ajouter(version);
            if (!version.plan().nonAffectees().isEmpty()) {
                ecriture.notifications().emettre(contexte.etablissement(),
                        SujetDeNotification.INTERVENTION_A_PLANIFIER, responsables(contexte, equipe),
                        "plan:" + version.identifiant(), version.le());
            }
            return version;
        });
    }

    private Set<String> responsables(ContexteAutorisation contexte, Equipe equipe) {
        Set<String> responsables = new TreeSet<>(Set.of(contexte.identifiantUtilisateur()));
        equipe.membres().stream().filter(membre -> acces.sources().controles().permissions().detient(contexte,
                membre, AccesALaPlanification.PLANIFIER)).forEach(responsables::add);
        return responsables;
    }

    /** La dernière version du plan; aucune si l'équipe n'a jamais été routée ce jour-là. */
    @Journalise(ActeJournalise.CONSULTER_LES_ROUTES)
    public Optional<VuePlan> plan(ContexteAutorisation contexte, UUID equipe, LocalDate jour) {
        AccesALaPlanification.exigerLaVueDEquipe(contexte);
        Equipe lue = acces.equipe(contexte, equipe, AccesALaPlanification.EQUIPE);
        return registres.routes().derniere(contexte, lue.identifiant(), jour)
                .map(version -> vue(version, lire(contexte, lue, jour)));
    }

    /** Verrouille une intervention chez un intervenant de l'équipe, ou la libère (critère 6.2). */
    @Journalise(ActeJournalise.VERROUILLER_UNE_INTERVENTION)
    public void verrouiller(ContexteAutorisation contexte, UUID equipe, UUID occurrence, String intervenant) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        Equipe lue = acces.equipe(contexte, equipe, AccesALaPlanification.PLANIFIER);
        Optional<String> chez = Optional.ofNullable(intervenant).filter(texte -> !texte.isBlank()).map(String::strip);
        chez.filter(compte -> !lue.membres().contains(compte)).ifPresent(compte -> {
            throw new RegleMetierViolee("refus.application.planification.membre-equipe",
                    "« {{compte}} » n'est pas membre de l'équipe.",
                    ParametreDeRefus.texte("compte", String.valueOf(compte)));
        });
        registres.routes().verrouiller(contexte, occurrence, chez, contexte.identifiantUtilisateur(),
                acces.horloge(contexte).instant());
    }

    /**
     * Le tracé de chaque route qui n'en a pas encore (ADR-0104) : du départ de l'intervenant à son point d'arrivée, par
     * ses visites dans l'ordre. Une route reprise telle quelle d'une version précédente garde le sien. Seules des
     * coordonnées partent vers le moteur.
     */
    private PlanDeRoutes tracer(PlanDeRoutes plan, ProblemeDeRoutes probleme) {
        return new PlanDeRoutes(plan.routes().stream().map(route -> route.trace().isPresent() ? route
                : passages(route, probleme).flatMap(moteurs.traces()::par).map(route::avecTrace).orElse(route))
                .toList(), plan.nonAffectees());
    }

    private static Optional<List<Coordonnees>> passages(PlanDeRoutes.Route route, ProblemeDeRoutes probleme) {
        Optional<ProblemeDeRoutes.Ressource> ressource = probleme.ressources().stream()
                .filter(candidate -> candidate.intervenant().equals(route.intervenant())).findFirst();
        if (ressource.isEmpty()) {
            return Optional.empty();
        }
        Map<UUID, Coordonnees> lieux = probleme.arrets().stream()
                .collect(Collectors.toMap(ProblemeDeRoutes.Arret::occurrence, ProblemeDeRoutes.Arret::lieu));
        List<Coordonnees> passages = new ArrayList<>();
        passages.add(ressource.get().depart());
        route.etapes().forEach(etape -> passages.add(lieux.get(etape.occurrence())));
        passages.add(ressource.get().arrivee());
        return passages.contains(null) ? Optional.empty() : Optional.of(passages);
    }

    private record Lecture(ProblemeDeRoutes probleme, List<UUID> introuvables, Map<UUID, String> lieux,
                           Map<UUID, List<VueConsigne>> consignes) {
    }

    private Lecture lire(ContexteAutorisation contexte, Equipe equipe, LocalDate jour) {
        ZoneId fuseau = acces.fuseau(contexte);
        Intervalle journee = new Intervalle(jour.atStartOfDay(fuseau).toInstant(),
                jour.plusDays(1).atStartOfDay(fuseau).toInstant());
        List<OccurrenceDIntervention> occurrences = acces.sources().interventions().deLEquipe(contexte,
                equipe.identifiant(), journee).stream().filter(OccurrenceDIntervention::estPrevue)
                .filter(occurrence -> occurrence.jour().equals(jour))
                .sorted(Comparator.comparing(occurrence -> occurrence.periode().debut())).toList();
        Map<UUID, InterventionPlanifiee> interventions = acces.sources().interventions().interventions(contexte,
                occurrences.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        Map<UUID, String> verrous = registres.routes().verrous(contexte,
                occurrences.stream().map(OccurrenceDIntervention::identifiant).toList());
        CompositionDesRoutes composition = registres.composition().regles().apply(contexte);
        List<ProblemeDeRoutes.Ressource> ressources = ressources(contexte, equipe, jour, journee, composition);
        Set<String> disponibles = ressources.stream().map(ProblemeDeRoutes.Ressource::intervenant)
                .collect(Collectors.toSet());
        List<ProblemeDeRoutes.Arret> arrets = new ArrayList<>();
        List<UUID> introuvables = new ArrayList<>();
        Map<UUID, String> lieux = new java.util.HashMap<>();
        for (OccurrenceDIntervention occurrence : occurrences) {
            Caracteristiques caracteristiques = interventions.get(occurrence.intervention()).caracteristiques();
            lieux.put(occurrence.identifiant(), caracteristiques.lieu());
            Optional<Coordonnees> lieu = localiser(contexte, caracteristiques.lieu());
            if (lieu.isEmpty()) {
                introuvables.add(occurrence.identifiant());
                continue;
            }
            Instant debut = caracteristiques.fenetre() == null ? journee.debut()
                    : jour.atTime(caracteristiques.fenetre().debut()).atZone(fuseau).toInstant();
            Instant fin = caracteristiques.fenetre() == null ? journee.fin()
                    : jour.atTime(caracteristiques.fenetre().fin()).atZone(fuseau).toInstant();
            arrets.add(new ProblemeDeRoutes.Arret(occurrence.identifiant(), lieu.get(), caracteristiques.duree(),
                    debut, fin, composition.exigencesDe(caracteristiques.competencesRequises(), caracteristiques.service()), priorite(contexte, caracteristiques),
                    Optional.ofNullable(verrous.get(occurrence.identifiant())).filter(disponibles::contains)));
        }
        return new Lecture(new ProblemeDeRoutes(jour, ressources, arrets), introuvables, lieux,
                consignes(contexte, occurrences));
    }

    /** Les consignes en vigueur de l'usager de chaque visite, lues en une fois et avec le droit de l'agenda. */
    private Map<UUID, List<VueConsigne>> consignes(ContexteAutorisation contexte,
                                                   List<OccurrenceDIntervention> occurrences) {
        Set<IdentifiantUsager> usagers = occurrences.stream().flatMap(occurrence -> occurrence.usager().stream())
                .collect(Collectors.toSet());
        Map<IdentifiantUsager, List<ConsigneSignalee>> lues = acces.sources().dossiers().consignes().de(contexte, usagers);
        Map<UUID, List<VueConsigne>> parVisite = new java.util.HashMap<>();
        occurrences.forEach(occurrence -> occurrence.usager().map(lues::get).ifPresent(consignes -> parVisite.put(
                occurrence.identifiant(), consignes.stream()
                        .map(consigne -> new VueConsigne(consigne.categorie(), consigne.texte())).toList())));
        return parVisite;
    }

    /** Les membres de l'équipe disponibles ce jour-là, avec leur quart, leurs compétences et leur point de départ. */
    private List<ProblemeDeRoutes.Ressource> ressources(ContexteAutorisation contexte, Equipe equipe, LocalDate jour,
                                                        Intervalle journee, CompositionDesRoutes composition) {
        Map<String, CompositionDesRoutes.Categorie> categories = registres.composition().categories()
                .deChacun(contexte, equipe.membres());
        Set<String> membres = equipe.membres().stream().filter(membre -> composition.admet(categories.getOrDefault(
                membre, CompositionDesRoutes.Categorie.INCONNUE))).collect(Collectors.toCollection(TreeSet::new));
        Map<String, DisponibiliteEffective> disponibilites = acces.sources().controles().disponibilites()
                .de(contexte, membres, jour, jour);
        Map<String, Set<IdentifiantValeur>> competences = validesLe(contexte, membres, jour);
        List<ProblemeDeRoutes.Ressource> ressources = new ArrayList<>();
        for (String membre : membres) {
            DisponibiliteEffective disponibilite = disponibilites.get(membre);
            if (disponibilite == null || disponibilite.disponibles().isEmpty()) {
                continue;
            }
            Instant debut = disponibilite.disponibles().stream().map(Intervalle::debut).min(Instant::compareTo)
                    .orElse(journee.debut());
            Instant fin = disponibilite.disponibles().stream().map(Intervalle::fin).max(Instant::compareTo)
                    .orElse(journee.fin());
            depart(contexte, equipe, membre).ifPresent(depart -> ressources.add(new ProblemeDeRoutes.Ressource(
                    membre, depart, depart, debut, fin, composition.competencesDe(competences.getOrDefault(membre, Set.of()),
                    categories.getOrDefault(membre, CompositionDesRoutes.Categorie.INCONNUE)))));
        }
        return ressources;
    }

    /**
     * Les compétences que chacun tient encore ce jour-là (US-582, ADR-0185) : la règle de l'assignation, date de
     * validité incluse, jugée au jour des occurrences routées. Une compétence échue ne propose plus l'intervenant; si
     * on l'assigne quand même, le contrôle d'assignation la signale.
     */
    private Map<String, Set<IdentifiantValeur>> validesLe(ContexteAutorisation contexte, Set<String> membres,
                                                          LocalDate jour) {
        return acces.sources().competences().reconnuesDeChacun(contexte, membres).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, siennes -> siennes.getValue().stream()
                        .filter(competence -> competence.estValideLe(jour)).map(CompetenceDIntervenant::competence)
                        .collect(Collectors.toSet())));
    }

    /** Le point de service du port d'attache de l'intervenant, à défaut celui de son équipe, localisé. */
    private Optional<Coordonnees> depart(ContexteAutorisation contexte, Equipe equipe, String intervenant) {
        String code = registres.portsDAttache().de(contexte, intervenant).map(PortDAttache::codeUnite)
                .orElse(equipe.codePointDeService());
        return acces.sources().organisation().pointDeService(contexte, code).map(PointDeService::adresse)
                .filter(adresse -> adresse != null && !adresse.isBlank()).flatMap(adresse -> localiser(contexte, adresse));
    }

    /** Une adresse localisée : le cache d'abord; sinon le géocodeur, dont la réponse est retenue. */
    private Optional<Coordonnees> localiser(ContexteAutorisation contexte, String adresse) {
        if (adresse == null || adresse.isBlank()) {
            return Optional.empty();
        }
        AdresseNormalisee cle = new AdresseNormalisee(adresse);
        Optional<Coordonnees> connue = registres.lieux().lieu(contexte.etablissement(), cle);
        if (connue.isPresent()) {
            return connue;
        }
        Optional<Coordonnees> trouvee = moteurs.geocodeur().geocoder(adresse);
        trouvee.ifPresent(coordonnees -> registres.lieux().retenir(contexte.etablissement(), cle, coordonnees,
                acces.horloge(contexte).instant()));
        return trouvee;
    }

    /** Le rang de la priorité (1 : la plus urgente) devient l'importance que l'optimiseur attend (0 à 100). */
    private int priorite(ContexteAutorisation contexte, Caracteristiques caracteristiques) {
        if (caracteristiques.priorite() == null) {
            return 50;
        }
        int rang = acces.sources().referentiels().referentiel(contexte.etablissement(),
                        ReferentielsDeLaPlanification.PRIORITE).valeur(caracteristiques.priorite())
                .attribut(ReferentielsDeLaPlanification.ATTRIBUT_RANG).map(Integer::parseInt).orElse(50);
        return Math.max(0, Math.min(100, 100 - rang));
    }

    private static VuePlan vue(VersionDePlan version, Lecture lecture) {
        List<VueRoute> routes = version.plan().routes().stream().map(route -> {
            ProblemeDeRoutes.Ressource ressource = lecture.probleme().ressources().stream()
                    .filter(candidate -> candidate.intervenant().equals(route.intervenant())).findFirst().orElse(null);
            List<VueEtape> etapes = route.etapes().stream().map(etape -> {
                Coordonnees lieu = lecture.probleme().arrets().stream()
                        .filter(arret -> arret.occurrence().equals(etape.occurrence())).map(ProblemeDeRoutes.Arret::lieu)
                        .findFirst().orElse(new Coordonnees(0, 0));
                return new VueEtape(etape.occurrence().toString(), lecture.lieux().get(etape.occurrence()),
                        etape.arrivee().toString(), etape.depart().toString(), Math.round(etape.trajetSecondes() / 60.0),
                        etape.distanceMetres() / 1000.0, lieu.latitude(), lieu.longitude(),
                        lecture.consignes().getOrDefault(etape.occurrence(), List.of()));
            }).toList();
            return new VueRoute(route.intervenant(), ressource == null ? 0 : ressource.depart().latitude(),
                    ressource == null ? 0 : ressource.depart().longitude(), etapes, route.distanceTotale() / 1000.0,
                    Math.round(route.trajetTotal() / 60.0), route.trace().map(TraceDeRoute::polyligne).orElse(null),
                    route.trace().flatMap(TraceDeRoute::reconstitution).map(Instant::toString).orElse(null));
        }).toList();
        List<VueNonAffectee> nonAffectees = version.plan().nonAffectees().stream().map(laissee -> new VueNonAffectee(
                laissee.occurrence().toString(), lecture.lieux().get(laissee.occurrence()), laissee.raison().name(),
                laissee.raison().enClair())).toList();
        Map<String, String> verrous = lecture.probleme().arrets().stream().filter(arret -> arret.verrou().isPresent())
                .collect(Collectors.toMap(arret -> arret.occurrence().toString(), arret -> arret.verrou().orElseThrow()));
        return new VuePlan(version.identifiant().toString(), version.equipe().valeur().toString(),
                version.jour().toString(), version.numero(), version.origine().enClair(), version.par(),
                version.le().toString(), routes, nonAffectees, verrous);
    }
}
