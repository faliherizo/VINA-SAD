package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.FenetreDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.HorairesPlanifies;
import ca.vinaitsolution.telesoin.domain.planification.PageDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie.Affectation;
import ca.vinaitsolution.telesoin.domain.planification.StatutAuReleve;
import ca.vinaitsolution.telesoin.domain.planification.TrancheDeRendezVous;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ReleveDesHorairesRepository.LibelleDEquipe;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ReleveDesHorairesRepository.NomDIntervenant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA du relevé des horaires (critère 17.6; ADR-0229, ADR-0231) : une page d'occurrences de l'établissement,
 * puis, en une lecture chacun et par lots, leurs séries, leurs participants moins les remplacés, le nom des
 * intervenants et le libellé des équipes. Toutes les lectures nomment l'établissement du contexte; la base le
 * cloisonne de nouveau (ADR-0090).
 */
@Repository
public class HorairesPlanifiesJpa implements HorairesPlanifies {

    private static final Sort ORDRE_TOTAL = Sort.by("debut", "identifiant");

    private final ReleveDesHorairesRepository releve;

    public HorairesPlanifiesJpa(ReleveDesHorairesRepository releve) {
        this.releve = releve;
    }

    @Override
    @Transactional(readOnly = true)
    public TrancheDeRendezVous tranche(ContexteAutorisation contexte, FenetreDeReleve fenetre, PageDeReleve page) {
        String etablissement = contexte.etablissement().code();
        Page<OccurrenceAuReleveJpa> lues = releve.findByEtablissementAndJourBetween(etablissement, fenetre.du(),
                fenetre.au(), PageRequest.of(page.numero(), page.taille(), ORDRE_TOTAL));
        List<OccurrenceAuReleveJpa> occurrences = lues.getContent();
        if (occurrences.isEmpty()) {
            return new TrancheDeRendezVous(List.of(), lues.getTotalElements());
        }
        Lectures lectures = lire(etablissement, occurrences);
        return new TrancheDeRendezVous(occurrences.stream().filter(o -> lectures.series().containsKey(
                o.getInterventionId())).map(lectures::rendezVous).toList(), lues.getTotalElements());
    }

    private Lectures lire(String etablissement, List<OccurrenceAuReleveJpa> occurrences) {
        Set<UUID> identifiants = occurrences.stream().map(OccurrenceAuReleveJpa::getIdentifiant)
                .collect(Collectors.toSet());
        Map<UUID, InterventionAuReleveJpa> series = ParLots.lire(occurrences.stream()
                        .map(OccurrenceAuReleveJpa::getInterventionId).collect(Collectors.toSet()),
                lot -> releve.interventions(etablissement, lot)).stream()
                .collect(Collectors.toMap(InterventionAuReleveJpa::getIdentifiant, Function.identity()));
        Map<UUID, List<String>> affectes = affectes(etablissement, identifiants);
        Map<String, String> noms = ParLots.lire(affectes.values().stream().flatMap(List::stream)
                        .collect(Collectors.toSet()), lot -> releve.noms(etablissement, lot)).stream()
                .collect(Collectors.toMap(NomDIntervenant::intervenant, NomDIntervenant::nom, (un, autre) -> un));
        Map<UUID, String> equipes = releve.equipes(etablissement).stream()
                .collect(Collectors.toMap(LibelleDEquipe::identifiant, LibelleDEquipe::libelle));
        return new Lectures(series, affectes, noms, equipes);
    }

    /* Les intervenants de chaque occurrence, dans l'ordre de leur assignation, sans ceux qu'on a remplacés. */
    private Map<UUID, List<String>> affectes(String etablissement, Set<UUID> occurrences) {
        Set<String> remplaces = ParLots.lire(occurrences, lot -> releve.retraits(etablissement, lot)).stream()
                .map(retrait -> retrait.getOccurrenceId() + "/" + retrait.getIntervenant()).collect(Collectors.toSet());
        return ParLots.lire(occurrences, lot -> releve.participants(etablissement, lot)).stream()
                .filter(p -> !remplaces.contains(p.getOccurrenceId() + "/" + p.getIntervenant()))
                .collect(Collectors.groupingBy(ParticipantAuReleveJpa::getOccurrenceId,
                        Collectors.mapping(ParticipantAuReleveJpa::getIntervenant, Collectors.toList())));
    }

    /** Ce qu'une page a lu, pour écrire chacun de ses rendez-vous. */
    private record Lectures(Map<UUID, InterventionAuReleveJpa> series, Map<UUID, List<String>> affectes,
                            Map<String, String> noms, Map<UUID, String> equipes) {

        RendezVousPlanifie rendezVous(OccurrenceAuReleveJpa occurrence) {
            InterventionAuReleveJpa serie = series.get(occurrence.getInterventionId());
            return new RendezVousPlanifie(occurrence.getIdentifiant(), occurrence.getInterventionId(),
                    occurrence.getJour(), occurrence.getDebut(), occurrence.getFin(), StatutAuReleve.de(
                    occurrence.isAnnulee(), occurrence.isSuspendue(), occurrence.isDeplacee()),
                    new RendezVousPlanifie.Equipe(new IdentifiantEquipe(occurrence.getEquipeId()),
                            equipes.get(occurrence.getEquipeId())),
                    Optional.ofNullable(occurrence.getUsagerId()).map(IdentifiantUsager::new),
                    new RendezVousPlanifie.Prestation(new IdentifiantValeur(serie.getServiceValeurId()),
                            new IdentifiantValeur(serie.getModeValeurId()), serie.getLieu()),
                    affectes.getOrDefault(occurrence.getIdentifiant(), List.of()).stream()
                            .map(intervenant -> new Affectation(intervenant, Optional.ofNullable(noms.get(intervenant))))
                            .toList());
        }
    }
}
