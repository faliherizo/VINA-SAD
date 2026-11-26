package ca.vinaitsolution.telesoin.application.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.EchangesDInterfaceAuJournal;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Étapes des échanges d'interface versés au journal d'utilisation (US-521, Devis 16.13, ADR-0135). */
public class EtapesDesEchangesAuJournal {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant RECU = Instant.parse("2027-03-02T15:00:00Z");

    private final InterfacesEnMemoire.Messages journalDInterface = new InterfacesEnMemoire.Messages();
    private final DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();
    private boolean regle;

    @Etantdonné("l'établissement garde le réglage par défaut des échanges d'interface")
    public void parDefaut() {
        regle = true;
    }

    @Etantdonné("l'établissement a éteint le versement des échanges d'interface au journal d'utilisation")
    public void eteint() {
        regle = false;
    }

    @Quand("un message HL7 {string} du système {string} est reçu et traité")
    public void recevoir(String controle, String source) {
        new EchangesDInterfaceAuJournal(journalDInterface, journal, etablissement -> regle, UUID::randomUUID)
                .consigner(new MessageDInterface(UUID.randomUUID(), ICI, "ADT-SIC", DirectionDeMessage.ENTRANT,
                        new MessageDInterface.Provenance(source, "ADT^A03", controle, "2.5", Optional.empty()), RECU,
                        "empreinte", List.of(MessageDInterface.Traitement.traite("Congé versé", "systeme", RECU))),
                        new byte[] {1});
    }

    @Alors("le journal d'interface compte {int} message")
    public void auJournalDInterface(int nombre) {
        assertThat(journalDInterface.messages).hasSize(nombre);
    }

    @Alors("le journal d'utilisation compte {int} échange d'interface citant {string}, sans usager ni contenu")
    public void auJournalDUtilisation(int nombre, String controle) {
        assertThat(journal.contenu.stream().filter(entree -> entree.acte() == ActeJournalise.CONSIGNER_UN_ECHANGE_D_INTERFACE
                && entree.precision().contains("n° " + controle) && entree.usagerConcerne() == null
                && !entree.precision().contains("Congé"))).hasSize(nombre);
    }
}
