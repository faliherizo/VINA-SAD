package ca.vinaitsolution.telesoin.domain.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.NoteSigneeHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.UUID;

/** Étapes de la note signée hors ligne (addenda 1 Q24, US-555, ADR-0171). */
public class EtapesDeLaNoteSigneeHorsLigne {

    private static final String TEXTE = "Bain donné, peau intacte.";
    private static final String SIGNATAIRE = "inf.tremblay";
    private static final UUID TYPE = UUID.randomUUID();

    private UUID occurrence;
    private Instant intervention;
    private String texteEnvoye;
    private SignatureHorsLigne signature;
    private AttestationDeSignatureHorsLigne attestation;
    private RegleMetierViolee refus;

    @Etantdonné("l'intervention de Louise le 20 novembre 2026 à 14 h UTC, documentée par inf.tremblay")
    public void intervention() {
        occurrence = UUID.randomUUID();
        intervention = Instant.parse("2026-11-20T14:00:00Z");
        texteEnvoye = TEXTE;
    }

    @Etantdonné("la note signée sur l'appareil à {string}")
    public void signee(String signeeA) {
        Instant instant = Instant.parse(signeeA);
        String empreinte = EmpreinteDuContenu.de(note(TEXTE, SignatureHorsLigne.de(SIGNATAIRE, instant,
                "0".repeat(64))).contenuCanonique()).hex();
        signature = SignatureHorsLigne.de(SIGNATAIRE, instant, empreinte);
    }

    @Etantdonné("la note signée sur l'appareil à {string} avec une empreinte tronquée")
    public void tronquee(String signeeA) {
        signee(signeeA);
        String tronquee = signature.empreinte().hex().substring(0, 40);
        signature = null;
        try {
            signature = SignatureHorsLigne.de(SIGNATAIRE, Instant.parse(signeeA), tronquee);
        } catch (RegleMetierViolee mauvaise) {
            refus = mauvaise;
        }
    }

    @Etantdonné("le texte de la note modifié ensuite en {string}")
    public void modifie(String texte) {
        texteEnvoye = texte;
    }

    @Quand("{string} la transmet à {string}")
    public void transmet(String expediteur, String recueA) {
        if (signature == null) {
            return;
        }
        Instant reception = Instant.parse(recueA);
        try {
            note(texteEnvoye, signature).exigerIntegre(expediteur, reception);
            attestation = new AttestationDeSignatureHorsLigne(UUID.randomUUID(), new IdentifiantEtablissement("SQ-CN"),
                    new IdentifiantUsager(new UUID(5, 5)), UUID.randomUUID(), UUID.randomUUID(), signature, reception);
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Alors("la note est reçue")
    public void recue() {
        assertThat(refus).isNull();
        assertThat(attestation).isNotNull();
    }

    @Alors("la note est refusée parce que {string}")
    public void refusee(String raison) {
        assertThat(attestation).isNull();
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(raison);
        assertThat(refus.motif()).as("un refus sous sa clé, traduit").isPresent();
    }

    @Alors("l'attestation dit signée à {string} selon l'appareil et reçue à {string}")
    public void deuxInstants(String signeeA, String recueA) {
        assertThat(attestation.signature().signeeA()).isEqualTo(Instant.parse(signeeA));
        assertThat(attestation.recueA()).isEqualTo(Instant.parse(recueA));
        assertThat(attestation.signature().signataire()).isEqualTo(SIGNATAIRE);
    }

    @Alors("le délai de transmission est de {int} heures")
    public void delai(int heures) {
        assertThat(attestation.delaiDeTransmission().toHours()).isEqualTo(heures);
    }

    private NoteSigneeHorsLigne note(String texte, SignatureHorsLigne signee) {
        return new NoteSigneeHorsLigne(occurrence, TYPE, 45, intervention, texte, signee);
    }
}
