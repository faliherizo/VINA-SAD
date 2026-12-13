package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente.Regroupement;
import ca.vinaitsolution.telesoin.domain.rapport.FaitsDesDemandesEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Faits des demandes pour les indicateurs d'attente d'un premier service (addenda 1, Q33; ADR-0175; ADR-0229), relus
 * des demandes et de leur historique (Liquibase 076, ADR-0029) — mêmes jalons que le rapport des délais (critère 2.3).
 *
 * <p>La première intervention et la clôture sont les premiers événements de leur nature; l'inscription en liste est
 * celle qui court à la fin de la période (critère 2.5). Libellés en français, comme les autres rapports.
 *
 * <p>La priorité à la fin de la période est la dernière priorisation survenue avant elle, sinon la priorité d'avant la
 * première priorisation qui la suit, sinon la priorité courante. Elle se résout ici, en Java, sur les priorisations des
 * demandes lues : une sous-requête limitée à une ligne, avec conversion d'un texte en identifiant, n'a pas d'écriture
 * JPQL commune aux deux SGBD. Une demande dont la priorité résolue n'est pas une valeur du référentiel n'est pas
 * comptée, comme sous la jointure qu'elle remplace.
 */
@Component
public class FaitsDesDemandesEnAttenteJpa implements FaitsDesDemandesEnAttente {

    /* Survenue, puis rang : l'ordre de l'historique d'une demande. */
    private static final Comparator<DemandesDesRapportsRepository.PriorisationLue> CHRONOLOGIE = Comparator
            .comparing(DemandesDesRapportsRepository.PriorisationLue::survenueA)
            .thenComparingInt(DemandesDesRapportsRepository.PriorisationLue::rang);

    private final DemandesDesRapportsRepository demandes;

    public FaitsDesDemandesEnAttenteJpa(DemandesDesRapportsRepository demandes) {
        this.demandes = demandes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeEnAttente> faits(ContexteAutorisation contexte, PortefeuilleRapport portefeuille) {
        DemandesDesRapportsRepository.Periode periode = new DemandesDesRapportsRepository.Periode(
                contexte.etablissement().code(), portefeuille.debut(), portefeuille.fin(),
                Objects.toString(portefeuille.codeTerritoire(), ""));
        List<DemandesDesRapportsRepository.FaitLu> faits = demandes.faitsDeLAttente(periode);
        if (faits.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<DemandesDesRapportsRepository.PriorisationLue>> priorisations = demandes.priorisations(periode)
                .stream().collect(Collectors.groupingBy(DemandesDesRapportsRepository.PriorisationLue::demande));
        Map<UUID, UUID> priorites = new HashMap<>();
        faits.forEach(fait -> priorites.put(fait.identifiant(), prioriteALaFin(fait,
                priorisations.getOrDefault(fait.identifiant(), List.of()), portefeuille.fin())));
        Map<UUID, String> affichees = demandes.affichees(new LinkedHashSet<>(priorites.values())).stream()
                .collect(Collectors.toMap(DemandesDesRapportsRepository.ValeurAffichee::valeur,
                        DemandesDesRapportsRepository.ValeurAffichee::affichee));
        return faits.stream().filter(fait -> affichees.containsKey(priorites.get(fait.identifiant())))
                .map(fait -> versDomaine(fait, priorites.get(fait.identifiant()), affichees)).toList();
    }

    /** La dernière priorisation avant la fin, sinon la priorité d'avant la première qui la suit, sinon la courante. */
    static UUID prioriteALaFin(DemandesDesRapportsRepository.FaitLu fait,
                               List<DemandesDesRapportsRepository.PriorisationLue> priorisations, Instant fin) {
        Optional<UUID> derniereAvant = priorisations.stream().filter(lue -> lue.survenueA().isBefore(fin))
                .max(CHRONOLOGIE).map(DemandesDesRapportsRepository.PriorisationLue::apres).map(UUID::fromString);
        Optional<UUID> premiereApres = priorisations.stream().filter(lue -> !lue.survenueA().isBefore(fin))
                .min(CHRONOLOGIE).map(DemandesDesRapportsRepository.PriorisationLue::avant).map(UUID::fromString);
        return derniereAvant.or(() -> premiereApres).orElse(fait.prioriteCourante());
    }

    private static DemandeEnAttente versDomaine(DemandesDesRapportsRepository.FaitLu fait, UUID priorite,
                                                Map<UUID, String> affichees) {
        return new DemandeEnAttente(fait.identifiant(), new IdentifiantUsager(fait.usager()),
                new IdentifiantEquipe(fait.equipe()), regroupement(fait.programme(), fait.programmeAffiche()),
                regroupement(fait.service(), fait.serviceAffiche()), regroupement(priorite, affichees.get(priorite)),
                fait.recueA(), fait.premierServiceA(), fait.closeA(), fait.inscrite());
    }

    /** Un programme absent se lit comme un regroupement sans valeur : la demande ne compte dans aucun programme. */
    private static Regroupement regroupement(UUID valeur, String affichee) {
        return new Regroupement(Optional.ofNullable(valeur).map(IdentifiantValeur::new).orElse(null), affichee);
    }
}
