package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueChoix;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencesPrevues;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.tournee.DossierDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.DossiersAVisiter;
import ca.vinaitsolution.telesoin.domain.tournee.ItineraireDuJour;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.PlanDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.TrajetDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisiteDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisitesDeLIntervenant;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les ports de lecture de la tournée (ADR-0050), implantés sur les ports et les cas d'utilisation des
 * modules qui tiennent la donnée : l'agenda de la planification, le registre et la fiche des usagers, leurs
 * consignes de sécurité, les plans d'intervention, les services rendus et les routes planifiées. La tournée ne lit aucune de leurs
 * tables, et ne recopie que ce qu'une visite exige.
 */
final class AdaptateursDeLaTournee {

    private static final String ANNULEE = "ANNULEE";

    private AdaptateursDeLaTournee() {
    }

    /** L'horaire, jour par jour, lu sur « Mon agenda » : mêmes droits, même portée, même trace. */
    static VisitesDeLIntervenant visites(ConsulterLAgenda agenda) {
        return (contexte, du, au) -> {
            List<VisiteDeTournee> visites = new ArrayList<>();
            for (LocalDate jour = du; !jour.isAfter(au); jour = jour.plusDays(1)) {
                agenda.monAgenda(contexte, ConsulterLAgenda.Etendue.JOUR, jour).jours().stream()
                        .flatMap(journee -> journee.occurrences().stream())
                        .map(AdaptateursDeLaTournee::visite).forEach(visites::add);
            }
            return visites;
        };
    }

    static VisiteDeTournee visite(VueOccurrence occurrence) {
        return new VisiteDeTournee(UUID.fromString(occurrence.identifiant()), LocalDate.parse(occurrence.jour()),
                new VisiteDeTournee.Horaire(occurrence.debut(), occurrence.fin()),
                new VisiteDeTournee.Prestation(libelle(occurrence.mode()), libelle(occurrence.service()),
                        occurrence.lieu()),
                Optional.ofNullable(occurrence.usager()).map(usager -> IdentifiantUsager.de(usager.identifiant())),
                ANNULEE.equals(occurrence.statut()));
    }

    private static String libelle(VueChoix choix) {
        return choix == null ? null : choix.libelle();
    }

    /** Ce qu'il faut lire des usagers visités. */
    record Registres(DepotUsagers usagers, DepotFichesUsager fiches, DepotConsignesDeSecurite consignes,
                     DepotPlansDIntervention plans) {
    }

    /** Nom, lieu de prestation, consignes en vigueur et plans en vigueur, en quatre lectures groupées. */
    static DossiersAVisiter dossiers(Registres registres, ConsulterLesReferentiels referentiels,
                                     CalendrierDesEtablissements calendrier) {
        return (contexte, usagers) -> {
            LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
            Map<IdentifiantUsager, Optional<String>> adresses = registres.fiches().deCes(contexte, usagers).stream()
                    .collect(Collectors.toMap(FicheUsager::usager, AdaptateursDeLaTournee::lieuDePrestation));
            Function<IdentifiantValeur, ValeurDeReferentiel> categories = referentiels.resolveur(
                    contexte.etablissement(), ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE);
            Map<IdentifiantUsager, List<String>> consignes = registres.consignes()
                    .enVigueurPour(contexte, usagers, aujourdHui).stream()
                    .collect(Collectors.groupingBy(ConsigneDeSecurite::usager, Collectors.mapping(
                            consigne -> categories.apply(consigne.categorie()).libelles().francais() + " : "
                                    + consigne.texte(), Collectors.toList())));
            Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(contexte.etablissement(),
                    TypeDePlan.REFERENTIEL);
            Map<IdentifiantUsager, DossierDeTournee> dossiers = new LinkedHashMap<>();
            for (Usager usager : registres.usagers().parIdentifiants(contexte, usagers)) {
                IdentifiantUsager identifiant = usager.identifiant();
                List<PlanDIntervention> enVigueur = registres.plans().deLUsager(contexte.etablissement(), identifiant);
                dossiers.put(identifiant, new DossierDeTournee(identifiant, usager.nomAffichage(),
                        adresses.getOrDefault(identifiant, Optional.empty()),
                        consignes.getOrDefault(identifiant, List.of()),
                        plans(enVigueur, aujourdHui), plansALire(enVigueur, aujourdHui, types)));
            }
            return dossiers;
        };
    }

