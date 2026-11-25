package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Journal des messages d'interface (19.4, 19.5) et changements de situation (5.4), ADR-0063. */
@DisplayName("Journal d'interface et changements de situation")
class JournalEtSituationsTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant RECU = Instant.parse("2026-11-24T13:31:00Z");
    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");

    private static MessageDInterface.Provenance provenance(Optional<Instant> date) {
        return new MessageDInterface.Provenance("DCI_CHU", "ADT^A01", "MSG1", "2.5", date);
    }

    private static MessageDInterface message(MessageDInterface.Traitement premier) {
        return new MessageDInterface(UUID.randomUUID(), ICI, "adt-chu", DirectionDeMessage.ENTRANT,
                provenance(Optional.of(RECU.minusSeconds(60))), RECU, "e".repeat(64), List.of(premier));
    }

    @Test
    @DisplayName("un flux exige un code, un établissement et ses sources autorisées")
    void flux() {
        FluxHl7 flux = new FluxHl7("adt-chu", ICI, Set.of("DCI_CHU"));
        assertThat(flux.autorise("DCI_CHU")).isTrue();
        assertThat(flux.autorise("AUTRE")).isFalse();
        assertThatThrownBy(() -> new FluxHl7(null, ICI, Set.of("A"))).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FluxHl7("ADT", ICI, Set.of("A"))).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FluxHl7("adt", null, Set.of("A"))).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FluxHl7("adt", ICI, null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FluxHl7("adt", ICI, Set.of())).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un message en erreur se reprend; un doublon répète le dernier accusé sans retraiter")
    void cycleDuMessage() {
        MessageDInterface enErreur = message(MessageDInterface.Traitement.refuse(RefusHl7.erreur(
                CodeDErreurHl7.IDENTIFIANT_INCONNU, "PID", "Usager inconnu."), "systeme", RECU));
        assertThat(enErreur.statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        assertThat(enErreur.peutEtreRepris()).isTrue();
        assertThat(enErreur.delai()).contains(Duration.ofSeconds(60));
        MessageDInterface doublon = enErreur.doublon("Réémis.", "systeme", RECU.plusSeconds(5));
        assertThat(doublon.doublons()).isEqualTo(1);
        assertThat(doublon.dernier().accuse()).isEqualTo(CodeDAccuse.AE);
        assertThat(doublon.statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        assertThat(doublon.traitements().getLast().code()).contains(CodeDErreurHl7.IDENTIFIANT_INCONNU);
        MessageDInterface repris = doublon.reprendre(MessageDInterface.Traitement.traite("Fait.", "pilote",
                RECU.plusSeconds(60)));
        assertThat(repris.statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(repris.reprises()).isEqualTo(1);
        assertThat(repris.peutEtreRepris()).isFalse();
        assertThatThrownBy(() -> repris.reprendre(MessageDInterface.Traitement.traite("x", "p", RECU)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà traité");
        MessageDInterface rejete = message(MessageDInterface.Traitement.refuse(RefusHl7.rejet(
                CodeDErreurHl7.TYPE_DE_MESSAGE_NON_PRIS_EN_CHARGE, "MSH", "Non pris en charge."), "systeme", RECU));
        assertThat(rejete.statut()).isEqualTo(StatutDeMessage.REJETE);
        assertThat(rejete.peutEtreRepris()).isTrue();
        assertThat(StatutDeMessage.REJETE.enClair()).isEqualTo("Rejeté");
    }

    @Test
    @DisplayName("un message naît d'un traitement et d'une provenance complète; le délai négatif ne compte pas")
    void invariantsDuMessage() {
        MessageDInterface.Traitement traite = MessageDInterface.Traitement.traite("ok", "systeme", RECU);
        UUID id = UUID.randomUUID();
        MessageDInterface.Provenance provenance = provenance(Optional.empty());
        assertThat(new MessageDInterface(id, ICI, "f", DirectionDeMessage.SORTANT, provenance, RECU, "e",
                List.of(traite)).delai()).isEmpty();
        assertThat(new MessageDInterface(id, ICI, "f", DirectionDeMessage.ENTRANT,
                provenance(Optional.of(RECU.plusSeconds(1))), RECU, "e", List.of(traite)).delai()).isEmpty();
        assertThatThrownBy(() -> new MessageDInterface(id, ICI, "f", DirectionDeMessage.ENTRANT, provenance, RECU,
                "e", List.of())).isInstanceOf(RegleMetierViolee.class);
        MessageDInterface.Traitement doublon = new MessageDInterface.Traitement(StatutDeMessage.DOUBLON,
                CodeDAccuse.AA, null, null, null, "s", RECU);
        assertThat(doublon.code()).isEmpty();
        assertThat(doublon.segment()).isEmpty();
        assertThat(doublon.description()).isEmpty();
        assertThatThrownBy(() -> new MessageDInterface(id, ICI, "f", DirectionDeMessage.ENTRANT, provenance, RECU,
                "e", List.of(doublon))).isInstanceOf(RegleMetierViolee.class);
        for (Object[] manque : new Object[][] {{null, ICI, "f", DirectionDeMessage.ENTRANT, provenance, RECU, "e"},
                {id, null, "f", DirectionDeMessage.ENTRANT, provenance, RECU, "e"},
                {id, ICI, null, DirectionDeMessage.ENTRANT, provenance, RECU, "e"},
                {id, ICI, "f", null, provenance, RECU, "e"}, {id, ICI, "f", DirectionDeMessage.ENTRANT, null, RECU, "e"},
                {id, ICI, "f", DirectionDeMessage.ENTRANT, provenance, null, "e"},
                {id, ICI, "f", DirectionDeMessage.ENTRANT, provenance, RECU, null}}) {
            assertThatThrownBy(() -> new MessageDInterface((UUID) manque[0], (IdentifiantEtablissement) manque[1],
                    (String) manque[2], (DirectionDeMessage) manque[3], (MessageDInterface.Provenance) manque[4],
                    (Instant) manque[5], (String) manque[6], List.of(traite))).isInstanceOf(RegleMetierViolee.class);
        }
        MessageDInterface.Provenance minimale = new MessageDInterface.Provenance("A", null, "1", null, null);
        assertThat(minimale.type()).isEmpty();
        assertThat(minimale.version()).isEmpty();
        assertThat(minimale.dateDuMessage()).isEmpty();
        assertThatThrownBy(() -> new MessageDInterface.Provenance(null, "", "1", "", null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MessageDInterface.Provenance(" ", "", "1", "", null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MessageDInterface.Provenance("A", "", null, "", null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MessageDInterface.Provenance("A", "", " ", "", null))
                .isInstanceOf(RegleMetierViolee.class);
        for (Object[] manque : new Object[][] {{null, CodeDAccuse.AA, "s", RECU}, {StatutDeMessage.TRAITE, null, "s",
                RECU}, {StatutDeMessage.TRAITE, CodeDAccuse.AA, null, RECU}, {StatutDeMessage.TRAITE, CodeDAccuse.AA, " ",
                RECU}, {StatutDeMessage.TRAITE, CodeDAccuse.AA, "s", null}}) {
            assertThatThrownBy(() -> new MessageDInterface.Traitement((StatutDeMessage) manque[0],
                    (CodeDAccuse) manque[1], Optional.empty(), "", "", (String) manque[2], (Instant) manque[3]))
                    .isInstanceOf(RegleMetierViolee.class);
        }
        BilanDeFlux bilan = new BilanDeFlux("f", DirectionDeMessage.ENTRANT, 1, 1, 0, 0, 0, 0, null, null, null);
        assertThat(bilan.delaiMoyenMs()).isEmpty();
        assertThat(bilan.delaiMaximalMs()).isEmpty();
        assertThat(bilan.dernierRecu()).isEmpty();
        BilanDeFlux mesure = new BilanDeFlux("f", DirectionDeMessage.ENTRANT, 1, 1, 0, 0, 0, 0, Optional.of(5L),
                Optional.of(9L), Optional.of(RECU));
        assertThat(mesure.delaiMaximalMs()).contains(9L);
        assertThat(mesure.dernierRecu()).contains(RECU);
        DepotMessagesDInterface.Recherche recherche = new DepotMessagesDInterface.Recherche(Optional.empty(),
                Optional.of(StatutDeMessage.EN_ERREUR), RECU, RECU, 50);
        assertThat(recherche.limite()).isEqualTo(50);
        TraitementDeMessage.Recu recu = new TraitementDeMessage.Recu(id, null, null, RECU);
        assertThat(recu.recuLe()).isEqualTo(RECU);
    }

    private static Optional<ReglesDesSituations.SituationLue> lire(String evenement, String pid, String pv1) {
        String brut = "MSH|^~\\&|DCI_CHU|CHU|TELESOIN|CN|20261124083000||ADT^" + evenement + "|M1|P|2.5\r"
                + "EVN|" + evenement + "|20261124083000\rPID|1||" + pid + "\r" + (pv1 == null ? "" : "PV1|" + pv1 + "\r");
        return ReglesDesSituations.PAR_DEFAUT.lire(MessageHl7.analyser(brut), QUEBEC);
    }

    private static String pv1(String classe, String type, String disposition, String admission, String sortie) {
        String[] champs = new String[45];
        java.util.Arrays.fill(champs, "");
        champs[0] = "1";
        champs[1] = classe;
        champs[17] = type;
        champs[35] = disposition;
        champs[43] = admission;
        champs[44] = sortie;
        return String.join("|", champs);
    }

    @Test
    @DisplayName("admission : hospitalisation, hébergement par type de patient, visite externe sans incidence")
    void admissions() {
        ReglesDesSituations.SituationLue hospitalisation = lire("A01", "R-77^^^DCI_CHU^MR~^^^X~9^^^^",
                pv1("I", "", "", "20261124071500", "")).orElseThrow();
        assertThat(hospitalisation.nature()).isEqualTo(NatureDeSituation.HOSPITALISATION);
        assertThat(hospitalisation.survenue()).contains(Instant.parse("2026-11-24T12:15:00Z"));
        assertThat(hospitalisation.identifiants()).containsExactly(
                new ReglesDesSituations.IdentifiantDuPatient("R-77", "DCI_CHU"));
        assertThat(lire("A01", "R-77^^^DCI_CHU", pv1("I", "CHSLD", "", "", "")).orElseThrow().nature())
                .isEqualTo(NatureDeSituation.HEBERGEMENT);
        assertThat(lire("A01", "R-77^^^DCI_CHU", pv1("O", "", "", "", ""))).isEmpty();
        assertThat(lire("A04", "R-77^^^DCI_CHU", pv1("O", "", "", "", ""))).isEmpty();
        assertThatThrownBy(() -> lire("A01", "R-77^^^DCI_CHU", null)).isInstanceOf(RefusHl7.class);
        assertThatThrownBy(() -> lire("A01", "R-77", pv1("I", "", "", "", ""))).isInstanceOf(RefusHl7.class)
                .hasMessageContaining("CX-4");
    }

    @Test
    @DisplayName("sortie : décès, hébergement, domicile, ou disposition sans incidence; décès au PID-30")
    void sortiesEtDeces() {
        assertThat(lire("A03", "R^^^S", pv1("I", "", "20", "", "20261125100000")).orElseThrow())
                .extracting(ReglesDesSituations.SituationLue::nature).isEqualTo(NatureDeSituation.DECES);
        assertThat(lire("A03", "R^^^S", pv1("I", "", "04", "", "")).orElseThrow().nature())
                .isEqualTo(NatureDeSituation.HEBERGEMENT);
        ReglesDesSituations.SituationLue retour = lire("A03", "R^^^S", pv1("I", "", "01", "", "20261125100000"))
                .orElseThrow();
        assertThat(retour.nature()).isEqualTo(NatureDeSituation.RETOUR_A_DOMICILE);
        assertThat(retour.survenue()).contains(Instant.parse("2026-11-25T15:00:00Z"));
        assertThat(lire("A03", "R^^^S", pv1("I", "", "99", "", ""))).isEmpty();
        ReglesDesSituations.SituationLue deces = lire("A08",
                "R^^^S||||||||||||||||||||||||||20261123220000|Y", null).orElseThrow();
        assertThat(deces.nature()).isEqualTo(NatureDeSituation.DECES);
        assertThat(deces.survenue()).contains(Instant.parse("2026-11-24T03:00:00Z"));
        assertThat(lire("A31", "R^^^S|||||||||||||||||||||||||||", null)).isEmpty();
        String sansDate = "MSH|^~\\&|D|C|T|N|||ADT^A08|M|P|2.5\rPID|1||R^^^S|||||||||||||||||||||||||||Y\r";
        assertThat(ReglesDesSituations.PAR_DEFAUT.lire(MessageHl7.analyser(sansDate), QUEBEC).orElseThrow()
                .survenue()).isEmpty();
        String parEvn = "MSH|^~\\&|D|C|T|N|||ADT^A03|M|P|2.5\rEVN|A03|||||20261124090000\rPID|1||R^^^S\r"
                + "PV1|" + pv1("I", "", "01", "", "20261125100000") + "\r";
        assertThat(ReglesDesSituations.PAR_DEFAUT.lire(MessageHl7.analyser(parEvn), QUEBEC).orElseThrow()
                .survenue()).contains(Instant.parse("2026-11-24T14:00:00Z"));
    }

    @Test
    @DisplayName("les codes de l'établissement remplacent les défauts; une liste vide garde le défaut")
    void reglesDeLEtablissement() {
        Map<String, String> fixes = Map.of(ReglesDesSituations.TYPES_D_HEBERGEMENT, " LT , HEB ,",
                ReglesDesSituations.DEPARTS_PAR_DECES, " , ");
        ReglesDesSituations regles = ReglesDesSituations.depuis(cle -> Optional.ofNullable(fixes.get(cle)));
        assertThat(regles.typesDHebergement()).containsExactlyInAnyOrder("LT", "HEB");
        assertThat(regles.departsParDeces()).containsExactly("20");
        assertThat(regles.departsADomicile()).isEqualTo(ReglesDesSituations.PAR_DEFAUT.departsADomicile());
        assertThat(ReglesDesSituations.EVENEMENTS).contains("ADT^A01", "ADT^A03");
        assertThat(NatureDeSituation.DECES.proposeUneSuspension()).isTrue();
        assertThat(NatureDeSituation.RETOUR_A_DOMICILE.proposeUneSuspension()).isFalse();
        assertThat(NatureDeSituation.HEBERGEMENT.enClair()).isEqualTo("Admission en hébergement");
    }

    @Test
    @DisplayName("une annulation (A11, A13) nomme l'événement annulé, le séjour et son incidence")
    void annulationLue() {
        String debut = "MSH|^~\\&|D|C|T|N|20261124083000||ADT^";
        String fin = "|M1|P|2.5\rPID|1||R-77^^^S\r";
        ReglesDesSituations.AnnulationLue admission = ReglesDesSituations.PAR_DEFAUT.annulation(MessageHl7.analyser(
                debut + "A11" + fin + "PV1|1|I" + "|".repeat(17) + "V-1^^^CHU\r")).orElseThrow();
        assertThat(admission.evenement()).isEqualTo("A01");
        assertThat(admission.sejour()).isEqualTo("V-1");
        assertThat(admission.avecIncidence()).isTrue();
        assertThat(admission.identifiants()).extracting(ReglesDesSituations.IdentifiantDuPatient::valeur)
                .containsExactly("R-77");
        ReglesDesSituations.AnnulationLue sortie = ReglesDesSituations.PAR_DEFAUT.annulation(MessageHl7.analyser(
                debut + "A13" + fin + "PV1|1|I\r")).orElseThrow();
        assertThat(sortie.evenement()).isEqualTo("A03");
        assertThat(sortie.avecIncidence()).isFalse();
        assertThat(sortie.sejour()).isEmpty();
        assertThat(ReglesDesSituations.PAR_DEFAUT.annulation(MessageHl7.analyser(debut + "A01" + fin))).isEmpty();
        assertThatThrownBy(() -> ReglesDesSituations.PAR_DEFAUT.annulation(MessageHl7.analyser(debut + "A11" + fin)))
                .isInstanceOf(RefusHl7.class);
        assertThat(ReglesDesSituations.sejour(MessageHl7.analyser(debut + "A08" + fin))).isEmpty();
    }

    @Test
    @DisplayName("un changement annulé par la source ne se décide plus, garde sa décision et attend la prise en acte")
    void annulation() {
        UUID message = UUID.randomUUID();
        ChangementDeSituation changement = new ChangementDeSituation(UUID.randomUUID(), ICI,
                new IdentifiantUsager(UUID.randomUUID()), NatureDeSituation.HOSPITALISATION, RECU,
                new ChangementDeSituation.Signalement(message, "DCI", RECU, null, null), Optional.empty(), null);
        assertThat(changement.signalement().evenement()).isEmpty();
        assertThat(changement.signalement().sejour()).isEmpty();
        ChangementDeSituation.Decision ecart = new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE,
                Optional.empty(), "Connu", "p", RECU);
        ChangementDeSituation.PriseEnActe acte = new ChangementDeSituation.PriseEnActe(" Vu ", "p", RECU);
        assertThat(acte.motif()).isEqualTo("Vu");
        assertThatThrownBy(() -> changement.prendreActe(acte)).isInstanceOf(RegleMetierViolee.class);
        ChangementDeSituation annule = changement.annuler(message, "DCI", RECU);
        assertThat(annule.estADecider()).isTrue();
        assertThatThrownBy(() -> annule.decider(ecart)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("annulé par la source");
        assertThatThrownBy(() -> annule.annuler(message, "DCI", RECU)).isInstanceOf(RegleMetierViolee.class);
        ChangementDeSituation decideAnnule = changement.decider(ecart).annuler(message, "DCI", RECU);
        assertThat(decideAnnule.estADecider()).isTrue();
        assertThat(decideAnnule.decision()).contains(ecart);
        ChangementDeSituation pris = decideAnnule.prendreActe(acte);
        assertThat(pris.estADecider()).isFalse();
        assertThat(pris.annulation().orElseThrow().acte()).contains(acte);
        assertThatThrownBy(() -> pris.prendreActe(acte)).isInstanceOf(RegleMetierViolee.class);
        for (Object[] manque : new Object[][] {{null, "S", RECU}, {message, null, RECU}, {message, " ", RECU},
                {message, "S", null}}) {
            assertThatThrownBy(() -> new ChangementDeSituation.Annulation((UUID) manque[0], (String) manque[1],
                    (Instant) manque[2], null)).isInstanceOf(RegleMetierViolee.class);
        }
        assertThat(new ChangementDeSituation.Annulation(message, "S", RECU, null).acte()).isEmpty();
        for (Object[] manque : new Object[][] {{null, "p", RECU}, {" ", "p", RECU}, {"x".repeat(501), "p", RECU},
                {"m", null, RECU}, {"m", " ", RECU}, {"m", "p", null}}) {
            assertThatThrownBy(() -> new ChangementDeSituation.PriseEnActe((String) manque[0], (String) manque[1],
                    (Instant) manque[2])).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("un changement de situation se décide une fois : suspendre nomme la suspension, écarter a un motif")
    void decision() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ChangementDeSituation.Signalement signalement = new ChangementDeSituation.Signalement(UUID.randomUUID(),
                "DCI_CHU", RECU);
        ChangementDeSituation changement = new ChangementDeSituation(UUID.randomUUID(), ICI, usager,
                NatureDeSituation.HOSPITALISATION, RECU, signalement, null);
        assertThat(changement.estADecider()).isTrue();
        ChangementDeSituation decide = changement.decider(new ChangementDeSituation.Decision(
                ChangementDeSituation.Issue.SUSPENDU, Optional.of(UUID.randomUUID()), null, "pilote", RECU));
        assertThat(decide.estADecider()).isFalse();
        assertThat(decide.decision().orElseThrow().motif()).isEmpty();
        assertThatThrownBy(() -> decide.decider(new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE,
                null, "Erreur", "p", RECU))).isInstanceOf(RegleMetierViolee.class);
        assertThat(new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE, null, " Erreur de DCI ", "p",
                RECU).motif()).isEqualTo("Erreur de DCI");
        assertThatThrownBy(() -> new ChangementDeSituation.Decision(ChangementDeSituation.Issue.SUSPENDU,
                Optional.empty(), "", "p", RECU)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE,
                Optional.empty(), " ", "p", RECU)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE,
                Optional.empty(), "x".repeat(501), "p", RECU)).isInstanceOf(RegleMetierViolee.class);
        for (Object[] manque : new Object[][] {{null, "p", RECU}, {ChangementDeSituation.Issue.ECARTE, null, RECU},
                {ChangementDeSituation.Issue.ECARTE, " ", RECU}, {ChangementDeSituation.Issue.ECARTE, "p", null}}) {
            assertThatThrownBy(() -> new ChangementDeSituation.Decision((ChangementDeSituation.Issue) manque[0],
                    Optional.empty(), "m", (String) manque[1], (Instant) manque[2]))
                    .isInstanceOf(RegleMetierViolee.class);
        }
        UUID id = UUID.randomUUID();
        NatureDeSituation n = NatureDeSituation.DECES;
        for (Object[] manque : new Object[][] {{null, ICI, usager, n, RECU, signalement},
                {id, null, usager, n, RECU, signalement}, {id, ICI, null, n, RECU, signalement},
                {id, ICI, usager, null, RECU, signalement}, {id, ICI, usager, n, null, signalement},
                {id, ICI, usager, n, RECU, null}}) {
            assertThatThrownBy(() -> new ChangementDeSituation((UUID) manque[0], (IdentifiantEtablissement) manque[1],
                    (IdentifiantUsager) manque[2], (NatureDeSituation) manque[3], (Instant) manque[4],
                    (ChangementDeSituation.Signalement) manque[5], Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
        }
        for (Object[] manque : new Object[][] {{null, "S", RECU}, {id, null, RECU}, {id, " ", RECU}, {id, "S", null}}) {
            assertThatThrownBy(() -> new ChangementDeSituation.Signalement((UUID) manque[0], (String) manque[1],
                    (Instant) manque[2])).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
