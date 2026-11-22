package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import ca.vinaitsolution.telesoin.domain.servicerendu.DecisionSurCorrection;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencesPrevues;
import ca.vinaitsolution.telesoin.domain.servicerendu.PremieresInterventions;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Doublures des ports des services rendus (ADR-0043) : le dépôt, ce que la planification a prévu, ce
 * qu'autorisent demandes et plans, et le signal de première intervention envoyé aux demandes. Le dépôt
 * garde l'agrégat lui-même : les essais lisent ce que le cas d'utilisation y a ajouté.
 */
public final class ServicesRendusEnMemoire {

    private ServicesRendusEnMemoire() {
    }

    /** Les services rendus, par identifiant, toujours dans l'établissement du contexte. */
    public static final class Services implements DepotServicesRendus {

        private final Map<UUID, ServiceRendu> parIdentifiant = new LinkedHashMap<>();

        @Override
        public void confirmer(ServiceRendu service) {
            parIdentifiant.put(service.identifiant(), service);
        }

        @Override
        public void ajouter(ServiceRendu service, VersionDuServiceRendu correction) {
            parIdentifiant.put(service.identifiant(), service);
        }

        @Override
        public void ajouter(ServiceRendu service, DecisionSurCorrection decision) {
            parIdentifiant.put(service.identifiant(), service);
        }

        @Override
        public Optional<ServiceRendu> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(parIdentifiant.get(identifiant));
        }

        @Override
        public Optional<ServiceRendu> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
            return parIdentifiant.values().stream().filter(service -> service.entete().occurrence().equals(occurrence))
                    .filter(service -> service.entete().etablissement().equals(contexte.etablissement())).findFirst();
        }

        @Override
        public Map<UUID, ServiceRendu> desOccurrences(ContexteAutorisation contexte, Collection<UUID> occurrences) {
            Map<UUID, ServiceRendu> trouves = new HashMap<>();
            occurrences.forEach(occurrence -> deLOccurrence(contexte, occurrence)
                    .ifPresent(service -> trouves.put(occurrence, service)));
            return trouves;
        }

        @Override
        public List<ServiceRendu> aCorrectionEnAttente(ContexteAutorisation contexte) {
            return parIdentifiant.values().stream()
                    .filter(service -> service.entete().etablissement().equals(contexte.etablissement()))
                    .filter(service -> service.correctionEnAttente().isPresent()).toList();
        }

        @Override
        public List<ServiceRendu> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return parIdentifiant.values().stream()
                    .filter(service -> service.entete().etablissement().equals(contexte.etablissement()))
                    .filter(service -> service.entete().usager().filter(usager::equals).isPresent()).toList();
        }
    }

    /** Ce que la planification a prévu, annulé compris; les essais y déposent leurs occurrences. */
    public static final class Occurrences implements OccurrencesPrevues {

        private final Map<UUID, OccurrencePrevue> prevues = new LinkedHashMap<>();

        public OccurrencePrevue prevoir(OccurrencePrevue prevue) {
            prevues.put(prevue.identifiant(), prevue);
            return prevue;
        }

        @Override
        public Optional<OccurrencePrevue> occurrence(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(prevues.get(identifiant));
        }

        @Override
        public List<OccurrencePrevue> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                                Intervalle periode) {
            return prevues.values().stream().filter(prevue -> prevue.equipe().equals(equipe))
                    .filter(prevue -> prevue.periode().chevauche(periode)).toList();
        }
    }

    /** Ce qu'autorisent demandes et plans; chaque lecture est comptée, pour éprouver qu'elle n'est faite qu'une fois. */
    public static final class Autorisations implements AutorisationsDesServices {

        private final Map<UUID, Autorisation> parDemande = new HashMap<>();
        private final Map<UUID, Autorisation> parPlan = new HashMap<>();
        private final AtomicInteger lectures = new AtomicInteger();

        public Autorisations demande(UUID demande, Autorisation autorisation) {
            parDemande.put(demande, autorisation);
            return this;
        }

        public Autorisations plan(UUID plan, Autorisation autorisation) {
            parPlan.put(plan, autorisation);
            return this;
        }

        public int lectures() {
            return lectures.get();
        }

        @Override
        public Optional<Autorisation> parLaDemande(ContexteAutorisation contexte, UUID demande) {
            lectures.incrementAndGet();
            return Optional.ofNullable(parDemande.get(demande));
        }

        @Override
        public Optional<Autorisation> parLePlan(ContexteAutorisation contexte, UUID plan, LocalDate jour) {
            lectures.incrementAndGet();
            return Optional.ofNullable(parPlan.get(plan));
        }
    }

    /** Les mandats de la personne au nom de son partenaire (ADR-0047), fixés par l'essai. */
    public static final class Mandats implements MandatsDesPartenaires {

        private final List<MandatsDesPartenaires.MandatConfie> confies = new ArrayList<>();

        public Mandats confier(MandatsDesPartenaires.MandatConfie mandat) {
            confies.add(mandat);
            return this;
        }

        @Override
        public List<MandatsDesPartenaires.MandatConfie> deLaPersonne(ContexteAutorisation contexte) {
            return List.copyOf(confies);
        }
    }

    /** Les premières interventions signalées aux demandes, dans l'ordre. */
    public static final class Premieres implements PremieresInterventions {

        public record Signalee(UUID demande, Instant debut) {
        }

        private final List<Signalee> signalees = new ArrayList<>();

        public List<Signalee> signalees() {
            return List.copyOf(signalees);
        }

        @Override
        public void constater(ContexteAutorisation contexte, UUID demande, Instant debut) {
            signalees.add(new Signalee(demande, debut));
        }
    }
}
