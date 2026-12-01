package ca.vinaitsolution.telesoin.application.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.GabaritHl7ICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Statistiques à I-CLSC en HL7 v2.x vers Mirth, repli par fichier » (US-554, CE-01 à CE-04), avec des
 * doubles en mémoire : l'engin Mirth et le serveur de fichiers sont simulés, aucun système réel n'est joint.
 */
public class EtapesDeLaTransmissionICLSC {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T07:30:00Z");

    private final List<FaitICLSC> faits = new ArrayList<>();
    private final Map<String, String> reserves = new HashMap<>();
    private final Map<String, byte[]> deposes = new LinkedHashMap<>();
    private final List<String> recusParLEngin = new ArrayList<>();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private Optional<CodeDAccuse> accuse = Optional.of(CodeDAccuse.AA);
    private boolean depotInjoignable;
    private String identifiant;
    private TransmettreAICLSC.Bilan bilan;
    private final TransmettreAICLSC transmettre = new TransmettreAICLSC(new TransmettreAICLSC.Sorties(
            new SourcesICLSC() {
                @Override
                public List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite) {
                    return faits.stream().filter(fait -> !reserves.containsKey(fait.cle())).toList();
                }

                @Override
                public void reserver(IdentifiantEtablissement etablissement, FaitICLSC fait, String controle,
                                     UUID message) {
                    reserves.put(fait.cle(), controle);
                }
            }, engin(), depot(), journal, new InterfacesEnMemoire.Chiffrement()), new TransmettreAICLSC.Reglage(
            GabaritHl7ICLSC.hypotheseParDefaut(), etablissement -> ZoneId.of("America/Toronto"), UUID::randomUUID),
            new ContinuiteEnMemoire.Transaction(), Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private EmetteurHl7 engin() {
        return message -> {
            CodeDAccuse code = accuse.orElseThrow(() -> new IllegalStateException("engin muet"));
            recusParLEngin.add(message);
            return "MSH|^~\\&|MIRTH|ICLSC|TELESOIN|SQ-CN|20270302||ACK|A1|P|2.5\rMSA|" + code + "|"
                    + MessageHl7.analyser(message).exiger("MSH").champ(10) + "|FT1-7 inconnu\r";
        };
    }

    private DepotDeFichiers depot() {
        return (nom, contenu) -> {
            if (depotInjoignable) {
                throw new IllegalStateException("serveur injoignable");
            }
            deposes.put(nom, contenu);
        };
    }

    @Etantdonné("Louise, qui porte l'identifiant I-CLSC {string}")
    public void louise(String iclsc) {
        identifiant = iclsc;
    }

    @Etantdonné("une intervention directe réalisée de Louise par {string}, et sa correction approuvée")
    public void faits(String intervenant) {
        UUID rendu = UUID.randomUUID();
        FaitICLSC.Prestation prestation = new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.DIRECTE, intervenant,
                "REALISE", 45);
        faits.add(new FaitICLSC("SRV-VER:1", FaitICLSC.Nature.INTERVENTION, identifiant, rendu,
                MAINTENANT.minusSeconds(86_400), "SOINS_INFIRMIERS", prestation));
        faits.add(new FaitICLSC("SRV-VER:2", FaitICLSC.Nature.CORRECTION, identifiant, rendu,
                MAINTENANT.minusSeconds(86_400), "SOINS_INFIRMIERS", prestation));
    }

    @Etantdonné("l'engin d'intégration muet")
    public void enginMuet() {
        accuse = Optional.empty();
    }

    @Etantdonné("l'engin d'intégration qui refuse en {string}")
    public void enginQuiRefuse(String code) {
        accuse = Optional.of(CodeDAccuse.valueOf(code));
    }

    @Etantdonné("le serveur de fichiers injoignable")
    public void depotInjoignable() {
        depotInjoignable = true;
    }

    @Quand("la transmission à I-CLSC passe")
    public void passe() {
        bilan = transmettre.executer(ICI);
    }

    @Quand("l'engin revient et la transmission à I-CLSC passe")
    public void revient() {
        accuse = Optional.of(CodeDAccuse.AA);
        passe();
    }

    @Alors("l'engin a reçu {int} messages {string} en version {string} sous {string}")
    public void recus(int nombre, String type, String version, String iclsc) {
        assertThat(recusParLEngin).hasSize(nombre).allSatisfy(texte -> {
            MessageHl7 message = MessageHl7.analyser(texte);
            assertThat(message.exiger("MSH").brut(9)).isEqualTo(type);
            assertThat(message.exiger("MSH").champ(12)).isEqualTo(version);
            assertThat(message.exiger("PID").champ(3)).isEqualTo(iclsc);
        });
    }

    @Alors("les transactions sont {string} puis {string}")
    public void transactions(String premiere, String seconde) {
        assertThat(recusParLEngin).extracting(texte -> MessageHl7.analyser(texte).exiger("FT1"))
                .extracting(segment -> segment.champ(6)).containsExactly(premiere, seconde);
    }

    @Alors("les messages sont {string} au journal d'interface")
    public void statut(String statut) {
        assertThat(journal.messages.values()).isNotEmpty()
                .allSatisfy(message -> assertThat(message.statut().name()).isEqualTo(statut));
    }

    @Alors("un second passage n'envoie rien")
    public void secondPassage() {
        int avant = recusParLEngin.size();
        passe();
        assertThat(bilan).isEqualTo(new TransmettreAICLSC.Bilan(0, 0, 0));
        assertThat(recusParLEngin).hasSize(avant);
    }

    @Alors("aucun fichier n'est déposé")
    public void aucunFichier() {
        assertThat(deposes).isEmpty();
    }

    @Alors("l'engin n'a reçu aucun message")
    public void aucunMessage() {
        assertThat(recusParLEngin).isEmpty();
    }

    @Alors("un fichier de lot HL7 déposé porte {int} messages")
    public void fichier(int nombre) {
        assertThat(deposes).hasSize(1);
        assertThat(deposes.keySet().iterator().next()).endsWith(".hl7");
        String contenu = new String(deposes.values().iterator().next(), StandardCharsets.UTF_8);
        assertThat(contenu).startsWith("FHS|").contains("\rBTS|" + nombre + "\r").endsWith("FTS|1\r");
        assertThat(contenu.split("\r")).filteredOn(segment -> segment.startsWith("MSH|")).hasSize(nombre);
        assertThat(bilan.parFichier()).isEqualTo(nombre);
    }
}
