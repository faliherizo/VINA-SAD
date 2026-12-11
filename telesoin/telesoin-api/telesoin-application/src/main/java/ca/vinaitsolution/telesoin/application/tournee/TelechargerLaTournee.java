package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueDossier;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueArret;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VuePaquet;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueTrajet;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueVisite;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.tournee.DossierDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.DossiersAVisiter;
import ca.vinaitsolution.telesoin.domain.tournee.ItineraireDuJour;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.PreremplissageDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.tournee.TrajetDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisiteDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisitesDeLIntervenant;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le paquet de tournée de l'intervenant connecté (critères 6.4 et 6.8 du Devis, ADR-0050) : ses visites du
 * jour — et des jours suivants que l'établissement a réglés —, et pour chaque usager visité ce que la visite
 * exige de savoir. L'appareil le chiffre et l'efface à l'échéance qu'il porte.
 *
 * <p>Une visite annulée reste à l'horaire, marquée comme telle, mais n'emporte rien de son usager : il n'y a
 * pas de raison de garder sur un téléphone les consignes d'une personne qu'on ne verra pas.
 */
public class TelechargerLaTournee {

    static final String CONSULTER = "terrain.tournee.consulter";

    private final Lectures lectures;
    private final CalendrierDesEtablissements calendrier;
    private final ReglesDeLaTourneeEnVigueur regles;
    private final Function<IdentifiantEtablissement, ReglesDeLaTraceExecutee> trace;

    /** Ce que la tournée lit des autres modules, toujours par un port; l'itinéraire du jour vient des routes. */
    public record Lectures(VisitesDeLIntervenant visites, DossiersAVisiter dossiers, OccurrencesDeTerrain occurrences,
                           ListesDeTerrain listes, ItineraireDuJour itineraire, FormulairesDeTerrain formulaires) {

        /** Sans formulaires. */
        public Lectures(VisitesDeLIntervenant visites, DossiersAVisiter dossiers, OccurrencesDeTerrain occurrences,
                        ListesDeTerrain listes, ItineraireDuJour itineraire) {
            this(visites, dossiers, occurrences, listes, itineraire, FormulairesDeTerrain.AUCUN);
        }
    }

    public TelechargerLaTournee(Lectures lectures, CalendrierDesEtablissements calendrier,
                                Function<IdentifiantEtablissement, ReglesDeLaTournee> regles) {
        this(lectures, calendrier, regles, etablissement -> ReglesDeLaTraceExecutee.eteinte());
    }

    /**
     * @param trace le réglage du tracé de la route exécutée de l'établissement (ADR-0207), que le paquet annonce à
     *              l'appareil
     */
    public TelechargerLaTournee(Lectures lectures, CalendrierDesEtablissements calendrier,
                                Function<IdentifiantEtablissement, ReglesDeLaTournee> regles,
                                Function<IdentifiantEtablissement, ReglesDeLaTraceExecutee> trace) {
        this(lectures, calendrier, ReglesDeLaTourneeEnVigueur.partout(regles), trace);
    }

    /**
     * @param regles les règles du paquet, dont la durée hors ligne lue au port d'attache de l'intervenante (US-613)
     * @param trace  le réglage du tracé de la route exécutée de l'établissement (ADR-0207)
     */
    public TelechargerLaTournee(Lectures lectures, CalendrierDesEtablissements calendrier,
                                ReglesDeLaTourneeEnVigueur regles,
                                Function<IdentifiantEtablissement, ReglesDeLaTraceExecutee> trace) {
        this.lectures = lectures;
        this.calendrier = calendrier;
        this.regles = regles;
        this.trace = trace;
    }

    /** Le paquet d'un appareil qui n'annonce pas de langage d'expressions — toute version antérieure à ADR-0140. */
    @Journalise(ActeJournalise.TELECHARGER_LA_TOURNEE)
    public VuePaquet telecharger(ContexteAutorisation contexte) {
        return composer(contexte, 0);
    }

    /**
     * @param langageDeLAppareil version du langage d'expressions que l'appareil évalue (ADR-0140) : un formulaire qui en
     *                           exige une plus récente est emporté nommé, sans se remplir hors ligne
     */
    @Journalise(ActeJournalise.TELECHARGER_LA_TOURNEE)
    public VuePaquet telecharger(ContexteAutorisation contexte, int langageDeLAppareil) {
        return composer(contexte, langageDeLAppareil);
    }

