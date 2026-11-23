package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Messages de l'index patient (19.9) et doublons d'usagers (19.7), ADR-0065. */
@DisplayName("Index patient : identités, événements et doublons")
class IndexPatientTest {

    private static final Instant LE = Instant.parse("2027-03-01T15:00:00Z");
    private static final String NAM = "TREL48531216";

    private static MessageHl7 message(String evenement, String suite) {
        return MessageHl7.analyser("MSH|^~\\&|IPM|RSS|TELESOIN|CN|20270301100000||ADT^" + evenement + "|M1|P|2.5\r"
                + suite);
    }

    private static String pid(String ipm, String nam) {
        return "PID|1||" + ipm + "^^^IPM^PI" + (nam == null ? "" : "~" + nam + "^^^RAMQ^JHN")
                + "||Tremblay^Louise||19480312|F|||||418-555-0100\r";
    }

    @Test
    @DisplayName("une identité complète : identifiants, NAM par son autorité ou son type, nom, naissance, téléphone")
    void identite() {
        IdentiteRecue lue = IdentiteRecue.lire(message("A28", pid("P-1", NAM)).exiger("PID"));
        assertThat(lue.identifiantDe("IPM")).contains("P-1");
        assertThat(lue.identifiantDe("ICLSC")).isEmpty();
        assertThat(lue.nam()).hasValueSatisfying(nam -> assertThat(nam.valeur()).isEqualTo(NAM));
        assertThat(lue.naissance()).contains(LocalDate.of(1948, 3, 12));
        assertThat(lue.telephone()).contains("418-555-0100");
        assertThat(lue.enIdentite()).hasValueSatisfying(identite -> assertThat(identite.nom()).isEqualTo("Tremblay"));
        IdentiteRecue parType = IdentiteRecue.lire(message("A28",
                "PID|1||P-1^^^IPM~" + NAM + "^^^MSSS^JHN||Tremblay^Louise||19480312\r").exiger("PID"));
        assertThat(parType.nam()).isPresent();
        assertThat(parType.telephone()).isEmpty();
    }

    @Test
    @DisplayName("sans NAM, nom, prénom ou naissance, l'identité n'est pas complète; un NAM ou une date illisibles refusent")
    void incompletOuIllisible() {
        assertThat(IdentiteRecue.lire(message("A31", pid("P-1", null)).exiger("PID")).enIdentite()).isEmpty();
        assertThat(IdentiteRecue.lire(message("A31", "PID|1||P-1^^^IPM~" + NAM + "^^^RAMQ||^Louise||19480312\r").exiger("PID"))
                .enIdentite()).isEmpty();
        assertThat(IdentiteRecue.lire(message("A31", "PID|1||P-1^^^IPM~" + NAM + "^^^RAMQ||Tremblay||19480312\r").exiger("PID"))
                .enIdentite()).isEmpty();
        assertThat(IdentiteRecue.lire(message("A31", "PID|1||P-1^^^IPM~" + NAM + "^^^RAMQ||Tremblay^Louise\r")
                .exiger("PID")).enIdentite()).isEmpty();
        assertThatThrownBy(() -> IdentiteRecue.lire(message("A31", pid("P-1", "XXXX12345678")).exiger("PID")))
                .isInstanceOf(RefusHl7.class).hasMessageContaining("NAM");
        assertThatThrownBy(() -> IdentiteRecue.lire(message("A31",
                "PID|1||P-1^^^IPM||Tremblay^Louise||1948-03\r").exiger("PID"))).isInstanceOf(RefusHl7.class)
                .hasMessageContaining("PID-7");
        assertThat(IdentiteRecue.lire(message("A31", "PID|1||P-1^^^IPM~^^^RAMQ||T^L||1948031208\r").exiger("PID"))
                .nam()).isEmpty();
    }

    @Test
    @DisplayName("chaque événement de l'index : enregistrement, changement d'identifiant, fusion, lien, déliaison")
    void evenements() {
        assertThat(EvenementDIdentite.lire(message("A28", pid("P-1", NAM))))
                .isInstanceOf(EvenementDIdentite.Enregistrement.class);
        assertThat(EvenementDIdentite.lire(message("A08", pid("P-1", NAM))))
                .isInstanceOf(EvenementDIdentite.Enregistrement.class);
        EvenementDIdentite.ChangementDIdentifiant changement = (EvenementDIdentite.ChangementDIdentifiant)
                EvenementDIdentite.lire(message("A47", pid("P-2", null) + "MRG|P-1^^^IPM\r"));
        assertThat(changement.anciens()).extracting(ReglesDesSituations.IdentifiantDuPatient::valeur)
                .containsExactly("P-1");
        assertThat(EvenementDIdentite.lire(message("A40", pid("P-2", null) + "MRG|P-1^^^IPM\r")))
                .isInstanceOf(EvenementDIdentite.Fusion.class);
        EvenementDIdentite.Lien lien = (EvenementDIdentite.Lien) EvenementDIdentite.lire(
                message("A24", pid("P-1", null) + pid("P-2", null)));
        assertThat(lien.second().identifiantDe("IPM")).contains("P-2");
        assertThat(EvenementDIdentite.lire(message("A37", pid("P-1", null) + pid("P-2", null))))
                .isInstanceOf(EvenementDIdentite.Deliaison.class);
        assertThatThrownBy(() -> EvenementDIdentite.lire(message("A40", pid("P-2", null))))
                .isInstanceOf(RefusHl7.class).hasMessageContaining("MRG");
        assertThatThrownBy(() -> EvenementDIdentite.lire(message("A40", pid("P-2", null) + "MRG|P-1\r")))
                .isInstanceOf(RefusHl7.class).hasMessageContaining("MRG-1");
        assertThatThrownBy(() -> EvenementDIdentite.lire(message("A24", pid("P-1", null))))
                .isInstanceOf(RefusHl7.class).hasMessageContaining("deux segments PID");
        assertThat(EvenementDIdentite.EVENEMENTS).contains("ADT^A40", "ADT^A47");
    }

