package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.usager.OuvrirLeDossierEnContexte;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.NoteATransmettre;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Versement des notes au DCI et appel contextuel (critère 19.10, ADR-0066). */
@DisplayName("Versement au DCI et appel contextuel (ADR-0066)")
class TransmettreAuDciTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final NumeroAssuranceMaladie NAM = new NumeroAssuranceMaladie("TREL48531216");

    private final List<NoteATransmettre> notes = new ArrayList<>();
    private final Set<UUID> reservees = new HashSet<>();
    private final List<String> emis = new ArrayList<>();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private Function<String, String> dci = message -> "MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AA|1\r";
    private TransmettreAuDci transmettre;

    @BeforeEach
    void preparer() {
        AtomicLong suite = new AtomicLong();
        SourcesDCI sources = new SourcesDCI() {
            @Override
            public List<NoteATransmettre> enAttente(IdentifiantEtablissement etablissement, int limite) {
                return notes.stream().filter(note -> !reservees.contains(note.note())).toList();
            }

            @Override
            public void reserver(IdentifiantEtablissement etablissement, UUID note, UUID message) {
                reservees.add(note);
            }
        };
        EmetteurHl7 emetteur = message -> {
            emis.add(message);
            return dci.apply(message);
        };
        transmettre = new TransmettreAuDci(new TransmettreAuDci.Sorties(sources, emetteur, journal,
                new InterfacesEnMemoire.Chiffrement(), () -> new UUID(0xDC, suite.incrementAndGet())),
                new ContinuiteEnMemoire.Transaction(), etablissement -> ZoneId.of("America/Toronto"),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private void note(Optional<UUID> rectifiee) {
        notes.add(new NoteATransmettre(UUID.randomUUID(), rectifiee, "VISITE", "Plaie propre", 45, "inf.roy",
                MAINTENANT.minusSeconds(3600), NAM, "Tremblay", "Louise", LocalDate.of(1948, 3, 12)));
    }

    @Test
    @DisplayName("chaque note part une fois en MDM; l'accusé AA la dit versée; un second passage n'émet rien")
    void verser() {
        note(Optional.empty());
        note(Optional.of(UUID.randomUUID()));
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAuDci.Bilan(2, 0));
        assertThat(emis).extracting(message -> MessageHl7.analyser(message).entete().typeEtEvenement())
                .containsExactly("MDM^T02", "MDM^T10");
        assertThat(journal.messages.values()).allSatisfy(message -> {
            assertThat(message.statut()).isEqualTo(StatutDeMessage.TRAITE);
            assertThat(message.flux()).isEqualTo("dci");
        });
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAuDci.Bilan(0, 0));
        assertThat(emis).hasSize(2);
    }

    @Test
    @DisplayName("un refus du DCI ou un DCI injoignable laissent la note en erreur; elle est réémise au passage suivant")
    void refusEtReprise() {
        note(Optional.empty());
        dci = message -> "MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AE|1\rERR|||207|E||||Usager inconnu au DCI\r";
        transmettre.executer(ICI);
        MessageDInterface refusee = journal.messages.values().iterator().next();
        assertThat(refusee.statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        assertThat(refusee.dernier().description()).contains("Usager inconnu au DCI");
        dci = message -> {
            throw new IllegalStateException("injoignable");
        };
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAuDci.Bilan(0, 1));
        assertThat(journal.messages.get(refusee.identifiant()).dernier().description()).contains("Émission impossible");
        dci = message -> "MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AA|1\r";
        transmettre.executer(ICI);
        assertThat(journal.messages.get(refusee.identifiant()).statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(emis).hasSize(3).allMatch(message -> message.equals(emis.getFirst()));
    }

    @Test
    @DisplayName("une note déjà consignée arrête le passage avant toute émission")
    void dejaConsignee() {
        note(Optional.empty());
        journal.course = true;
        assertThatThrownBy(() -> transmettre.executer(ICI)).isInstanceOf(IllegalStateException.class);
        assertThat(emis).isEmpty();
    }

    @Test
    @DisplayName("l'appel contextuel ouvre le dossier désigné par son NAM, sous la permission de la personne")
    void appelContextuel() {
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager louise = Usager.inscrire(ICI, new Usager.Identite(NAM, "Tremblay", "Louise", LocalDate.of(1948, 3, 12),
                null, null), SourceUsager.DOSSIER_CLINIQUE, MAINTENANT, "essai");
        usagers.enregistrer(louise);
        OuvrirLeDossierEnContexte ouvrir = new OuvrirLeDossierEnContexte(usagers);
        ContexteAutorisation intervenante = new ContexteAutorisation("inf.roy", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
        assertThat(ouvrir.ouvrir(intervenante, "TREL48531216")).isEqualTo(louise.identifiant().valeur().toString());
        assertThatThrownBy(() -> ouvrir.ouvrir(intervenante, "GAGP48531216")).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> ouvrir.ouvrir(intervenante, "pas-un-nam")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> ouvrir.ouvrir(new ContexteAutorisation("x", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_PARC)), "TREL48531216")).isInstanceOf(AccesRefuse.class);
    }
}
