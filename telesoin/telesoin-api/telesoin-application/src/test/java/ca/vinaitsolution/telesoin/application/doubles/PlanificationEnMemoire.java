package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Doubles en mémoire de la planification (ADR-0040), cloisonnés à l'établissement comme les adaptateurs JDBC. */
public final class PlanificationEnMemoire {

    private PlanificationEnMemoire() {
    }

    public static final class Interventions implements DepotInterventionsPlanifiees {

        public final Map<UUID, InterventionPlanifiee> interventions = new LinkedHashMap<>();
        public final Map<UUID, OccurrenceDIntervention> occurrences = new LinkedHashMap<>();
        /** Les déplacements consignés, par occurrence, dans l'ordre où ils l'ont été (ADR-0184). */
        public final Map<UUID, List<Deplacement>> deplacements = new LinkedHashMap<>();

        @Override
        public void planifier(InterventionPlanifiee intervention, List<OccurrenceDIntervention> nouvelles) {
            interventions.put(intervention.identifiant(), intervention);
            nouvelles.forEach(occurrence -> occurrences.put(occurrence.identifiant(), occurrence));
        }

        @Override
        public void enregistrer(OccurrenceDIntervention occurrence) {
            occurrences.put(occurrence.identifiant(), occurrence);
        }

        @Override
        public void deplacer(OccurrenceDIntervention deplacee, Deplacement deplacement) {
            enregistrer(deplacee);
            deplacements.computeIfAbsent(deplacee.identifiant(), cle -> new ArrayList<>()).add(deplacement);
        }

        @Override
        public Optional<InterventionPlanifiee> intervention(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(interventions.get(identifiant))
                    .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public Map<UUID, InterventionPlanifiee> interventions(ContexteAutorisation contexte, Collection<UUID> ids) {
            return ids.stream().map(id -> intervention(contexte, id)).flatMap(Optional::stream)
                    .collect(Collectors.toMap(InterventionPlanifiee::identifiant, trouvee -> trouvee));
        }

        @Override
        public Optional<OccurrenceDIntervention> occurrence(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(occurrences.get(identifiant))
                    .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<Deplacement> deplacementsDe(ContexteAutorisation contexte, UUID occurrence) {
            return occurrence(contexte, occurrence).map(trouvee -> List.copyOf(
                    deplacements.getOrDefault(occurrence, List.of()))).orElse(List.of());
        }

        @Override
        public List<OccurrenceDIntervention> occurrencesDe(ContexteAutorisation contexte, UUID intervention) {
            return selection(contexte, occurrence -> occurrence.intervention().equals(intervention));
        }

        @Override
        public List<OccurrenceDIntervention> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return selection(contexte, occurrence -> occurrence.usager().filter(usager::equals).isPresent());
        }

        @Override
        public List<OccurrenceDIntervention> deParticipants(ContexteAutorisation contexte,
                                                            Collection<String> intervenants, Intervalle periode) {
            return selection(contexte, occurrence -> occurrence.periode().chevauche(periode)
                    && occurrence.intervenants().stream().anyMatch(intervenants::contains));
        }

        @Override
        public List<OccurrenceDIntervention> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                                       Intervalle periode) {
            return selection(contexte, occurrence -> occurrence.periode().chevauche(periode)
                    && occurrence.equipe().equals(equipe));
        }

        private List<OccurrenceDIntervention> selection(ContexteAutorisation contexte,
                                                        Predicate<OccurrenceDIntervention> filtre) {
            return occurrences.values().stream()
                    .filter(occurrence -> occurrence.etablissement().equals(contexte.etablissement()))
                    .filter(filtre).sorted(Comparator.comparing(occurrence -> occurrence.periode().debut())).toList();
        }
    }

    public static final class Competences implements DepotCompetencesDesIntervenants {

        public final List<CompetenceDIntervenant> contenu = new ArrayList<>();

        @Override
        public List<CompetenceDIntervenant> de(ContexteAutorisation contexte, String intervenant) {
            return contenu.stream().filter(competence -> competence.etablissement().equals(contexte.etablissement()))
                    .filter(competence -> competence.intervenant().equals(intervenant)).toList();
        }

        @Override
        public List<CompetenceDIntervenant> echeantAuPlusTard(ContexteAutorisation contexte,
                                                              java.time.LocalDate limite) {
            return contenu.stream().filter(competence -> competence.etablissement().equals(contexte.etablissement()))
                    .filter(competence -> competence.valideJusquau().filter(date -> !date.isAfter(limite)).isPresent())
                    .toList();
        }

        /** Comme l'adaptateur JDBC : reconnue de nouveau, seule sa validité change. */
        @Override
        public void attribuer(CompetenceDIntervenant competence) {
            for (int rang = 0; rang < contenu.size(); rang++) {
                CompetenceDIntervenant existante = contenu.get(rang);
                if (existante.etablissement().equals(competence.etablissement())
                        && existante.intervenant().equals(competence.intervenant())
                        && existante.competence().equals(competence.competence())) {
                    contenu.set(rang, new CompetenceDIntervenant(existante.etablissement(), existante.intervenant(),
                            existante.competence(), existante.attribueePar(), existante.attribueeA(),
                            competence.valideJusquau()));
                    return;
                }
            }
            contenu.add(competence);
        }

        @Override
        public boolean retirer(ContexteAutorisation contexte, String intervenant, IdentifiantValeur competence) {
            return contenu.removeIf(existante -> existante.etablissement().equals(contexte.etablissement())
                    && existante.intervenant().equals(intervenant) && existante.competence().equals(competence));
        }
    }
}
