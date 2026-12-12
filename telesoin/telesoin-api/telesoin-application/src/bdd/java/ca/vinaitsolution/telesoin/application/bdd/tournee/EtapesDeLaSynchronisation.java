package ca.vinaitsolution.telesoin.application.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.tournee.CommandeDeSaisie;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeConfirmation;
import ca.vinaitsolution.telesoin.application.tournee.SynchroniserLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.UniteDeTravail;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VuePaquet;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueResultat;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DossierDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisiteDeTournee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Étapes de « Paquet de tournée et synchronisation des saisies de terrain » (US-406, US-407, CE-01 à CE-06),
 * sur des ports en mémoire. Les modules voisins — agenda, dossiers, services rendus, tâches — sont des doublures
 * qui comptent ce qu'on leur demande.
 */
public class EtapesDeLaSynchronisation {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("BDD-TERRAIN");
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final CalendrierDesEtablissements CALENDRIER =
            etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(new UUID(7, 1));
    private static final IdentifiantUsager PAUL = new IdentifiantUsager(new UUID(7, 2));
    private static final UUID CHEZ_JEANNE = new UUID(8, 1);
    private static final UUID CHEZ_PAUL = new UUID(8, 2);

    private final Map<UUID, Integer> versions = new HashMap<>();
    private final Map<String, OperationRecue> journal = new HashMap<>();
    private final List<String> taches = new ArrayList<>();
    private int confirmationsRejouees;
    private SaisieDeConfirmation derniereRejouee;
    private TelechargerLaTournee telecharger;
    private SynchroniserLesSaisies synchroniser;
    private VuePaquet paquet;
    private RuntimeException refus;
    private List<VueResultat> resultats = List.of();
    private UUID identifiantDeJeanne;

