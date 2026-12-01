package ca.vinaitsolution.telesoin.application.charge;

import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeTravail;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueHeures;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueLigneDeTravail;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueModeDeTravail;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueValeur;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.charge.ActiviteDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.ChargeDeTravail;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * La charge de travail d'une équipe et de chacun de ses intervenants sur une période (critère 5.9 du Devis,
 * ADR-0045) : planifié (occurrences, ADR-0040) contre réalisé (services rendus, ADR-0043), en minutes, par
 * intervenant et par mode d'intervention, filtrable par territoire de résidence de l'usager et par mode.
 */
public class ConsulterLaChargeDeTravail {

    static final int JOURS_MAXIMUM = 92;

    private final AccesAuxCharges acces;

    public ConsulterLaChargeDeTravail(SourcesDesCharges sources) {
        this.acces = new AccesAuxCharges(sources);
    }

    /**
     * Ce que l'on veut voir.
     *
     * @param equipe     l'équipe; par défaut, la première de sa portée
     * @param du         premier jour compris; par défaut, le premier du mois en cours
     * @param au         dernier jour compris; par défaut, le dernier du mois en cours
     * @param territoire seulement les activités auprès d'usagers résidant dans ce territoire
     * @param mode       seulement les activités de ce mode d'intervention
     */
    public record Filtres(UUID equipe, LocalDate du, LocalDate au, String territoire, UUID mode) {
    }

