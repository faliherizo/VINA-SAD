package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Transfert (A02), congé temporaire (A21, A22) et leurs annulations (A12, A52, A53) : critère 19.9, ADR-0232. */
@DisplayName("Transfert et congé temporaire reçus par ADT (US-621)")
class TransfertEtCongeTemporaireTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final Instant RECU = Instant.parse("2026-11-24T13:31:00Z");
    /** EVN-2, l'heure d'enregistrement de l'événement : 08 h 30 à Québec. */
    private static final Instant ENREGISTRE = Instant.parse("2026-11-24T13:30:00Z");
    private static final String ADMIS_LE = "20261101071500";

    private static MessageHl7 message(String evenement, String pid, String pv1) {
        return MessageHl7.analyser("MSH|^~\\&|DCI_CHU|CHU|TELESOIN|CN|20261124083500||ADT^" + evenement
                + "|M1|P|2.5\rEVN|" + evenement + "|20261124083000\rPID|1||" + pid + "\r"
                + (pv1 == null ? "" : "PV1|" + pv1 + "\r"));
    }

    private static Optional<ReglesDesSituations.SituationLue> lire(String evenement, String pv1) {
        return ReglesDesSituations.PAR_DEFAUT.lire(message(evenement, "R-77^^^DCI_CHU", pv1), QUEBEC);
    }

    private static String pv1(String classe, String type, String sejour) {
        String[] champs = new String[45];
        Arrays.fill(champs, "");
        champs[0] = "1";
        champs[1] = classe;
        champs[17] = type;
        champs[18] = sejour;
        champs[43] = ADMIS_LE;
        return String.join("|", champs);
    }

    @Test
    @DisplayName("A02 se lit comme une admission, sur le lieu d'arrivée, et se date par l'événement, non par l'admission")
    void transfert() {
        ReglesDesSituations.SituationLue hospitalise = lire("A02", pv1("I", "", "V-1")).orElseThrow();
        assertThat(hospitalise.nature()).isEqualTo(NatureDeSituation.HOSPITALISATION);
        assertThat(hospitalise.survenue()).contains(ENREGISTRE);
        assertThat(lire("A02", pv1("I", "CHSLD", "V-1")).orElseThrow().nature())
                .isEqualTo(NatureDeSituation.HEBERGEMENT);
        assertThat(lire("A02", pv1("O", "", "V-1"))).isEmpty();
        assertThatThrownBy(() -> lire("A02", null)).isInstanceOf(RefusHl7.class);
    }

    @Test
    @DisplayName("l'admission (A01) garde sa date de visite (PV1-44) quand l'EVN ne dit pas la survenue")
    void admissionDateeParLaVisite() {
        assertThat(lire("A01", pv1("I", "", "V-1")).orElseThrow().survenue())
                .contains(Instant.parse("2026-11-01T12:15:00Z"));
    }

    @Test
    @DisplayName("A21 ouvre un congé temporaire, A22 le ferme, sans exiger PV1; un décès au PID-30 l'emporte")
    void congeTemporaire() {
        ReglesDesSituations.SituationLue depart = lire("A21", null).orElseThrow();
        assertThat(depart.nature()).isEqualTo(NatureDeSituation.CONGE_TEMPORAIRE);
        assertThat(depart.survenue()).contains(ENREGISTRE);
        assertThat(lire("A22", pv1("I", "", "V-1")).orElseThrow().nature())
                .isEqualTo(NatureDeSituation.RETOUR_DE_CONGE);
        ReglesDesSituations.SituationLue deces = ReglesDesSituations.PAR_DEFAUT.lire(message("A21",
                "R^^^S" + "|".repeat(26) + "20261123220000|Y", null), QUEBEC).orElseThrow();
        assertThat(deces.nature()).isEqualTo(NatureDeSituation.DECES);
        assertThat(deces.survenue()).contains(Instant.parse("2026-11-24T03:00:00Z"));
        assertThat(NatureDeSituation.CONGE_TEMPORAIRE.proposeUneSuspension()).isTrue();
        assertThat(NatureDeSituation.RETOUR_DE_CONGE.proposeUneSuspension()).isFalse();
        assertThat(NatureDeSituation.CONGE_TEMPORAIRE.enClair()).isEqualTo("Départ en congé temporaire");
        assertThat(NatureDeSituation.RETOUR_DE_CONGE.enClair()).isEqualTo("Retour de congé temporaire");
    }

    @Test
    @DisplayName("les événements du critère 19.9 et leurs annulations sont lus; A12 annule A02, A52 A21, A53 A22")
    void annulations() {
        assertThat(ReglesDesSituations.EVENEMENTS).contains("ADT^A02", "ADT^A21", "ADT^A22", "ADT^A12", "ADT^A52",
                "ADT^A53");
        ReglesDesSituations.AnnulationLue transfert = ReglesDesSituations.PAR_DEFAUT.annulation(
                message("A12", "R-77^^^DCI_CHU", pv1("I", "", "V-1"))).orElseThrow();
        assertThat(transfert.evenement()).isEqualTo("A02");
        assertThat(transfert.sejour()).isEqualTo("V-1");
        assertThat(transfert.nature()).contains(NatureDeSituation.HOSPITALISATION);
        assertThat(transfert.avecIncidence()).isTrue();
        assertThat(ReglesDesSituations.PAR_DEFAUT.annulation(message("A12", "R-77^^^DCI_CHU", pv1("O", "", "")))
                .orElseThrow().avecIncidence()).isFalse();
        assertThatThrownBy(() -> ReglesDesSituations.PAR_DEFAUT.annulation(message("A12", "R-77^^^DCI_CHU", null)))
                .isInstanceOf(RefusHl7.class);
        ReglesDesSituations.AnnulationLue depart = ReglesDesSituations.PAR_DEFAUT.annulation(
                message("A52", "R-77^^^DCI_CHU", null)).orElseThrow();
        assertThat(depart.evenement()).isEqualTo("A21");
        assertThat(depart.nature()).contains(NatureDeSituation.CONGE_TEMPORAIRE);
        assertThat(depart.sejour()).isEmpty();
        ReglesDesSituations.AnnulationLue retour = ReglesDesSituations.PAR_DEFAUT.annulation(
                message("A53", "R-77^^^DCI_CHU", pv1("I", "", "V-1"))).orElseThrow();
        assertThat(retour.evenement()).isEqualTo("A22");
        assertThat(retour.nature()).contains(NatureDeSituation.RETOUR_DE_CONGE);
    }

    @Test
    @DisplayName("un changement non annulé dit déjà sa situation pour son séjour nommé, jamais pour un séjour inconnu")
    void ditDeja() {
        UUID message = UUID.randomUUID();
        ChangementDeSituation hospitalisation = new ChangementDeSituation(UUID.randomUUID(),
                IdentifiantEtablissement.capitaleNationale(), new IdentifiantUsager(UUID.randomUUID()),
                NatureDeSituation.HOSPITALISATION, RECU,
                new ChangementDeSituation.Signalement(message, "DCI_CHU", RECU, "A01", "V-1"), Optional.empty());
        assertThat(hospitalisation.ditDeja(NatureDeSituation.HOSPITALISATION, " V-1 ")).isTrue();
        assertThat(hospitalisation.ditDeja(NatureDeSituation.HEBERGEMENT, "V-1")).isFalse();
        assertThat(hospitalisation.ditDeja(NatureDeSituation.HOSPITALISATION, "V-2")).isFalse();
        assertThat(hospitalisation.ditDeja(NatureDeSituation.HOSPITALISATION, " ")).isFalse();
        assertThat(hospitalisation.annuler(message, "DCI_CHU", RECU).ditDeja(NatureDeSituation.HOSPITALISATION,
                "V-1")).isFalse();
        ChangementDeSituation sansSejour = new ChangementDeSituation(UUID.randomUUID(),
                IdentifiantEtablissement.capitaleNationale(), new IdentifiantUsager(UUID.randomUUID()),
                NatureDeSituation.HOSPITALISATION, RECU,
                new ChangementDeSituation.Signalement(message, "DCI_CHU", RECU, "A01", ""), Optional.empty());
        assertThat(sansSejour.ditDeja(NatureDeSituation.HOSPITALISATION, "V-1")).isFalse();
    }
}