    /** L'adresse marquée lieu de prestation, à défaut la première : celle où l'on se rend. */
    static Optional<String> lieuDePrestation(FicheUsager fiche) {
        List<AdresseDeLUsager> adresses = fiche.contenu().adresses();
        return adresses.stream().filter(AdresseDeLUsager::lieuDePrestation).findFirst()
                .or(() -> adresses.stream().findFirst()).map(AdaptateursDeLaTournee::enClair);
    }

    private static String enClair(AdresseDeLUsager adresse) {
        StringJoiner ligne = new StringJoiner(", ");
        ligne.add(adresse.adresseCivique());
        adresse.complement().ifPresent(ligne::add);
        ligne.add(adresse.municipalite());
        adresse.codePostal().ifPresent(ligne::add);
        return ligne + adresse.indications().map(texte -> " — accès : " + texte).orElse("");
    }

    /** Pour chaque plan en vigueur aujourd'hui : son titre, puis ses objectifs actifs et leurs moyens. */
    static List<String> plans(List<PlanDIntervention> plans, LocalDate aujourdHui) {
        return plans.stream().sorted(Comparator.comparing(plan -> plan.entete().designation().titre()))
                .flatMap(plan -> plan.enVigueurAu(aujourdHui).stream().map(version -> plan.entete().designation()
                        .titre() + " — " + version.elements().stream()
                        .filter(element -> element.etat() == EtatDeLElement.ACTIF)
                        .map(AdaptateursDeLaTournee::objectif).collect(Collectors.joining(" ; "))))
                .toList();
    }

    /** Les mêmes plans, élément actif par élément actif, pour la lecture sur l'appareil (critère 4.2). */
    static List<PlanDeTournee> plansALire(List<PlanDIntervention> plans, LocalDate aujourdHui,
                                          Function<IdentifiantValeur, ValeurDeReferentiel> types) {
        return plans.stream().sorted(Comparator.comparing(plan -> plan.entete().designation().titre()))
                .flatMap(plan -> plan.enVigueurAu(aujourdHui).stream().map(version -> new PlanDeTournee(
                        types.apply(plan.entete().designation().type()).libelles().francais(),
                        plan.entete().designation().titre(), version.numero(), version.enVigueurLe(),
                        version.elements().stream().filter(element -> element.etat() == EtatDeLElement.ACTIF)
                                .map(AdaptateursDeLaTournee::element).toList())))
                .toList();
    }

    private static PlanDeTournee.Element element(ElementDuPlan element) {
        return new PlanDeTournee.Element(element.intention().problematique(), element.intention().objectif(),
                element.intention().moyens(), element.suivi().echeance().orElse(null),
                element.suivi().resultats().attendu().orElse(null));
    }

    private static String objectif(ElementDuPlan element) {
        return element.intention().objectif() + " (" + element.intention().moyens() + ")";
    }

    /**
     * Statuts et motifs actifs des services rendus, types de note que la personne peut consigner, et — critère 7.1
     * (US-620) — services offerts et tâches réalisées actifs, les mêmes que propose l'écran web, et — addenda 3, Q19
     * (US-623) — les modes de réalisation actifs.
     */
    static ListesDeTerrain listes(ConsulterLesReferentiels referentiels, DocumenterUneIntervention documenter) {
        return contexte -> new ListesDeSaisie(
                actives(referentiels, contexte, ReferentielsDesServicesRendus.STATUT).stream()
                        .map(valeur -> new ListesDeSaisie.Choix(valeur.id().valeur().toString(),
                                valeur.libelles().francais(),
                                valeur.attribut(ReferentielsDesServicesRendus.ATTRIBUT_NATURE).orElse(null), false))
                        .toList(),
                actives(referentiels, contexte, ReferentielsDesServicesRendus.MOTIF).stream()
                        .map(valeur -> new ListesDeSaisie.Choix(valeur.id().valeur().toString(),
                                valeur.libelles().francais(), null,
                                valeur.attributVrai(ReferentielsDesServicesRendus.ATTRIBUT_PRECISION_EXIGEE)))
                        .toList(),
                documenter.typesPermis(contexte).stream()
                        .map(type -> new ListesDeSaisie.Choix(type.identifiant(), type.libelle(), null, false))
                        .toList(),
                simples(referentiels, contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT),
                simples(referentiels, contexte, ReferentielsDesServicesRendus.TACHE),
                simples(referentiels, contexte, ReferentielsDesServicesRendus.MODE_DE_REALISATION));
    }