    private VuePaquet composer(ContexteAutorisation contexte, int langageDeLAppareil) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT);
        ReglesDeLaTournee reglesDuJour = regles.pour(contexte, contexte.identifiantUtilisateur());
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        LocalDate dernierJour = reglesDuJour.dernierJour(aujourdHui);
        Instant maintenant = calendrier.horlogeDe(contexte.etablissement()).instant();

        List<VisiteDeTournee> visites = lectures.visites().visites(contexte, aujourdHui, dernierJour);
        Set<IdentifiantUsager> usagersVisites = visites.stream().filter(visite -> !visite.annulee())
                .flatMap(visite -> visite.usager().stream()).collect(Collectors.toCollection(LinkedHashSet::new));
        Map<IdentifiantUsager, DossierDeTournee> dossiers = usagersVisites.isEmpty() ? Map.of()
                : lectures.dossiers().dossiers(contexte, usagersVisites);

        Map<IdentifiantUsager, List<FormulaireDeTournee>> formulaires = new LinkedHashMap<>();
        dossiers.keySet().forEach(usager -> formulaires.put(usager, lectures.formulaires().applicables(contexte, usager)
                .stream().map(formulaire -> formulaire.pourUnAppareil(langageDeLAppareil)).toList()));
        Map<IdentifiantUsager, List<PreremplissageDeTournee>> preremplissages = new LinkedHashMap<>();
        formulaires.forEach((usager, emportes) -> preremplissages.put(usager,
                preremplissages(contexte, usager, emportes, maintenant)));

        return new VuePaquet(contexte.identifiantUtilisateur(), aujourdHui, dernierJour, maintenant,
                reglesDuJour.expiration(maintenant), calendrier.horlogeDe(contexte.etablissement()).getZone().getId(),
                visites.stream().map(visite -> vue(contexte, visite)).toList(),
                usagersVisites.stream().map(dossiers::get).filter(Objects::nonNull)
                        .map(dossier -> vue(dossier, formulaires.getOrDefault(dossier.usager(), List.of()),
                                preremplissages.getOrDefault(dossier.usager(), List.of()))).toList(),
                lectures.listes().listes(contexte), trajet(contexte, aujourdHui, visites), distincts(formulaires),
                recueil(trace.apply(contexte.etablissement())));
    }

    private static VuesDeLaTournee.VueRecueilDeLaTrace recueil(ReglesDeLaTraceExecutee reglage) {
        return new VuesDeLaTournee.VueRecueilDeLaTrace(reglage.recueillie(), reglage.pasMetres());
    }

    /**
     * Les valeurs du dossier qui préremplissent les seuls formulaires que l'appareil remplira (ADR-0143) : un formulaire
     * nommé sans ses questions n'emporte aucune donnée du dossier.
     */
    private List<PreremplissageDeTournee> preremplissages(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                          List<FormulaireDeTournee> emportes, Instant lueA) {
        List<FormulaireDeTournee> remplissables = emportes.stream().filter(FormulaireDeTournee::remplissable).toList();
        return remplissables.isEmpty() ? List.of()
                : lectures.formulaires().preremplissages(contexte, usager, remplissables, lueA);
    }

    private static List<FormulaireDeTournee> distincts(Map<IdentifiantUsager, List<FormulaireDeTournee>> parUsager) {
        Map<String, FormulaireDeTournee> parCode = new LinkedHashMap<>();
        parUsager.values().stream().flatMap(List::stream)
                .forEach(formulaire -> parCode.putIfAbsent(formulaire.code(), formulaire));
        return List.copyOf(parCode.values());
    }

    /**
     * Le trajet d'aujourd'hui pour la carte (critère 6.4, ADR-0104), réduit aux visites non annulées du jour que le
     * paquet emporte : la carte ne montre rien que la liste ne montre déjà.
     */
    private VueTrajet trajet(ContexteAutorisation contexte, LocalDate aujourdHui, List<VisiteDeTournee> visites) {
        Set<UUID> emportees = visites.stream().filter(visite -> !visite.annulee())
                .filter(visite -> visite.jour().equals(aujourdHui)).map(VisiteDeTournee::occurrence)
                .collect(Collectors.toSet());
        if (emportees.isEmpty()) {
            return null;
        }
        return lectures.itineraire().de(contexte, aujourdHui).flatMap(trajet -> trajet.restreintA(emportees))
                .map(trajet -> vue(aujourdHui, trajet)).orElse(null);
    }

    private static VueTrajet vue(LocalDate jour, TrajetDeTournee trajet) {
        List<VueArret> arrets = new ArrayList<>();
        for (TrajetDeTournee.Arret arret : trajet.arrets()) {
            arrets.add(new VueArret(arret.occurrence().toString(), arrets.size() + 1, arret.lieu().latitude(),
                    arret.lieu().longitude()));
        }
        return new VueTrajet(jour, trajet.depart().latitude(), trajet.depart().longitude(), arrets,
                trajet.trace().orElse(null));
    }

    private VueVisite vue(ContexteAutorisation contexte, VisiteDeTournee visite) {
        int version = visite.annulee() ? 0 : lectures.occurrences().versionDuService(contexte, visite.occurrence());
        return new VueVisite(visite.occurrence().toString(), visite.jour(), visite.horaire().debut(),
                visite.horaire().fin(), visite.prestation().mode(), visite.prestation().service(),
                visite.prestation().lieu(), visite.usager().map(IdentifiantUsager::toString).orElse(null),
                visite.annulee(), version,
                visite.annulee() ? List.of() : lectures.occurrences().mecanismes(contexte, visite.occurrence()));
    }

    private static VueDossier vue(DossierDeTournee dossier, List<FormulaireDeTournee> formulaires,
                                  List<PreremplissageDeTournee> preremplissages) {
        return new VueDossier(dossier.usager().toString(), dossier.nom(), dossier.adresse().orElse(null),
                dossier.consignes(), dossier.plans(), dossier.plansALire(),
                formulaires.stream().map(FormulaireDeTournee::code).toList(), List.copyOf(preremplissages));
    }
}
