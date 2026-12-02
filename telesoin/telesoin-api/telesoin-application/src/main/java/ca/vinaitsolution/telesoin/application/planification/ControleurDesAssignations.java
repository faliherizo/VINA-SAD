package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import ca.vinaitsolution.telesoin.domain.planification.Effectif;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneExigeantDeuxIntervenants;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Prépare et fait les contrôles d'une assignation sur une ou plusieurs occurrences (critère 5.3,
 * ADR-0040) : les autres occurrences des intervenants, leur disponibilité (lot E1), leurs compétences — jugées au
 * jour de chaque occurrence, valides ou échues (US-582) —, leurs permissions, et les consignes de sécurité de
 * leurs usagers qui exigent deux intervenants (ADR-0055) sont lues une fois pour toutes les occurrences, puis chaque paire occurrence × intervenant passe par la
 * fonction pure du domaine.
 *
 * <p>La disponibilité se lit par tranches de {@value #JOURS_PAR_LECTURE} jours : son port en refuse plus
 * d'un trimestre à la fois, et une série peut couvrir un an.
 */
final class ControleurDesAssignations {

    static final int JOURS_PAR_LECTURE = 90;

    private final AccesALaPlanification acces;

    ControleurDesAssignations(AccesALaPlanification acces) {
        this.acces = acces;
    }

    /**
     * Un intervenant à placer sur une occurrence, en plus de ses participants ou à la place de l'un d'eux.
     *
     * @param remplace l'intervenant qu'il remplace (remplacement, transfert de charge), absent s'il s'ajoute
     */
    record Placement(OccurrenceDIntervention occurrence, String intervenant, Optional<String> remplace) {

        /** Un intervenant qui s'ajoute aux participants de l'occurrence. */
        Placement(OccurrenceDIntervention occurrence, String intervenant) {
            this(occurrence, intervenant, Optional.empty());
        }

        /** Un intervenant qui prend la place d'un participant de l'occurrence. */
        static Placement enRemplacement(OccurrenceDIntervention occurrence, String entrant, String sortant) {
            return new Placement(occurrence, entrant, Optional.of(sortant.strip()));
        }
    }

    /** Les conflits de chaque placement, dans l'ordre reçu; un placement sans conflit a une liste vide. */
    Map<Placement, List<Conflit>> controler(ContexteAutorisation contexte, List<Placement> placements,
                                            Set<IdentifiantValeur> requises) {
        Map<Placement, List<Conflit>> resultat = new LinkedHashMap<>();
        if (placements.isEmpty()) {
            return resultat;
        }
        Set<String> intervenants = placements.stream().map(Placement::intervenant)
                .collect(Collectors.toCollection(TreeSet::new));
        Set<UUID> cibles = placements.stream().map(placement -> placement.occurrence().identifiant())
                .collect(Collectors.toSet());
        SourcesDeLaPlanification sources = acces.sources();
        Map<String, List<Intervalle>> occupations = occupations(contexte, placements, intervenants, cibles);
        List<Tranche> tranches = disponibilites(contexte, placements, intervenants);
        Map<String, List<CompetenceDIntervenant>> reconnues = sources.competences()
                .reconnuesDeChacun(contexte, intervenants);
        Map<String, Boolean> permissions = new HashMap<>();
        intervenants.forEach(intervenant -> permissions.put(intervenant, sources.controles().permissions()
                .detient(contexte, intervenant, AccesALaPlanification.REALISER)));
        RegleDesConflits regle = sources.controles().regles().apply(contexte.etablissement());
        Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> exigences = exigences(contexte, placements);
        for (Placement placement : placements) {
            String qui = placement.intervenant();
            List<CompetenceDIntervenant> siennes = reconnues.getOrDefault(qui, List.of());
            LocalDate jour = placement.occurrence().jour();
            Situation situation = new Situation(qui, placement.occurrence().periode(),
                    occupations.getOrDefault(qui, List.of()), tranche(tranches, placement).get(qui),
                    competences(siennes, competence -> competence.estValideLe(jour)), requises, permissions.get(qui),
                    effectif(placement, placements, exigences),
                    competences(siennes, competence -> !competence.estValideLe(jour)));
            resultat.put(placement, ControleDeLAssignation.controler(situation, regle));
        }
        return resultat;
    }

    /** Les compétences reconnues qui, au jour de l'occurrence, sont valides — ou échues (US-582). */
    private static Set<IdentifiantValeur> competences(List<CompetenceDIntervenant> reconnues,
                                                      java.util.function.Predicate<CompetenceDIntervenant> filtre) {
        return reconnues.stream().filter(filtre).map(CompetenceDIntervenant::competence).collect(Collectors.toSet());
    }

    private Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> exigences(ContexteAutorisation contexte,
                                                                                    List<Placement> placements) {
        Set<IdentifiantUsager> usagers = placements.stream()
                .flatMap(placement -> placement.occurrence().usager().stream()).collect(Collectors.toSet());
        return usagers.isEmpty() ? Map.of() : acces.sources().controles().exigences().de(contexte, usagers);
    }

    /**
     * Les participants qu'aurait l'occurrence : les siens, moins celui qu'on remplace, plus celui qu'on place et
     * ceux qui s'ajoutent avec lui; les consignes « à deux » de son usager qui valent le jour de l'occurrence.
     * Des remplaçants proposés pour une même occurrence sont des choix, non des renforts : ils ne s'additionnent pas.
     */
    private static Effectif effectif(Placement placement, List<Placement> placements,
                                     Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> exigences) {
        OccurrenceDIntervention occurrence = placement.occurrence();
        Set<String> presents = new HashSet<>(occurrence.intervenants());
        placement.remplace().ifPresent(presents::remove);
        presents.add(placement.intervenant());
        placements.stream().filter(autre -> autre.remplace().isEmpty())
                .filter(autre -> autre.occurrence().identifiant().equals(occurrence.identifiant()))
                .forEach(autre -> presents.add(autre.intervenant()));
        List<String> consignes = occurrence.usager().map(usager -> exigences.getOrDefault(usager, List.of()))
                .orElse(List.of()).stream().filter(consigne -> consigne.vautLe(occurrence.jour()))
                .map(ConsigneExigeantDeuxIntervenants::enClair).toList();
        return new Effectif(presents.size(), consignes);
    }

    private Map<String, List<Intervalle>> occupations(ContexteAutorisation contexte, List<Placement> placements,
                                                      Set<String> intervenants, Set<UUID> cibles) {
        Instant debut = placements.stream().map(placement -> placement.occurrence().periode().debut())
                .min(Comparator.naturalOrder()).orElseThrow();
        Instant fin = placements.stream().map(placement -> placement.occurrence().periode().fin())
                .max(Comparator.naturalOrder()).orElseThrow();
        Map<String, List<Intervalle>> occupations = new HashMap<>();
        acces.sources().interventions().deParticipants(contexte, intervenants, new Intervalle(debut, fin)).stream()
                // Une occurrence suspendue avec les services de son usager n'occupe plus ses participants (ADR-0044).
                .filter(OccurrenceDIntervention::estPrevue)
                .filter(occurrence -> !cibles.contains(occurrence.identifiant()))
                .forEach(occurrence -> occurrence.intervenants().stream().filter(intervenants::contains)
                        .forEach(intervenant -> occupations.computeIfAbsent(intervenant, cle -> new ArrayList<>())
                                .add(occurrence.periode())));
        return occupations;
    }

    /** Une lecture de disponibilité, du premier au dernier jour compris. */
    private record Tranche(LocalDate du, LocalDate au, Map<String, DisponibiliteEffective> disponibilites) {
    }

    private List<Tranche> disponibilites(ContexteAutorisation contexte, List<Placement> placements,
                                         Set<String> intervenants) {
        List<LocalDate> jours = placements.stream().map(placement -> placement.occurrence().jour()).distinct()
                .sorted().toList();
        List<Tranche> tranches = new ArrayList<>();
        int indice = 0;
        while (indice < jours.size()) {
            LocalDate du = jours.get(indice);
            LocalDate dernier = du;
            while (indice < jours.size() && jours.get(indice).isBefore(du.plusDays(JOURS_PAR_LECTURE))) {
                dernier = jours.get(indice);
                indice++;
            }
            // Le lendemain du dernier jour : une occurrence déplacée tard le soir peut finir après minuit.
            LocalDate au = dernier.plusDays(1);
            tranches.add(new Tranche(du, au, acces.sources().controles().disponibilites()
                    .de(contexte, intervenants, du, au)));
        }
        return tranches;
    }

    private static Map<String, DisponibiliteEffective> tranche(List<Tranche> tranches, Placement placement) {
        LocalDate jour = placement.occurrence().jour();
        return tranches.stream().filter(tranche -> !jour.isBefore(tranche.du()) && !jour.isAfter(tranche.au()))
                .findFirst().orElseThrow().disponibilites();
    }
}