    private static ContexteAutorisation intervenante(String... permissions) {
        return new ContexteAutorisation("inf.bdd", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT), Set.of(permissions));
    }

    private static ContexteAutorisation autorisee() {
        return intervenante("terrain.tournee.consulter", "terrain.saisies.synchroniser");
    }

    @Etantdonné("une tournée avec une visite chez Jeanne et une visite annulée chez Paul")
    public void tournee() {
        OccurrencesDeTerrain occurrences = new OccurrencesDeTerrain() {
            @Override
            public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
                if (occurrence.equals(CHEZ_JEANNE)) {
                    return Optional.of(JEANNE);
                }
                throw new RessourceIntrouvable("Aucune visite de ce numéro dans votre tournée.");
            }

            @Override
            public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
                return versions.getOrDefault(occurrence, 0);
            }
        };
        telecharger = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                (contexte, du, au) -> List.of(visite(CHEZ_JEANNE, JEANNE, false), visite(CHEZ_PAUL, PAUL, true)),
                (contexte, usagers) -> {
                    Map<IdentifiantUsager, DossierDeTournee> dossiers = new HashMap<>();
                    usagers.forEach(usager -> dossiers.put(usager, new DossierDeTournee(usager,
                            usager.equals(JEANNE) ? "Jeanne" : "Paul", Optional.empty(), List.of(), List.of())));
                    return dossiers;
                }, occurrences, contexte -> new ListesDeSaisie(List.of(), List.of(), List.of()),
                (contexte, jour) -> Optional.empty()),
                CALENDRIER, etablissement -> ReglesDeLaTournee.parDefaut());
        UniteDeTravail directe = new UniteDeTravail() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return travail.get();
            }
        };
        synchroniser = new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences,
                (contexte, occurrence, saisie) -> {
                    confirmationsRejouees++;
                    derniereRejouee = saisie;
                    versions.merge(occurrence, 1, Integer::sum);
                },
                (contexte, usager, saisie) -> UUID.randomUUID().toString(),
                (contexte, occurrence, libelle, client) -> {
                    taches.add(libelle);
                    return client;
                }), journalEnMemoire(), new SynchroniserLesSaisies.Moyens(directe, CALENDRIER, UUID::randomUUID));
    }

    private DepotOperationsDeTerrain journalEnMemoire() {
        return new DepotOperationsDeTerrain() {
            @Override
            public Optional<OperationRecue> recue(OperationRecue.Emetteur emetteur, UUID identifiantClient) {
                return Optional.ofNullable(journal.get(identifiantClient.toString()));
            }

            @Override
            public void consigner(OperationRecue recue) {
                journal.put(recue.operation().identifiantClient().toString(), recue);
            }
        };
    }

    private static VisiteDeTournee visite(UUID occurrence, IdentifiantUsager usager, boolean annulee) {
        return new VisiteDeTournee(occurrence, LocalDate.of(2027, 3, 1), new VisiteDeTournee.Horaire("09:00", "10:00"),
                new VisiteDeTournee.Prestation("Domicile", "Soins", "Domicile"), Optional.of(usager), annulee);
    }

    private static CommandeDeSaisie confirmation(UUID client, UUID occurrence) {
        return new CommandeDeSaisie(new OperationDeTerrain(client, NatureDOperation.CONFIRMATION_DE_SERVICE,
                occurrence, 0, MAINTENANT.minusSeconds(600)), new SaisieDeConfirmation(new UUID(3, 3),
                LocalDateTime.of(2027, 3, 1, 9, 0), LocalDateTime.of(2027, 3, 1, 9, 50), 50, null, null), null);
    }

    private void synchroniser(List<CommandeDeSaisie> lot) {
        try {
            resultats = synchroniser.synchroniser(autorisee(), lot).resultats();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    @Etantdonné("le service de la visite chez Jeanne confirmé par un autre depuis le téléchargement")
    public void devancee() {
        versions.put(CHEZ_JEANNE, 1);
    }

    @Etantdonné("la confirmation de la visite chez Jeanne déjà reçue")
    public void dejaRecue() {
        identifiantDeJeanne = UUID.randomUUID();
        synchroniser(List.of(confirmation(identifiantDeJeanne, CHEZ_JEANNE)));
    }

    @Quand("l'intervenante télécharge sa tournée")
    public void telecharge() {
        paquet = telecharger.telecharger(autorisee());
    }

    @Quand("une intervenante sans la permission télécharge sa tournée")
    public void sansPermission() {
        try {
            telecharger.telecharger(intervenante());
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    @Quand("l'intervenante synchronise deux fois la confirmation de la visite chez Jeanne")
    public void deuxFois() {
        UUID client = UUID.randomUUID();
        synchroniser(List.of(confirmation(client, CHEZ_JEANNE)));
        List<VueResultat> premiers = resultats;
        synchroniser(List.of(confirmation(client, CHEZ_JEANNE)));
        resultats = List.of(premiers.getFirst(), resultats.getFirst());
    }

    @Quand("l'intervenante synchronise la confirmation de la visite chez Jeanne")
    public void confirme() {
        synchroniser(List.of(confirmation(UUID.randomUUID(), CHEZ_JEANNE)));
    }

    @Quand("l'intervenante synchronise la confirmation de la visite chez Jeanne avec le service {string}, le lieu "
            + "{string} et {int} tâches réalisées")
    public void confirmeAvecPrecisions(String service, String lieu, int taches) {
        CommandeDeSaisie simple = confirmation(UUID.randomUUID(), CHEZ_JEANNE);
        SaisieDeConfirmation base = simple.confirmation();
        List<UUID> cochees = java.util.stream.IntStream.range(0, taches).mapToObj(rang -> new UUID(9, rang)).toList();
        synchroniser(List.of(new CommandeDeSaisie(simple.operation(), new SaisieDeConfirmation(base.statut(),
                base.debut(), base.fin(), base.dureeMinutes(), null, null, null, service(service), lieu, cochees),
                null)));
    }

    @Quand("l'intervenante synchronise la confirmation de la visite chez Jeanne en mode de réalisation {string}")
    public void confirmeEnMode(String mode) {
        CommandeDeSaisie simple = confirmation(UUID.randomUUID(), CHEZ_JEANNE);
        SaisieDeConfirmation base = simple.confirmation();
        synchroniser(List.of(new CommandeDeSaisie(simple.operation(), new SaisieDeConfirmation(base.statut(),
                base.debut(), base.fin(), base.dureeMinutes(), null, null, null, null, null, List.of(),
                service(mode)), null)));
    }

    @Alors("les services rendus reçoivent le mode de réalisation {string}")
    public void modeRecu(String mode) {
        assertThat(resultats.getFirst().issue().name()).isEqualTo("APPLIQUEE");
        assertThat(derniereRejouee.modeDeRealisation()).isEqualTo(service(mode));
    }

    private static UUID service(String libelle) {
        return UUID.nameUUIDFromBytes(libelle.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Quand("l'intervenante synchronise une confirmation d'une visite qui n'est pas la sienne")
    public void pasLaSienne() {
        synchroniser(List.of(confirmation(UUID.randomUUID(), UUID.randomUUID())));
    }

    @Quand("l'intervenante réemploie son identifiant pour une autre visite")
    public void reemploie() {
        synchroniser(List.of(confirmation(identifiantDeJeanne, CHEZ_PAUL)));
    }

    @Alors("le paquet compte {int} visites et le seul dossier de {string}")
    public void paquetMinimise(int visites, String nom) {
        assertThat(paquet.visites()).hasSize(visites);
        assertThat(paquet.dossiers()).singleElement().satisfies(dossier -> assertThat(dossier.nom()).isEqualTo(nom));
    }

    @Alors("la tournée est refusée")
    public void tourneeRefusee() {
        assertThat(refus).isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.AccesRefuse.class);
    }

    @Alors("la première issue est {string} et la seconde est déjà reçue")
    public void premiereEtSeconde(String issue) {
        assertThat(resultats.getFirst().issue().name()).isEqualTo(issue);
        assertThat(resultats.get(1).dejaRecue()).isTrue();
    }

    @Alors("la confirmation a été rejouée {int} fois")
    public void rejouee(int fois) {
        assertThat(confirmationsRejouees).isEqualTo(fois);
    }

    @Alors("l'issue est {string} avec une tâche de réconciliation et la saisie conservée")
    public void conflit(String issue) {
        VueResultat resultat = resultats.getFirst();
        assertThat(resultat.issue().name()).isEqualTo(issue);
        assertThat(resultat.tache()).isNotNull();
        assertThat(taches).singleElement().asString().contains("réconcilier");
        assertThat(journal.get(resultat.identifiantClient()).issue().contenu()).isPresent();
        assertThat(confirmationsRejouees).isZero();
    }

    @Alors("l'issue est {string} sans rien de conservé")
    public void refusee(String issue) {
        VueResultat resultat = resultats.getFirst();
        assertThat(resultat.issue().name()).isEqualTo(issue);
        assertThat(journal.get(resultat.identifiantClient()).issue().contenu()).isEmpty();
        assertThat(taches).isEmpty();
    }

    @Alors("les services rendus reçoivent le service {string}, le lieu {string} et {int} tâches réalisées")
    public void precisionsRecues(String service, String lieu, int taches) {
        assertThat(resultats.getFirst().issue().name()).isEqualTo("APPLIQUEE");
        assertThat(derniereRejouee.service()).isEqualTo(service(service));
        assertThat(derniereRejouee.lieu()).isEqualTo(lieu);
        assertThat(derniereRejouee.taches()).hasSize(taches).doesNotHaveDuplicates();
    }

    @Alors("les services rendus ne reçoivent ni service, ni lieu, ni tâche")
    public void sansPrecisions() {
        assertThat(resultats.getFirst().issue().name()).isEqualTo("APPLIQUEE");
        assertThat(derniereRejouee.service()).isNull();
        assertThat(derniereRejouee.lieu()).isNull();
        assertThat(derniereRejouee.taches()).isEmpty();
    }

    @Alors("le lot est refusé et rien n'est rejoué de plus")
    public void lotRefuse() {
        assertThat(refus).isInstanceOf(ca.vinaitsolution.telesoin.application.tournee.IdentifiantClientDejaEmploye.class);
        assertThat(confirmationsRejouees).isEqualTo(1);
    }
}
