package ca.vinaitsolution.telesoin.application.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.LotICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Étapes de « Transmission à I-CLSC » (US-409, CE-08 et CE-09), avec des doubles en mémoire (ADR-0064). */
public class EtapesDeLaTransmissionICLSC {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T07:30:00Z");

    private final List<FaitICLSC> faits = new ArrayList<>();
    private final Map<String, UUID> reserves = new HashMap<>();
    private final Map<String, byte[]> deposes = new LinkedHashMap<>();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private boolean injoignable;
    private String identifiant;
    private TransmettreAICLSC.Bilan bilan;
    private final TransmettreAICLSC transmettre = new TransmettreAICLSC(new TransmettreAICLSC.Sorties(
            new SourcesICLSC() {
                @Override
                public List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite) {
                    return faits.stream().filter(fait -> !reserves.containsKey(fait.cle())).toList();
                }

                @Override
                public void reserver(LotICLSC lot, UUID message) {
                    lot.faits().forEach(fait -> reserves.put(fait.cle(), message));
                }
            }, depot(), journal, new InterfacesEnMemoire.Chiffrement()), new ContinuiteEnMemoire.Transaction(),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC), UUID::randomUUID);

    private DepotDeFichiers depot() {
        return (nom, contenu) -> {
            if (injoignable) {
                throw new IllegalStateException("serveur injoignable");
            }
            deposes.put(nom, contenu);
        };
    }

    @Etantdonné("Louise, qui porte l'identifiant I-CLSC {string}")
    public void louise(String iclsc) {
        identifiant = iclsc;
    }

    @Etantdonné("l'ouverture d'une demande et une intervention réalisée de Louise")
    public void faits() {
        faits.add(new FaitICLSC("DEM-EVT:1", FaitICLSC.Nature.OUVERTURE, identifiant, UUID.randomUUID(),
                MAINTENANT.minusSeconds(86_400), "SOINS_INFIRMIERS", "NOUVELLE"));
        faits.add(new FaitICLSC("SRV-VER:1", FaitICLSC.Nature.INTERVENTION, identifiant, UUID.randomUUID(),
                MAINTENANT.minusSeconds(3600), "SOINS_INFIRMIERS", "REALISE:45"));
    }

    @Etantdonné("le serveur de dépôt injoignable")
    public void injoignable() {
        injoignable = true;
    }

    @Quand("la transmission à I-CLSC passe")
    public void passe() {
        bilan = transmettre.executer(ICI);
    }

    @Quand("le serveur de dépôt revient et la transmission à I-CLSC passe")
    public void revient() {
        injoignable = false;
        passe();
    }

    @Alors("un lot TSI1 déposé porte {int} faits sous {string}")
    public void lotDepose(int nombre, String iclsc) {
        assertThat(deposes).hasSize(1);
        String contenu = new String(deposes.values().iterator().next(), StandardCharsets.UTF_8);
        assertThat(contenu).startsWith("EN|TSI1|").contains("FIN|" + nombre + "|");
        assertThat(contenu.lines().filter(ligne -> ligne.startsWith("FA|")))
                .hasSize(nombre).allMatch(ligne -> ligne.contains("|" + iclsc + "|"));
    }

    @Alors("le lot est {string} au journal d'interface")
    public void statut(String statut) {
        assertThat(journal.messages.values()).singleElement()
                .extracting(lot -> lot.statut().name()).isEqualTo(statut);
    }

    @Alors("un second passage ne dépose rien")
    public void secondPassage() {
        passe();
        assertThat(bilan).isEqualTo(new TransmettreAICLSC.Bilan(0, 0));
        assertThat(deposes).hasSize(1);
        assertThat(journal.messages.values()).extracting(MessageDInterface::flux).containsExactly("iclsc");
    }
}