    private static List<ListesDeSaisie.Choix> simples(ConsulterLesReferentiels referentiels,
                                                      ContexteAutorisation contexte, String type) {
        return actives(referentiels, contexte, type).stream()
                .map(valeur -> new ListesDeSaisie.Choix(valeur.id().valeur().toString(), valeur.libelles().francais(),
                        null, false))
                .toList();
    }

    private static List<ValeurDeReferentiel> actives(ConsulterLesReferentiels referentiels,
                                                     ContexteAutorisation contexte, String type) {
        return referentiels.referentiel(contexte.etablissement(), type).proposees(Optional.empty());
    }

    /**
     * La route planifiée du jour de la personne connectée (critère 6.4, ADR-0104), lue par le port des routes : son
     * départ, ses visites dans l'ordre avec leur position, et son tracé. Une route sans tracé n'a pas de carte — les
     * positions des visites ne sont connues que par les points de passage du tracé.
     */
    static ItineraireDuJour itineraire(DepotRoutes routes) {
        return (contexte, jour) -> routes.routeDe(contexte, contexte.identifiantUtilisateur(), jour)
                .filter(route -> !route.etapes().isEmpty())
                .flatMap(route -> route.trace().filter(trace -> trace.passages().size() == route.etapes().size() + 2)
                        .map(trace -> trajet(route, trace)));
    }

    private static TrajetDeTournee trajet(PlanDeRoutes.Route route, TraceDeRoute trace) {
        List<TrajetDeTournee.Arret> arrets = new ArrayList<>();
        for (int rang = 0; rang < route.etapes().size(); rang++) {
            arrets.add(new TrajetDeTournee.Arret(route.etapes().get(rang).occurrence(),
                    position(trace.passages().get(rang + 1))));
        }
        return new TrajetDeTournee(position(trace.passages().getFirst()), arrets, Optional.of(trace.polyligne()));
    }

    private static TrajetDeTournee.Position position(Coordonnees point) {
        return new TrajetDeTournee.Position(point.latitude(), point.longitude());
    }

    /**
     * L'usager et la version du service d'une occurrence où la personne est assignée. Une occurrence d'un autre,
     * ou d'un autre établissement, est introuvable : la tournée ne rejoue que ce qui est la sienne.
     */
    static OccurrencesDeTerrain occurrences(OccurrencesPrevues prevues, DepotServicesRendus services,
                                            ConfirmerLesServicesRendus confirmer) {
        return new OccurrencesDeTerrain() {
            @Override
            public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
                return assignee(prevues, contexte, occurrence).usager();
            }

            @Override
            public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
                return services.deLOccurrence(contexte, occurrence).map(service -> service.versions().size())
                        .orElse(0);
            }

            @Override
            public List<String> mecanismes(ContexteAutorisation contexte, UUID occurrence) {
                return confirmer.mecanismesOfferts(contexte, assignee(prevues, contexte, occurrence));
            }
        };
    }

    static OccurrencePrevue assignee(OccurrencesPrevues prevues, ContexteAutorisation contexte, UUID occurrence) {
        return prevues.occurrence(contexte, occurrence)
                .filter(prevue -> prevue.etablissement().equals(contexte.etablissement()))
                .filter(prevue -> prevue.intervenants().contains(contexte.identifiantUtilisateur()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.demarrage.demarrage.aucune-visite-numero-votre-tournee",
                        "Aucune visite de ce numéro dans votre tournée."));
    }
}