    @Journalise(ActeJournalise.CONSULTER_LA_CHARGE_DE_TRAVAIL)
    public VueChargeDeTravail consulter(ContexteAutorisation contexte, Filtres filtres) {
        AccesAuxCharges.exigerLeTravail(contexte);
        LocalDate aujourdHui = LocalDate.now(acces.horloge(contexte));
        LocalDate du = filtres.du() == null ? aujourdHui.withDayOfMonth(1) : filtres.du();
        LocalDate au = filtres.au() == null ? aujourdHui.with(TemporalAdjusters.lastDayOfMonth()) : filtres.au();
        exigerUnePeriodeValide(du, au);
        List<Equipe> couvertes = acces.equipesCouvertes(contexte, AccesAuxCharges.TRAVAIL);
        Optional<Equipe> equipe = choisir(couvertes, filtres.equipe());
        Referentiel modes = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLaPlanification.MODE);
        ChargeDeTravail charge = equipe.map(choisie -> calculer(contexte, choisie, new Periode(du, au), filtres,
                        directs(modes))).orElseGet(() -> ChargeDeTravail.calculer(List.of(), null, Set.of(), Set.of()));
        return new VueChargeDeTravail(du, au, equipe.map(choisie -> choisie.identifiant().valeur().toString())
                .orElse(null), filtres.territoire(), filtres.mode() == null ? null : filtres.mode().toString(),
                couvertes.stream().map(une -> new VueValeur(une.identifiant().valeur().toString(), une.libelle()))
                        .toList(), territoires(contexte), modes.proposees(Optional.empty()).stream()
                        .map(valeur -> new VueValeur(valeur.id().valeur().toString(), valeur.libelles().francais()))
                        .toList(), VueHeures.de(charge.equipe()), VueHeures.de(charge.nonAssignees()),
                lignes(charge, equipe), parMode(charge, modes));
    }

    private static void exigerUnePeriodeValide(LocalDate du, LocalDate au) {
        if (du.isAfter(au) || ChronoUnit.DAYS.between(du, au) >= JOURS_MAXIMUM) {
            throw new RegleMetierViolee("refus.application.charge.periode-va-premier-dernier-jour-jours-plus",
                    "La période va du premier au dernier jour, {{joursMaximum}} jours au plus.",
                    ParametreDeRefus.texte("joursMaximum", String.valueOf(JOURS_MAXIMUM)));
        }
    }

    private static Optional<Equipe> choisir(List<Equipe> couvertes, UUID demandee) {
        if (demandee == null) {
            return couvertes.stream().findFirst();
        }
        return Optional.of(couvertes.stream().filter(equipe -> equipe.identifiant().valeur().equals(demandee))
                .findFirst().orElseThrow(() -> new RessourceIntrouvable("refus.application.charge.equipe-introuvable",
                        "Équipe introuvable : {{demandee}}",
                        ParametreDeRefus.texte("demandee", String.valueOf(demandee)))));
    }

    private record Periode(LocalDate du, LocalDate au) {
    }

    /** Les modes directs avec l'usager, désactivés compris : une activité passée garde son mode. */
    private static Set<IdentifiantValeur> directs(Referentiel modes) {
        return modes.valeurs().stream()
                .filter(mode -> mode.attributVrai(ReferentielsDeLaPlanification.ATTRIBUT_DIRECT))
                .map(ValeurDeReferentiel::id).collect(Collectors.toSet());
    }

    private ChargeDeTravail calculer(ContexteAutorisation contexte, Equipe equipe, Periode periodeVisee,
                                     Filtres filtres, Set<IdentifiantValeur> directs) {
        LocalDate du = periodeVisee.du();
        LocalDate au = periodeVisee.au();
        ZoneId fuseau = acces.horloge(contexte).getZone();
        Intervalle periode = new Intervalle(du.atStartOfDay(fuseau).toInstant(),
                au.plusDays(1).atStartOfDay(fuseau).toInstant());
        List<ActiviteDeTravail> activites = acces.sources().activites().deLEquipe(contexte, equipe.identifiant(),
                equipe.membres(), periode).stream().filter(activite -> dansLaPeriode(activite, du, au)).toList();
        Predicate<ActiviteDeTravail> retenue = duMode(filtres.mode()).and(duTerritoire(contexte, activites,
                filtres.territoire()));
        return ChargeDeTravail.calculer(activites.stream().filter(retenue).toList(), equipe.identifiant(),
                equipe.membres(), directs);
    }

    /** Une occurrence compte au jour où elle est prévue : celle de la veille qui déborde après minuit n'y est pas. */
    private static boolean dansLaPeriode(ActiviteDeTravail activite, LocalDate du, LocalDate au) {
        return !activite.jour().isBefore(du) && !activite.jour().isAfter(au);
    }

    private static Predicate<ActiviteDeTravail> duMode(UUID mode) {
        return activite -> mode == null || activite.mode().equals(new IdentifiantValeur(mode));
    }

    /** Une activité sans usager — rencontre, coordination — ne réside nulle part : un filtre de territoire l'écarte. */
    private Predicate<ActiviteDeTravail> duTerritoire(ContexteAutorisation contexte, List<ActiviteDeTravail> activites,
                                                      String territoire) {
        if (territoire == null || territoire.isBlank()) {
            return activite -> true;
        }
        Set<IdentifiantUsager> usagers = activites.stream().flatMap(activite -> activite.usager().stream())
                .collect(Collectors.toSet());
        Map<IdentifiantUsager, Optional<String>> residences = acces.sources().ailleurs().rattachements()
                .deCes(contexte, usagers).stream().collect(Collectors.toMap(RattachementDeLUsager::usager,
                        RattachementDeLUsager::territoire));
        String vise = territoire.strip().toUpperCase();
        return activite -> activite.usager().flatMap(usager -> residences.getOrDefault(usager, Optional.empty()))
                .filter(vise::equals).isPresent();
    }

    private List<VueValeur> territoires(ContexteAutorisation contexte) {
        return acces.sources().ailleurs().organisation().territoires(contexte).stream()
                .map(territoire -> new VueValeur(territoire.code(), territoire.libelle())).toList();
    }

    private static List<VueLigneDeTravail> lignes(ChargeDeTravail charge, Optional<Equipe> equipe) {
        Set<String> membres = equipe.map(Equipe::membres).orElse(Set.of());
        return charge.parIntervenant().entrySet().stream()
                .map(ligne -> new VueLigneDeTravail(ligne.getKey(), membres.contains(ligne.getKey()),
                        VueHeures.de(ligne.getValue()))).toList();
    }

    private static List<VueModeDeTravail> parMode(ChargeDeTravail charge, Referentiel modes) {
        return charge.parMode().entrySet().stream()
                .map(entree -> new VueModeDeTravail(new VueValeur(entree.getKey().valeur().toString(),
                        modes.valeur(entree.getKey()).libelles().francais()), VueHeures.de(entree.getValue())))
                .sorted(Comparator.comparing(mode -> mode.mode().libelle())).toList();
    }
}
