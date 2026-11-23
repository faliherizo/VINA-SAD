package ca.vinaitsolution.telesoin.application.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAuDci;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.NoteATransmettre;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de « Versement des notes au DCI » (US-409, CE-10 et CE-11), avec des doubles en mémoire (ADR-0066). */
public class EtapesDuVersementAuDci {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final String NAM = "TREL48531216";

    private final List<NoteATransmettre> notes = new ArrayList<>();
    private final Set<UUID> reservees = new HashSet<>();
    private final List<String> emis = new ArrayList<>();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private String accuse;
    private TransmettreAuDci.Bilan bilan;
    private final TransmettreAuDci verser = new TransmettreAuDci(new TransmettreAuDci.Sorties(new SourcesDCI() {
        @Override
        public List<NoteATransmettre> enAttente(IdentifiantEtablissement etablissement, int limite) {
            return notes.stream().filter(note -> !reservees.contains(note.note())).toList();
        }

        @Override
        public void reserver(IdentifiantEtablissement etablissement, UUID note, UUID message) {
            reservees.add(note);
        }
    }, message -> {
        emis.add(message);
        return accuse;
    }, journal, new InterfacesEnMemoire.Chiffrement(), UUID::randomUUID), new ContinuiteEnMemoire.Transaction(),
            etablissement -> ZoneId.of("America/Toronto"), Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    @Etantdonné("une note d'intervention consignée pour Louise")
    public void note() {
        notes.add(new NoteATransmettre(UUID.randomUUID(), Optional.empty(), "VISITE", "Plaie propre", 45, "inf.roy",
                MAINTENANT.minusSeconds(3600), new NumeroAssuranceMaladie(NAM), "Tremblay", "Louise",
                LocalDate.of(1948, 3, 12)));
    }

    @Quand("le versement au DCI passe, le DCI acceptant")
    public void accepte() {
        accuse = "MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AA|1\r";
        bilan = verser.executer(ICI);
    }

    @Quand("le versement au DCI passe, le DCI refusant pour {string}")
    public void refuse(String explication) {
        accuse = "MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AE|1\rERR|||207|E||||" + explication + "\r";
        bilan = verser.executer(ICI);
    }

    @Alors("un message {string} porte la note sous le NAM de Louise")
    public void message(String type) {
        assertThat(emis).singleElement().satisfies(message -> {
            assertThat(MessageHl7.analyser(message).entete().typeEtEvenement()).isEqualTo(type);
            assertThat(message).contains(NAM + "^^^RAMQ^JHN");
        });
    }

    @Alors("le versement est {string} au journal d'interface")
    public void statut(String statut) {
        assertThat(journal.messages.values()).singleElement().extracting(lot -> lot.statut().name()).isEqualTo(statut);
    }

    @Alors("le versement est {string} au journal d'interface, avec {string}")
    public void statutAvec(String statut, String explication) {
        statut(statut);
        assertThat(journal.messages.values().iterator().next().dernier().description()).contains(explication);
    }

    @Alors("un second versement n'émet rien")
    public void second() {
        bilan = verser.executer(ICI);
        assertThat(bilan).isEqualTo(new TransmettreAuDci.Bilan(0, 0));
        assertThat(emis).hasSize(1);
        assertThat(journal.messages.values()).extracting(MessageDInterface::flux).containsExactly("dci");
    }
}
