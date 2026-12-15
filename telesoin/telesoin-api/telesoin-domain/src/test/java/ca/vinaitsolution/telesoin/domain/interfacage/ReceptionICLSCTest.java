package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Lots TSI1 reçus d'I-CLSC et faits proposés à l'équipe (19.8, ADR-0112). */
@DisplayName("Réception depuis I-CLSC")
class ReceptionICLSCTest {

    private static final Instant LE = Instant.parse("2027-03-01T10:00:00Z");

    private static byte[] lot(String entete, String fin, String... faits) {
        StringBuilder corps = new StringBuilder();
        for (String fait : faits) {
            corps.append(fait).append('\n');
        }
        String empreinte = LotRecuDICLSC.empreinte("SHA-256", corps.toString());
        return (entete + "\n" + corps + (fin == null ? "FIN|" + faits.length + "|" + empreinte : fin) + "\n")
                .getBytes(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("un algorithme d'empreinte absent est une erreur de la plateforme, non un lot fautif")
    void algorithmeAbsent() {
        assertThat(LotRecuDICLSC.FORMAT).isEqualTo("TSI1");
        assertThatThrownBy(() -> LotRecuDICLSC.empreinte("SHA-0", "x")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SHA-0");
    }

    @Test
    @DisplayName("un lot se lit; une ligne fautive est refusée seule, avec son numéro et sa raison")
    void lire() {
        LotRecuDICLSC lu = LotRecuDICLSC.lire(lot("EN|TSI1|CN|L-1|2027-03-01T10:00:00Z|6", null,
                "FA|DEMANDE|K1|I-77|D-1|2027-02-28T14:00:00Z|SAD|OUVERTE",
                "FA|IDENTIFIANT|K2|I-55|||| trel48531216",
                "FA|INCONNUE|K3|I-77|D|2027-02-28T14:00:00Z||",
                "FA|STATUT|K4|I-77|D|hier||",
                "FB|STATUT",
                "FB|STATUT|K5|I-77|D|2027-02-28T14:00:00Z||"));
        assertThat(lu.numero()).isEqualTo("L-1");
        assertThat(lu.etablissement()).isEqualTo("CN");
        assertThat(lu.genereLe()).isEqualTo(LE);
        assertThat(lu.faits()).extracting(FaitRecuDICLSC::cle).containsExactly("K1");
        assertThat(lu.refusees()).extracting(LotRecuDICLSC.LigneRefusee::ligne).containsExactly(3, 4, 5, 6, 7);
    }

    @Test
    @DisplayName("le destinataire se lit de l'en-tête seul, même si le reste du lot est altéré")
    void destinataire() {
        assertThat(LotRecuDICLSC.destinataire(lot("EN|TSI1|CN|L-1|illisible|9", "FIN|0|0"))).contains("CN");
    }

    @Test
    @DisplayName("un en-tête trop court ou d'un autre segment ne nomme aucun destinataire")
    void sansDestinataire() {
        for (String entete : new String[] {"", "EN|TSI1", "XX|TSI1|CN|L-1"}) {
            assertThat(LotRecuDICLSC.destinataire(entete.getBytes(StandardCharsets.UTF_8))).as(entete).isEmpty();
        }
    }

    @Test
    @DisplayName("un identifiant reçu porte un NAM valide, normalisé")
    void identifiant() {
        LotRecuDICLSC lu = LotRecuDICLSC.lire(lot("EN|TSI1|CN|L-1|2027-03-01T10:00:00Z|1", null,
                "FA|IDENTIFIANT|K2|I-55||2027-02-28T14:00:00Z||TREL48531216"));
        assertThat(lu.faits().getFirst().detail()).isEqualTo("TREL48531216");
        assertThat(FaitRecuDICLSC.Nature.IDENTIFIANT.enClair()).isEqualTo("Identifiant I-CLSC");
    }

    @Test
    @DisplayName("en-tête, nombre ou empreinte discordants : le lot est rejeté entier")
    void rejets() {
        String fait = "FA|DEMANDE|K1|I-77|D-1|2027-02-28T14:00:00Z|SAD|";
        for (byte[] rejete : new byte[][] {lot("EN|TSI2|CN|L|2027-03-01T10:00:00Z|1", null, fait),
                lot("EN|TSI1|CN||2027-03-01T10:00:00Z|1", null, fait), lot("XX|TSI1|CN|L|x|1", null, fait),
                lot("EN|TSI1|CN|L|2027-03-01T10:00:00Z", null, fait),
                lot("EN|TSI1|CN|L|2027-03-01T10:00:00Z|2", null, fait),
                lot("EN|TSI1|CN|L|2027-03-01T10:00:00Z|1", "FIN|1|0", fait),
                lot("EN|TSI1|CN|L|2027-03-01T10:00:00Z|1", "FIN|2|0", fait),
                lot("EN|TSI1|CN|L|2027-03-01T10:00:00Z|1", "FINI", fait),
                lot("EN|TSI1|CN|L|2027-03-01T10:00:00Z|1", "FAX|1|0", fait), "EN|TSI1".getBytes(StandardCharsets.UTF_8),
                lot("EN|TSI1|CN|L|maintenant|1", null, fait)}) {
            assertThatThrownBy(() -> LotRecuDICLSC.lire(rejete)).isInstanceOf(RefusHl7.class)
                    .satisfies(refus -> assertThat(((RefusHl7) refus).accuse()).isEqualTo(CodeDAccuse.AR));
        }
    }

    @Test
    @DisplayName("un fait a sa clé, sa nature, sa date et l'identifiant I-CLSC; un identifiant reçu a son NAM")
    void invariants() {
        FaitRecuDICLSC minimal = new FaitRecuDICLSC("K", FaitRecuDICLSC.Nature.STATUT, "I", null, LE, null, null);
        assertThat(minimal.objet()).isEmpty();
        assertThat(minimal.codeDeService()).isEmpty();
        assertThat(minimal.detail()).isEmpty();
        for (Object[] manque : new Object[][] {{null, FaitRecuDICLSC.Nature.STATUT, "I", LE, ""},
                {" ", FaitRecuDICLSC.Nature.STATUT, "I", LE, ""}, {"K", null, "I", LE, ""},
                {"K", FaitRecuDICLSC.Nature.STATUT, "I", null, ""}, {"K", FaitRecuDICLSC.Nature.STATUT, null, LE, ""},
                {"K", FaitRecuDICLSC.Nature.STATUT, " ", LE, ""}, {"K", FaitRecuDICLSC.Nature.IDENTIFIANT, "I", LE, " "}}) {
            assertThatThrownBy(() -> new FaitRecuDICLSC((String) manque[0], (FaitRecuDICLSC.Nature) manque[1],
                    (String) manque[2], "", (Instant) manque[3], "", (String) manque[4]))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("un fait proposé se décide une fois; écarter exige un motif")
    void decision() {
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        FaitRecuDICLSC fait = new FaitRecuDICLSC("K", FaitRecuDICLSC.Nature.STATUT, "I", "", LE, "", "");
        UUID id = UUID.randomUUID();
        FaitICLSCPropose propose = new FaitICLSCPropose(id, ici, usager, fait, id, LE, null);
        assertThat(propose.estADecider()).isTrue();
        FaitICLSCPropose accepte = propose.decider(new FaitICLSCPropose.Decision(FaitICLSCPropose.Issue.ACCEPTE, null,
                "p", LE));
        assertThat(accepte.decision().orElseThrow().motif()).isEmpty();
        assertThatThrownBy(() -> accepte.decider(new FaitICLSCPropose.Decision(FaitICLSCPropose.Issue.ACCEPTE, "",
                "p", LE))).isInstanceOf(RegleMetierViolee.class);
        for (Object[] mauvaise : new Object[][] {{null, "m", "p", LE}, {FaitICLSCPropose.Issue.ECARTE, " ", "p", LE},
                {FaitICLSCPropose.Issue.ACCEPTE, "x".repeat(501), "p", LE}, {FaitICLSCPropose.Issue.ACCEPTE, "", null, LE},
                {FaitICLSCPropose.Issue.ACCEPTE, "", " ", LE}, {FaitICLSCPropose.Issue.ACCEPTE, "", "p", null}}) {
            assertThatThrownBy(() -> new FaitICLSCPropose.Decision((FaitICLSCPropose.Issue) mauvaise[0],
                    (String) mauvaise[1], (String) mauvaise[2], (Instant) mauvaise[3]))
                    .isInstanceOf(RegleMetierViolee.class);
        }
        for (Object[] manque : new Object[][] {{null, ici, usager, fait, id, LE}, {id, null, usager, fait, id, LE},
                {id, ici, null, fait, id, LE}, {id, ici, usager, null, id, LE}, {id, ici, usager, fait, null, LE},
                {id, ici, usager, fait, id, null}}) {
            assertThatThrownBy(() -> new FaitICLSCPropose((UUID) manque[0], (IdentifiantEtablissement) manque[1],
                    (IdentifiantUsager) manque[2], (FaitRecuDICLSC) manque[3], (UUID) manque[4], (Instant) manque[5],
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
