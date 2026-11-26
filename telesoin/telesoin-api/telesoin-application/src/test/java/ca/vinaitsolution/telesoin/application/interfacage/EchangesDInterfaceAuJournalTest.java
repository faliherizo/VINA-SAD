package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Échanges d'interface versés aussi au journal d'utilisation (Devis 16.13 et 18.13, ADR-0135)")
class EchangesDInterfaceAuJournalTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant RECU = Instant.parse("2027-03-02T15:00:00Z");

    private final InterfacesEnMemoire.Messages journalDInterface = new InterfacesEnMemoire.Messages();
    private final DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();
    private final Set<IdentifiantEtablissement> qui = new HashSet<>(Set.of(ICI));
    private EchangesDInterfaceAuJournal echanges;

    @BeforeEach
    void preparer() {
        AtomicLong compteur = new AtomicLong();
        echanges = new EchangesDInterfaceAuJournal(journalDInterface, journal, qui::contains,
                () -> new UUID(0xE1, compteur.incrementAndGet()));
    }

    private static MessageDInterface message(IdentifiantEtablissement etablissement, String controle,
                                             MessageDInterface.Traitement traitement) {
        return new MessageDInterface(UUID.randomUUID(), etablissement, "ADT-SIC", DirectionDeMessage.ENTRANT,
                new MessageDInterface.Provenance("SIC", "ADT^A03", controle, "2.5", Optional.empty()), RECU,
                "empreinte", List.of(traitement));
    }

    private static MessageDInterface.Traitement traite(String par) {
        return MessageDInterface.Traitement.traite("Congé de l'usager versé : Tremblay Louise", par, RECU);
    }

    @Test
    @DisplayName("un message consigné est versé au journal d'utilisation par ses références, sans contenu ni usager")
    void consigne() {
        MessageDInterface message = message(ICI, "MSG-0001", traite("systeme"));

        assertThat(echanges.consigner(message, new byte[] {1})).isTrue();

        assertThat(journalDInterface.messages).containsKey(message.identifiant());
        assertThat(journal.contenu).singleElement().satisfies(entree -> {
            assertThat(entree.acte()).isEqualTo(ActeJournalise.CONSIGNER_UN_ECHANGE_D_INTERFACE);
            assertThat(entree.etablissement()).isEqualTo(ICI);
            assertThat(entree.auteur()).isEqualTo("systeme");
            assertThat(entree.usagerConcerne()).isNull();
            assertThat(entree.survenuA()).isEqualTo(RECU);
            assertThat(entree.precision()).isEqualTo("Flux ADT-SIC, ENTRANT, source SIC, n° MSG-0001, TRAITE, message "
                    + message.identifiant()).doesNotContain("Tremblay");
        });
    }

    @Test
    @DisplayName("un doublon n'est pas un second échange consigné; une reprise l'est, à son auteur")
    void doublonEtReprise() {
        MessageDInterface premier = message(ICI, "MSG-0002",
                new MessageDInterface.Traitement(StatutDeMessage.EN_ERREUR,
                        ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse.AE, Optional.empty(), "PID",
                        "Usager inconnu", "systeme", RECU));
        echanges.consigner(premier, new byte[] {1});
        journalDInterface.course = true;
        assertThat(echanges.consigner(premier, new byte[] {1})).as("perdant de la course : doublon").isFalse();
        journalDInterface.course = false;
        assertThat(journal.contenu).hasSize(1);

        echanges.ajouter(premier.reprendre(traite("pilote")));

        assertThat(journal.contenu).hasSize(2);
        assertThat(journal.contenu.getLast()).satisfies(entree -> {
            assertThat(entree.auteur()).isEqualTo("pilote");
            assertThat(entree.precision()).contains("TRAITE");
        });
    }

    @Test
    @DisplayName("l'établissement qui ne le règle pas garde ses échanges au seul journal d'interface")
    void reglageEteint() {
        echanges.consigner(message(VOISIN, "MSG-0003", traite("systeme")), new byte[] {1});

        assertThat(journalDInterface.messages).hasSize(1);
        assertThat(journal.contenu).isEmpty();
    }

    @Test
    @DisplayName("une panne du journal d'utilisation ne défait pas l'échange")
    void journalEnPanne() {
        DepotJournal indisponible = (DepotJournal) java.lang.reflect.Proxy.newProxyInstance(
                DepotJournal.class.getClassLoader(), new Class<?>[] {DepotJournal.class}, (proxy, methode, arguments) -> {
                    throw new IllegalStateException("journal indisponible");
                });
        EchangesDInterfaceAuJournal enPanne = new EchangesDInterfaceAuJournal(journalDInterface, indisponible,
                etablissement -> true, UUID::randomUUID);

        assertThat(enPanne.consigner(message(ICI, "MSG-0004", traite("systeme")), new byte[] {1})).isTrue();
        assertThat(journalDInterface.messages).hasSize(1);
    }

    @Test
    @DisplayName("une référence trop longue est tronquée à la colonne qui la reçoit")
    void precisionTronquee() {
        MessageDInterface long_ = message(ICI, "N".repeat(300), traite("systeme"));

        assertThat(EchangesDInterfaceAuJournal.precision(long_, long_.dernier()))
                .hasSize(EntreeJournal.PRECISION_MAXIMALE);
    }

    @Test
    @DisplayName("les lectures passent au journal d'interface")
    void lectures() {
        MessageDInterface message = message(ICI, "MSG-0005", traite("systeme"));
        echanges.consigner(message, new byte[] {7});
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ICI);

        assertThat(echanges.parIdentifiant(contexte, message.identifiant())).contains(message);
        assertThat(echanges.parProvenance(contexte, "ADT-SIC", "SIC", "MSG-0005")).contains(message);
        assertThat(echanges.contenu(contexte, message.identifiant())).containsExactly(7);
        assertThat(echanges.rechercher(contexte, new DepotMessagesDInterface.Recherche(Optional.empty(),
                Optional.empty(), RECU.minusSeconds(60), RECU.plusSeconds(60), 10))).containsExactly(message);
        assertThat(echanges.bilan(contexte, RECU.minusSeconds(60), RECU.plusSeconds(60)))
                .isEqualTo(journalDInterface.bilan(contexte, RECU.minusSeconds(60), RECU.plusSeconds(60)));
    }
}