    @Test
    @DisplayName("un flux nomme son traitement; sans traitement, les changements de situation")
    void flux() {
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        assertThat(new FluxHl7("adt", ici, Set.of("A")).traitement()).isEqualTo(FluxHl7.SITUATIONS);
        assertThat(new FluxHl7("ipm", ici, Set.of("A"), " index-patient ").traitement()).isEqualTo("index-patient");
        assertThat(new FluxHl7("adt", ici, Set.of("A"), " ").traitement()).isEqualTo(FluxHl7.SITUATIONS);
        assertThat(new FluxHl7("adt", ici, Set.of("A"), null).traitement()).isEqualTo(FluxHl7.SITUATIONS);
        assertThat(message("A28", pid("P-1", null) + pid("P-2", null)).tous("PID")).hasSize(2);
    }

    @Test
    @DisplayName("un doublon se fusionne ou s'écarte une fois, motivé; une fusion s'annule; deux dossiers distincts")
    void doublons() {
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        IdentifiantUsager a = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager b = new IdentifiantUsager(UUID.randomUUID());
        DoublonDUsagers doublon = new DoublonDUsagers(UUID.randomUUID(), ici, a, b,
                DoublonDUsagers.Origine.FUSION_A40, null, LE, null);
        assertThat(doublon.etat()).isEqualTo(DoublonDUsagers.Etat.PROPOSE);
        assertThat(doublon.message()).isEmpty();
        assertThat(doublon.concerne(b, a)).isTrue();
        assertThat(doublon.concerne(a, b)).isTrue();
        assertThat(doublon.concerne(a, a)).isFalse();
        assertThat(doublon.concerne(b, b)).isFalse();
        assertThat(doublon.concerne(new IdentifiantUsager(UUID.randomUUID()), a)).isFalse();
        assertThat(doublon.concerne(b, new IdentifiantUsager(UUID.randomUUID()))).isFalse();
        DoublonDUsagers fusionne = doublon.fusionner(" Même personne ", "pil", LE);
        assertThat(fusionne.etat()).isEqualTo(DoublonDUsagers.Etat.FUSIONNE);
        assertThat(fusionne.decisions().getLast().motif()).isEqualTo("Même personne");
        assertThatThrownBy(() -> fusionne.ecarter("x", "pil", LE)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Fusionné");
        assertThat(fusionne.annuler("Erreur", "pil", LE).etat()).isEqualTo(DoublonDUsagers.Etat.ANNULE);
        assertThat(doublon.ecarter("Jumeaux", "pil", LE).etat().enClair()).contains("distinctes");
        assertThatThrownBy(() -> doublon.annuler("x", "pil", LE)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> doublon.fusionner(" ", "pil", LE)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> doublon.fusionner(null, "pil", LE)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> doublon.fusionner("x".repeat(501), "pil", LE)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DoublonDUsagers.Decision(DoublonDUsagers.Etat.PROPOSE, "x", "p", LE))
                .isInstanceOf(RegleMetierViolee.class);
        for (Object[] manque : new Object[][] {{null, "p", LE}, {DoublonDUsagers.Etat.ECARTE, null, LE},
                {DoublonDUsagers.Etat.ECARTE, " ", LE}, {DoublonDUsagers.Etat.ECARTE, "p", null}}) {
            assertThatThrownBy(() -> new DoublonDUsagers.Decision((DoublonDUsagers.Etat) manque[0], "m",
                    (String) manque[1], (Instant) manque[2])).isInstanceOf(RegleMetierViolee.class);
        }
        assertThatThrownBy(() -> new DoublonDUsagers(UUID.randomUUID(), ici, a, a, DoublonDUsagers.Origine.LIEN_A24,
                Optional.empty(), LE, List.of())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("lui-même");
        UUID id = UUID.randomUUID();
        DoublonDUsagers.Origine o = DoublonDUsagers.Origine.RAPPROCHEMENT;
        for (Object[] manque : new Object[][] {{null, ici, a, b, o, LE}, {id, null, a, b, o, LE},
                {id, ici, null, b, o, LE}, {id, ici, a, null, o, LE}, {id, ici, a, b, null, LE},
                {id, ici, a, b, o, null}}) {
            assertThatThrownBy(() -> new DoublonDUsagers((UUID) manque[0], (IdentifiantEtablissement) manque[1],
                    (IdentifiantUsager) manque[2], (IdentifiantUsager) manque[3], (DoublonDUsagers.Origine) manque[4],
                    Optional.empty(), (Instant) manque[5], List.of())).isInstanceOf(RegleMetierViolee.class);
        }
        assertThat(DoublonDUsagers.Origine.LIEN_A24.enClair()).contains("A24");
    }
}
