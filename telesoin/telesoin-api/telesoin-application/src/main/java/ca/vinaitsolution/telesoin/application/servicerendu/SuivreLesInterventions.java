package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueDecompte;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueSuiviDesInterventions;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.EtatDeLIntervention;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionSuivie;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionsASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.SuiviDesInterventions;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Le suivi des interventions d'une équipe (critère 5.6 du Devis, ADR-0051) : sur une période d'au plus 92 jours,
 * chaque occurrence planifiée avec son état dérivé — planifiée, non assignée, réalisée, partiellement réalisée,
 * non réalisée, refusée, reportée, annulée, suspendue ou remplacée —, son usager et ses consignes de sécurité en
 * vigueur (critère 3.5), et le décompte par état. La planification et les consignes se lisent par des ports.
 */
public class SuivreLesInterventions {

    static final int JOURS_MAXIMUM = 92;
    static final String SUIVRE = "services-rendus.interventions.suivre";

    private final AccesAuxServicesRendus acces;
    private final InterventionsASuivre interventions;
    private final ConsignesEnVigueur consignes;

    public SuivreLesInterventions(SourcesDesServicesRendus sources, InterventionsASuivre interventions,
                                  ConsignesEnVigueur consignes) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.interventions = interventions;
        this.consignes = consignes;
    }

    /**
     * Ce que l'on veut voir.
     *
     * @param equipe      l'équipe; par défaut, la première de sa portée
     * @param du          premier jour compris; par défaut, le premier du mois en cours
     * @param au          dernier jour compris; par défaut, le dernier du mois en cours
     * @param etat        seulement les interventions dans cet état ({@link EtatDeLIntervention})
     * @param intervenant seulement les interventions où cet intervenant participe
     */
    public record Filtres(UUID equipe, LocalDate du, LocalDate au, String etat, String intervenant) {
    }

    @Journalise(ActeJournalise.SUIVRE_LES_INTERVENTIONS)
    public VueSuiviDesInterventions consulter(ContexteAutorisation contexte, Filtres filtres) {
        contexte.exigerPermission(SUIVRE, Role.ROLE_TS_PILOTAGE);
        LocalDate aujourdHui = LocalDate.now(acces.horloge(contexte));
        LocalDate du = filtres.du() == null ? aujourdHui.withDayOfMonth(1) : filtres.du();
        LocalDate au = filtres.au() == null ? aujourdHui.with(TemporalAdjusters.lastDayOfMonth()) : filtres.au();
        exigerUnePeriodeValide(du, au);
        EtatDeLIntervention etat = etat(filtres.etat());
        List<Equipe> couvertes = acces.equipesCouvertes(contexte, SUIVRE).stream()
                .sorted(Comparator.comparing(Equipe::libelle)).toList();
        Optional<Equipe> equipe = choisir(couvertes, filtres.equipe());
        SuiviDesInterventions tout = equipe.map(choisie -> suivre(contexte, choisie, du, au))
                .orElseGet(() -> new SuiviDesInterventions(List.of()));
        SuiviDesInterventions deLIntervenant = tout.deLIntervenant(filtres.intervenant());
        return new VueSuiviDesInterventions(du, au, equipe.map(choisie -> choisie.identifiant().valeur().toString())
                .orElse(null), etat == null ? null : etat.name(), intervenant(filtres.intervenant()),
                couvertes.stream().map(une -> new VueValeur(une.identifiant().valeur().toString(), une.libelle()))
                        .toList(), Arrays.stream(EtatDeLIntervention.values())
                        .map(un -> new VueValeur(un.name(), LectureDuSuivi.libelle(un))).toList(),
                intervenants(equipe, tout), decompte(deLIntervenant), deLIntervenant.interventions().size(),
                LectureDuSuivi.pour(acces, contexte, consignes, deLIntervenant.dansLEtat(etat)).lignes());
    }

    private static void exigerUnePeriodeValide(LocalDate du, LocalDate au) {
        if (du.isAfter(au) || ChronoUnit.DAYS.between(du, au) >= JOURS_MAXIMUM) {
            throw new RegleMetierViolee("refus.application.servicerendu.periode-va-premier-dernier-jour-jours-plus",
                    "La période va du premier au dernier jour, {{joursMaximum}} jours au plus.",
                    ParametreDeRefus.texte("joursMaximum", String.valueOf(JOURS_MAXIMUM)));
        }
    }

    /** L'état demandé, s'il y en a un; un état que le suivi ne connaît pas est une saisie à corriger. */
    private static EtatDeLIntervention etat(String demande) {
        if (demande == null || demande.isBlank()) {
            return null;
        }
        return Arrays.stream(EtatDeLIntervention.values()).filter(etat -> etat.name().equals(demande.strip()))
                .findFirst().orElseThrow(() -> new RegleMetierViolee("refus.application.servicerendu.choisissez-etat-suivi",
                        "Choisissez un état du suivi : « {{demande}} » n'en est pas un.",
                        ParametreDeRefus.texte("demande", String.valueOf(demande))));
    }

    private static String intervenant(String demande) {
        return demande == null || demande.isBlank() ? null : demande.strip();
    }

    private static Optional<Equipe> choisir(List<Equipe> couvertes, UUID demandee) {
        if (demandee == null) {
            return couvertes.stream().findFirst();
        }
        return Optional.of(couvertes.stream().filter(equipe -> equipe.identifiant().valeur().equals(demandee))
                .findFirst().orElseThrow(() -> new RessourceIntrouvable("refus.application.servicerendu.equipe-introuvable-2",
                        "Équipe introuvable : {{demandee}}",
                        ParametreDeRefus.texte("demandee", String.valueOf(demandee)))));
    }

    /** Les occurrences de l'équipe et de ses membres prévues sur la période, et le constat en vigueur de chacune. */
    private SuiviDesInterventions suivre(ContexteAutorisation contexte, Equipe equipe, LocalDate du, LocalDate au) {
        ZoneId fuseau = acces.fuseau(contexte);
        Intervalle periode = new Intervalle(du.atStartOfDay(fuseau).toInstant(),
                au.plusDays(1).atStartOfDay(fuseau).toInstant());
        List<InterventionASuivre> prevues = interventions.deLEquipe(contexte, equipe.identifiant(), equipe.membres(),
                periode).stream().filter(prevue -> !prevue.jour().isBefore(du) && !prevue.jour().isAfter(au)).toList();
        Map<UUID, ServiceRendu> rendus = prevues.isEmpty() ? Map.of() : acces.sources().services()
                .desOccurrences(contexte, prevues.stream().map(InterventionASuivre::occurrence).toList());
        return new SuiviDesInterventions(prevues.stream().map(prevue -> new InterventionSuivie(prevue,
                Optional.ofNullable(rendus.get(prevue.occurrence()))
                        .map(rendu -> rendu.enVigueur().constat().statut()))).toList());
    }

    private static List<String> intervenants(Optional<Equipe> equipe, SuiviDesInterventions tout) {
        TreeSet<String> noms = new TreeSet<>(tout.intervenants());
        equipe.ifPresent(choisie -> noms.addAll(choisie.membres()));
        return List.copyOf(noms);
    }

    private static List<VueDecompte> decompte(SuiviDesInterventions suivi) {
        return suivi.decompte().entrySet().stream().map(entree -> new VueDecompte(entree.getKey().name(),
                LectureDuSuivi.libelle(entree.getKey()), entree.getValue())).collect(Collectors.toList());
    }
}
