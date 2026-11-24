package ca.vinaitsolution.telesoin.domain.bdd.donnees;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.donnees.FormeDeLArchive;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.Optional;

/** Étapes de l'archive chiffrée pour la clé publique du destinataire (critères 20.2, 22.1, 22.3; US-435, ADR-0083). */
public class EtapesDeLArchiveChiffree {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");
    private static final String ARMURE = "-----BEGIN PGP PUBLIC KEY BLOCK-----";

    private Optional<CleEnregistree> enVigueur = Optional.empty();
    private FormeDeLArchive annoncee;
    private CleDuDestinataire presentee;
    private RegleMetierViolee refus;

    private static CleEnregistree enregistree(String algorithme, int bits, String empreinte) {
        return new CleEnregistree(ICI, new CleDuDestinataire(new EmpreinteDeCle(empreinte),
                AlgorithmeDeLaCle.valueOf(algorithme), bits, ARMURE), "admin.sq-cn", MIDI);
    }

    @Etantdonné("aucune clé du destinataire enregistrée")
    public void aucuneCle() {
        enVigueur = Optional.empty();
    }

    @Etantdonné("une clé du destinataire {word} de {int} bits d'empreinte {string}")
    public void uneCle(String algorithme, int bits, String empreinte) {
        enVigueur = Optional.of(enregistree(algorithme, bits, empreinte));
    }

    @Et("l'archive est annoncée")
    public void annoncer() {
        annoncee = FormeDeLArchive.de(enVigueur);
    }

    @Quand("une clé {word} de {int} bits d'empreinte {string} la remplace")
    public void remplacer(String algorithme, int bits, String empreinte) {
        enVigueur = Optional.of(enregistree(algorithme, bits, empreinte));
    }

    @Quand("on présente une clé du destinataire {word} de {int} bits")
    public void presenter(String algorithme, int bits) {
        try {
            presentee = new CleDuDestinataire(new EmpreinteDeCle("A".repeat(40)), AlgorithmeDeLaCle.valueOf(algorithme),
                    bits, ARMURE);
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Alors("l'archive annoncée est en clair")
    public void enClair() {
        assertThat(FormeDeLArchive.de(enVigueur).estChiffree()).isFalse();
    }

    @Alors("l'archive annoncée est chiffrée pour {string}")
    public void chiffreePour(String empreinte) {
        assertThat(FormeDeLArchive.de(enVigueur).destinataireEventuel()).contains(new EmpreinteDeCle(empreinte));
    }

    @Alors("la clé est acceptée")
    public void acceptee() {
        assertThat(refus).isNull();
        assertThat(presentee).isNotNull();
    }

    @Alors("la clé est refusée parce que {string}")
    public void refusee(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }

    @Alors("l'écriture de l'archive annoncée est refusée parce que {string}")
    public void ecritureRefusee(String raison) {
        try {
            FormeDeLArchive.de(enVigueur).exigerLaMemeQue(annoncee);
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }
}
