package ca.vinaitsolution.telesoin.domain.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * FONC-S06, FONC-S07 (Contrat 10.23.06) — instruction de destruction, journal d'effacement conservé
 * 3 ans, attestation fidèle à ce qui a été fait.
 */
@DisplayName("Destruction des renseignements (FONC-S06, FONC-S07)")
class DestructionTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final ZoneId VANCOUVER = ZoneId.of("America/Vancouver");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), QUEBEC);
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final UUID USAGER = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID INSTRUCTION = UUID.fromString("0d0d0d0d-0000-4000-8000-000000000001");
    private static final Empreinte EMPREINTE = new Empreinte("c".repeat(64));
    private static final LocalDate RECUE = LocalDate.of(2026, 11, 10);
    private static final Instant DEBUT = Instant.parse("2026-11-17T15:00:00Z");
    private static final Instant FIN = Instant.parse("2026-11-17T15:00:02Z");

    private static Consignation consignation() {
        return new Consignation(INSTRUCTION, CAPITALE, "exploitation", Instant.parse("2026-11-12T14:00:00Z"));
    }

    private static TermesDeLInstruction cibleeSurUsager(LocalDate echeance) {
        return new TermesDeLInstruction(CibleDeLaDestruction.usager(USAGER), "Marie Côté, responsable PRP", RECUE, echeance);
    }

    private static InstructionDeDestruction ciblee() {
        return new InstructionDeDestruction(consignation(), cibleeSurUsager(LocalDate.of(2026, 11, 24)));
    }

    private static InstructionDeDestruction finDeContrat() {
        return new InstructionDeDestruction(consignation(),
                TermesDeLInstruction.finDeContrat("Marie Côté", RECUE, LocalDate.of(2026, 10, 31)));
    }

    private static Effacement effacement(long restantes) {
        return new Effacement(List.of(new OperationDEffacement("usager", 1, EMPREINTE, restantes),
                new OperationDEffacement("mesure", 41, EMPREINTE, 0)),
                List.of(new Conservation("journal_utilisation", "chaîne d'empreintes")), DEBUT, FIN);
    }

    private static JournalDEffacement journal(InstructionDeDestruction instruction, Instant fin) {
        return JournalDEffacement.etablir(instruction, "exploitation",
                new Effacement(List.of(new OperationDEffacement("usager", 1, EMPREINTE, 0)), List.of(), fin, fin), QUEBEC);
    }

    @Nested
    @DisplayName("Cible")
    class Cible {

        @Test
        @DisplayName("ADR-0091 : une destruction de pièces jointes nomme l'usager et chaque pièce, et seulement elle")
        void piecesJointes() {
            UUID piece = UUID.fromString("22222222-2222-4222-8222-222222222222");
            CibleDeLaDestruction pieces = CibleDeLaDestruction.piecesJointes(USAGER, Set.of(piece));

            assertThat(pieces.portee()).isEqualTo(PorteeDeLaDestruction.PIECES_JOINTES);
            assertThat(pieces.usager()).contains(USAGER);
            assertThat(pieces.usagerEntier()).as("le dossier entier n'est pas visé").isEmpty();
            assertThat(pieces.pieces()).containsExactly(piece);
            assertThat(pieces.toutLEtablissement()).isFalse();
            assertThat(pieces.enClair()).contains("1 pièce(s) jointe(s)", USAGER.toString(), piece.toString(),
                    "elles seules");
            assertThat(CibleDeLaDestruction.usager(USAGER).usagerEntier()).contains(USAGER);
            assertThat(CibleDeLaDestruction.usager(USAGER).pieces()).isEmpty();
            assertThat(CibleDeLaDestruction.usager(USAGER).enClair()).isEqualTo("renseignements de l'usager " + USAGER);
            assertThat(CibleDeLaDestruction.etablissement().enClair()).contains("tous les renseignements");
            assertThatThrownBy(() -> CibleDeLaDestruction.piecesJointes(USAGER, Set.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nomme chacune de ses pièces");
            assertThatThrownBy(() -> CibleDeLaDestruction.piecesJointes(USAGER, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CibleDeLaDestruction.piecesJointes(null, Set.of(piece)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nomme son usager");
            assertThatThrownBy(() -> new CibleDeLaDestruction(PorteeDeLaDestruction.USAGER, Optional.of(USAGER),
                    Set.of(piece))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CibleDeLaDestruction(PorteeDeLaDestruction.USAGER, Optional.of(USAGER), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une destruction ciblée nomme son usager; celle de l'établissement n'en nomme aucun")
        void usagerSelonLaPortee() {
            assertThat(CibleDeLaDestruction.usager(USAGER).usager()).contains(USAGER);
            assertThat(CibleDeLaDestruction.usager(USAGER).toutLEtablissement()).isFalse();
            assertThat(CibleDeLaDestruction.etablissement().toutLEtablissement()).isTrue();
            assertThatThrownBy(() -> CibleDeLaDestruction.usager(null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nomme son usager");
            assertThatThrownBy(() -> new CibleDeLaDestruction(PorteeDeLaDestruction.ETABLISSEMENT, Optional.of(USAGER)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une cible sans portée, ou sans usager optionnel, est refusée")
        void incomplete() {
            assertThatThrownBy(() -> new CibleDeLaDestruction(null, Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CibleDeLaDestruction(PorteeDeLaDestruction.USAGER, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Termes")
    class Termes {

        @Test
        @DisplayName("au terme du contrat, l'échéance est la fin du contrat plus 60 jours (10.23.06 b) iv))")
        void soixanteJours() {
            TermesDeLInstruction termes = TermesDeLInstruction.finDeContrat("  Marie Côté  ", RECUE, LocalDate.of(2026, 10, 31));

            assertThat(termes.echeance()).isEqualTo(LocalDate.of(2026, 12, 30));
            assertThat(termes.donneePar()).isEqualTo("Marie Côté");
            assertThat(termes.cible().toutLEtablissement()).isTrue();
        }

        @Test
        @DisplayName("une instruction consignée après l'échéance contractuelle reste recevable : elle est en retard")
        void finDeContratTardive() {
            assertThatCode(() -> TermesDeLInstruction.finDeContrat("Marie Côté", LocalDate.of(2027, 3, 1),
                    LocalDate.of(2026, 10, 31))).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("sans fin de contrat, le délai de 60 jours n'a pas de point de départ")
        void finInconnue() {
            assertThatThrownBy(() -> TermesDeLInstruction.finDeContrat("Marie Côté", RECUE, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("60 jours");
        }

        @Test
        @DisplayName("en cours de contrat, l'échéance de l'organisme ne précède pas son instruction")
        void echeanceAnterieure() {
            assertThatThrownBy(() -> cibleeSurUsager(RECUE.minusDays(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatCode(() -> cibleeSurUsager(RECUE)).doesNotThrowAnyException();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        @DisplayName("l'instruction nomme la personne qui l'a donnée pour l'organisme")
        void sansAuteur(String donneePar) {
            assertThatThrownBy(() -> new TermesDeLInstruction(CibleDeLaDestruction.etablissement(), donneePar, RECUE, RECUE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TermesDeLInstruction(CibleDeLaDestruction.etablissement(), null, RECUE, RECUE))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("cible, date et échéance sont obligatoires")
        void incomplets() {
            assertThatThrownBy(() -> new TermesDeLInstruction(null, "M", RECUE, RECUE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TermesDeLInstruction(CibleDeLaDestruction.etablissement(), "M", null, RECUE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TermesDeLInstruction(CibleDeLaDestruction.etablissement(), "M", RECUE, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Instruction")
    class Instruction {

        @Test
        @DisplayName("une instruction ne peut pas avoir été donnée dans le futur")
        void future() {
            assertThatThrownBy(() -> InstructionDeDestruction.consigner(consignation(),
                    new TermesDeLInstruction(CibleDeLaDestruction.usager(USAGER), "M", LocalDate.of(2026, 11, 18),
                            LocalDate.of(2026, 11, 30)), HORLOGE)).isInstanceOf(RegleMetierViolee.class);
            assertThat(InstructionDeDestruction.consigner(consignation(), cibleeSurUsager(LocalDate.of(2026, 11, 24)),
                    HORLOGE).consignation().identifiant()).isEqualTo(INSTRUCTION);
        }

        @Test
        @DisplayName("consignation et termes sont obligatoires")
        void incomplete() {
            assertThatThrownBy(() -> new InstructionDeDestruction(null, cibleeSurUsager(RECUE)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InstructionDeDestruction(consignation(), null)).isInstanceOf(RegleMetierViolee.class);
        }

        @ParameterizedTest
        @EnumSource(value = EtatDuTenant.class, names = "CLOTURE", mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("la destruction de fin de contrat ne s'exécute que sur un établissement clôturé")
        void finDeContratSurClotureSeulement(EtatDuTenant etat) {
            assertThatThrownBy(() -> finDeContrat().exigerExecutable(etat)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("clôturé");
            assertThatCode(() -> finDeContrat().exigerExecutable(EtatDuTenant.CLOTURE)).doesNotThrowAnyException();
        }

        @ParameterizedTest
        @EnumSource(EtatDuTenant.class)
        @DisplayName("une destruction ciblée s'exécute en cours de contrat, quel que soit l'état")
        void cibleeEnTousEtats(EtatDuTenant etat) {
            assertThatCode(() -> ciblee().exigerExecutable(etat)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("la situation se calcule de l'échéance et de l'exécution, dans le fuseau de l'organisme")
        void situation() {
            InstructionDeDestruction aTemps = ciblee();
            InstructionDeDestruction enRetard = new InstructionDeDestruction(consignation(), cibleeSurUsager(LocalDate.of(2026, 11, 16)));

            assertThat(aTemps.situation(Optional.empty(), HORLOGE)).isEqualTo(SituationDeLInstruction.A_EXECUTER);
            assertThat(aTemps.joursRestants(HORLOGE)).isEqualTo(7);
            assertThat(enRetard.situation(Optional.empty(), HORLOGE)).isEqualTo(SituationDeLInstruction.ECHEANCE_DEPASSEE);
            assertThat(enRetard.joursRestants(HORLOGE)).isEqualTo(-1);
            // 2026-11-17 03:00 UTC est encore le 16 à Québec : dans le délai d'une échéance au 16.
            assertThat(enRetard.situation(Optional.of(journal(enRetard, Instant.parse("2026-11-17T03:00:00Z"))), HORLOGE))
                    .isEqualTo(SituationDeLInstruction.EXECUTEE_DANS_LE_DELAI);
            assertThat(enRetard.situation(Optional.of(journal(enRetard, Instant.parse("2026-11-17T06:00:00Z"))), HORLOGE))
                    .isEqualTo(SituationDeLInstruction.EXECUTEE_HORS_DELAI);
        }

        @Test
        @DisplayName("DYN-05 : l'exécution se date au fuseau inscrit à son journal, non à celui de l'horloge reçue")
        void executionAuFuseauDuJournal() {
            InstructionDeDestruction echeanceAu16 = new InstructionDeDestruction(consignation(),
                    cibleeSurUsager(LocalDate.of(2026, 11, 16)));
            // 2026-11-17 06:00 UTC : le 17 à Toronto, encore le 16 (22 h) à Vancouver.
            Instant fin = Instant.parse("2026-11-17T06:00:00Z");
            JournalDEffacement aVancouver = JournalDEffacement.etablir(echeanceAu16, "exploitation",
                    new Effacement(List.of(new OperationDEffacement("usager", 1, EMPREINTE, 0)), List.of(), fin, fin),
                    VANCOUVER);

            assertThat(aVancouver.executeeLe()).isEqualTo(LocalDate.of(2026, 11, 16));
            assertThat(echeanceAu16.situation(Optional.of(aVancouver), HORLOGE))
                    .as("l'horloge de Toronto ne déplace pas le jour de l'exécution à Vancouver")
                    .isEqualTo(SituationDeLInstruction.EXECUTEE_DANS_LE_DELAI);
        }

        @Test
        @DisplayName("la fin du contrat se relit de l'échéance d'une destruction de l'établissement seulement")
        void finDuContrat() {
            assertThat(finDeContrat().finDuContrat()).contains(LocalDate.of(2026, 10, 31));
            assertThat(ciblee().finDuContrat()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Journal d'effacement")
    class Journal {

        @Test
        @DisplayName("conservé 3 ans à compter du jour de l'exécution, lu dans le fuseau de l'organisme (annexe 10.23.06 A)")
        void troisAns() {
            JournalDEffacement journal = journal(ciblee(), Instant.parse("2026-11-18T03:00:00Z"));

            assertThat(journal.conserverJusquAu()).isEqualTo(LocalDate.of(2029, 11, 17));
            assertThat(journal.executeeLe()).isEqualTo(LocalDate.of(2026, 11, 17));
            assertThat(journal.fuseau()).isEqualTo(QUEBEC);
            assertThat(JournalDEffacement.ANNEES_DE_CONSERVATION).isEqualTo(3);
        }

        @Test
        @DisplayName("DYN-05 : le jour de l'exécution est celui de l'établissement — 3 ans comptés de son jour civil")
        void troisAnsAuFuseauDeLEtablissement() {
            // 2026-11-18 06:00 UTC : le 18 (1 h) à Toronto, encore le 17 (22 h) à Vancouver.
            Instant fin = Instant.parse("2026-11-18T06:00:00Z");
            Effacement effacement = new Effacement(List.of(new OperationDEffacement("usager", 1, EMPREINTE, 0)),
                    List.of(), fin, fin);

            JournalDEffacement aToronto = JournalDEffacement.etablir(ciblee(), "exploitation", effacement, QUEBEC);
            JournalDEffacement aVancouver = JournalDEffacement.etablir(ciblee(), "exploitation", effacement, VANCOUVER);

            assertThat(aToronto.conserverJusquAu()).isEqualTo(LocalDate.of(2029, 11, 18));
            assertThat(aVancouver.conserverJusquAu()).isEqualTo(LocalDate.of(2029, 11, 17));
            assertThat(aVancouver.fuseau()).isEqualTo(VANCOUVER);
        }

        @Test
        @DisplayName("on n'inscrit pas une destruction que le recomptage dément")
        void incomplet() {
            assertThatThrownBy(() -> JournalDEffacement.etablir(ciblee(), "exploitation", effacement(2), QUEBEC))
                    .isInstanceOf(EffacementIncomplet.class).hasMessageContaining("rien n'est inscrit");
            assertThatThrownBy(() -> JournalDEffacement.etablir(ciblee(), "exploitation", null, QUEBEC))
                    .isInstanceOf(EffacementIncomplet.class);
        }

        @Test
        @DisplayName("la méthode décrite dit qu'aucune réécriture NIST 800-88 n'est faite")
        void methodeHonnete() {
            assertThat(JournalDEffacement.METHODE).contains("Suppression logique", "Aucune réécriture", "800-88");
        }

        @Test
        @DisplayName("instruction, effacement, conservation, fuseau et exécutant sont obligatoires")
        void incompletALaConstruction() {
            Effacement complet = effacement(0);
            LocalDate jusquau = LocalDate.of(2029, 11, 17);
            SortDesSessions refusees = SortDesSessions.REFUSEES;
            assertThatThrownBy(() -> new JournalDEffacement(null, "e", complet, jusquau, QUEBEC, refusees))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JournalDEffacement(ciblee(), "e", null, jusquau, QUEBEC, refusees))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JournalDEffacement(ciblee(), "e", complet, null, QUEBEC, refusees))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JournalDEffacement(ciblee(), "e", complet, jusquau, null, refusees))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("fuseau");
            assertThatThrownBy(() -> new JournalDEffacement(ciblee(), "e", complet, jusquau, QUEBEC, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sessions");
            assertThatThrownBy(() -> new JournalDEffacement(ciblee(), null, complet, jusquau, QUEBEC, refusees))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JournalDEffacement(ciblee(), " ", complet, jusquau, QUEBEC, refusees))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les sessions ne sont déclarées refusées que si aucun compte visé ne subsiste; sinon rien n'est inscrit")
        void sessionsVerifiees() {
            JournalDEffacement etabli = JournalDEffacement.etablir(ciblee(), "exploitation", effacement(0), QUEBEC);

            assertThat(etabli.sessions()).as("rien n'est affirmé avant vérification").isEqualTo(SortDesSessions.NON_TRAITEES);
            JournalDEffacement verifie = etabli.sessionsVerifiees(false);
            assertThat(verifie.sessions()).isEqualTo(SortDesSessions.REFUSEES);
            assertThat(verifie).usingRecursiveComparison().ignoringFields("sessions").isEqualTo(etabli);
            assertThatThrownBy(() -> etabli.sessionsVerifiees(true))
                    .isInstanceOf(EffacementIncomplet.class).hasMessageContaining("sessions resteraient ouvertes");
        }

        @Test
        @DisplayName("l'effacement totalise ses lignes, et n'est complet que si rien ne reste")
        void effacementTotalise() {
            assertThat(effacement(0).lignesEffacees()).isEqualTo(42);
            assertThat(effacement(0).complet()).isTrue();
            assertThat(effacement(1).complet()).isFalse();
        }

        @Test
        @DisplayName("un effacement porte ses opérations, ses conservations et ses bornes, dans l'ordre du temps")
        void effacementIncomplet() {
            List<OperationDEffacement> aucune = List.of();
            List<Conservation> rien = List.of();
            assertThatThrownBy(() -> new Effacement(null, rien, DEBUT, FIN)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Effacement(aucune, null, DEBUT, FIN)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Effacement(aucune, rien, null, FIN)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Effacement(aucune, rien, DEBUT, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Effacement(aucune, rien, FIN, DEBUT)).isInstanceOf(RegleMetierViolee.class);
            List<OperationDEffacement> modifiable = new ArrayList<>();
            Effacement copie = new Effacement(modifiable, rien, DEBUT, DEBUT);
            modifiable.add(new OperationDEffacement("t", 1, EMPREINTE, 0));
            assertThat(copie.operations()).isEmpty();
        }

        @Test
        @DisplayName("une opération nomme sa table, porte son empreinte, et ne compte rien de négatif")
        void operation() {
            assertThatThrownBy(() -> new OperationDEffacement(null, 0, EMPREINTE, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDEffacement(" ", 0, EMPREINTE, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDEffacement("t", 0, null, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDEffacement("t", -1, EMPREINTE, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDEffacement("t", 0, EMPREINTE, -1)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une table conservée l'est pour un motif écrit")
        void conservation() {
            assertThatThrownBy(() -> new Conservation(null, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Conservation(" ", "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Conservation("t", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Conservation("t", " ")).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Attestation")
    class Attestation {

        @Test
        @DisplayName("ADR-0091 : le compte rendu d'un effacement de pièces jointes nomme chaque pièce")
        void piecesJointes() {
            UUID piece = UUID.fromString("22222222-2222-4222-8222-222222222222");
            InstructionDeDestruction pieces = new InstructionDeDestruction(consignation(), new TermesDeLInstruction(
                    CibleDeLaDestruction.piecesJointes(USAGER, Set.of(piece)), "Épuration approuvée", RECUE,
                    LocalDate.of(2026, 11, 24)));

            String texte = texte(AttestationDeDestruction.de("Capitale-Nationale",
                    JournalDEffacement.etablir(pieces, "admin.b", effacement(0), QUEBEC)));

            assertThat(texte).startsWith("Compte rendu de destruction").contains("Portée : 1 pièce(s) jointe(s)",
                    piece.toString());
            assertThat(pieces.finDuContrat()).isEmpty();
        }

        private static String texte(AttestationDeDestruction attestation) {
            StringBuilder tout = new StringBuilder(attestation.titre()).append('\n');
            attestation.rubriques().forEach(rubrique -> {
                tout.append(rubrique.titre()).append('\n');
                rubrique.lignes().forEach(ligne -> tout.append(ligne).append('\n'));
            });
            return tout.toString();
        }

        @Test
        @DisplayName("au terme du contrat : annexe C, autre mode coché, réécriture non cochée, déclaration à signer")
        void finDeContrat() {
            JournalDEffacement journal = JournalDEffacement.etablir(DestructionTest.finDeContrat(), "exploitation",
                    effacement(0), QUEBEC);

            String texte = texte(AttestationDeDestruction.de("Capitale-Nationale", journal));

            assertThat(texte).startsWith("Attestation de destruction des renseignements (Contrat, annexe 10.23.06 C)")
                    .contains("Capitale-Nationale (SQ-CN)", "tous les renseignements de l'établissement",
                            "Fin du contrat : 2026-10-31", "au plus tard le 2026-12-30",
                            "[X] par un autre mode de destruction",
                            "[ ] par destruction logique et effacement physique en utilisant un logiciel de réécriture : NON effectué",
                            "42 ligne(s) effacée(s) dans 2 table(s)", "mesure : 41 ligne(s), empreinte SHA-256 " + EMPREINTE,
                            "journal_utilisation : chaîne d'empreintes", "Sauvegardes", "aucun effacement NIST SP 800-88",
                            "Aucune clé de chiffrement propre", "qui prend fin le 2026-10-31", "Signature de l'employé(e)",
                            "Début : 2026-11-17 10:00:00", "Durée : 2000 ms", "conservé jusqu'au 2029-11-17");
        }

        @Test
        @DisplayName("le sort des sessions est celui du journal : refusées si constaté, NON fermées sinon")
        void sortDesSessions() {
            JournalDEffacement nonTraitees = JournalDEffacement.etablir(DestructionTest.finDeContrat(), "exploitation",
                    effacement(0), QUEBEC);

            assertThat(texte(AttestationDeDestruction.de("Capitale-Nationale", nonTraitees)))
                    .contains("Sessions ouvertes par les comptes effacés : NON fermées par ce traitement")
                    .doesNotContain("refusées dès leur requête suivante");
            assertThat(texte(AttestationDeDestruction.de("Capitale-Nationale", nonTraitees.sessionsVerifiees(false))))
                    .contains("Sessions ouvertes par les comptes effacés : refusées dès leur requête suivante",
                            "aucun compte visé ne subsiste")
                    .doesNotContain("NON fermées");
        }

        @Test
        @DisplayName("l'effacement cryptographique de l'ADR-0015 est déclaré NON effectué, temps réel et jetons média non révoqués")
        void effacementCryptographiqueNonEffectue() {
            JournalDEffacement journal = journal(DestructionTest.ciblee(), FIN).sessionsVerifiees(false);

            assertThat(texte(AttestationDeDestruction.de("Capitale-Nationale", journal)))
                    .contains("Effacement cryptographique (ADR-0015) : NON effectué",
                            "Connexions temps réel (WebSocket) déjà établies et jetons d'accès média déjà émis : non révoqués");
        }

        @Test
        @DisplayName("en cours de contrat : compte rendu de la destruction ciblée, sans déclaration de fin de contrat")
        void ciblee() {
            JournalDEffacement journal = journal(DestructionTest.ciblee(), FIN);

            AttestationDeDestruction attestation = AttestationDeDestruction.de("Capitale-Nationale", journal);

            assertThat(attestation.titre()).startsWith("Compte rendu de destruction sur instruction");
            assertThat(texte(attestation)).contains("renseignements de l'usager " + USAGER,
                    "Aucune table de la portée n'a été conservée.").doesNotContain("Fin du contrat", "Signature");
        }

        @Test
        @DisplayName("DYN-05 : les heures de l'attestation sont celles du fuseau inscrit au journal")
        void heuresAuFuseauDeLEtablissement() {
            JournalDEffacement journal = JournalDEffacement.etablir(DestructionTest.finDeContrat(), "exploitation",
                    effacement(0), VANCOUVER);

            /*
             * L'heure attendue est lue aux règles du fuseau de la JVM qui exécute l'essai : la base des fuseaux évolue
             * (la Colombie-Britannique y passe à l'heure avancée permanente), et l'essai ne doit dépendre que de ceci —
             * l'heure est dite au fuseau de l'établissement, jamais en temps universel.
             */
            java.time.format.DateTimeFormatter heure = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            assertThat(texte(AttestationDeDestruction.de("Capitale-Nationale", journal)))
                    .contains("Début : " + heure.format(DEBUT.atZone(VANCOUVER)),
                            "Fin : " + heure.format(FIN.atZone(VANCOUVER)))
                    .doesNotContain("15:00:00");
        }

        @Test
        @DisplayName("un document porte un titre et des rubriques, copiées")
        void construction() {
            List<AttestationDeDestruction.Rubrique> rubriques = List.of(new AttestationDeDestruction.Rubrique("r", List.of()));
            assertThatThrownBy(() -> new AttestationDeDestruction(null, rubriques)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AttestationDeDestruction(" ", rubriques)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AttestationDeDestruction("t", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AttestationDeDestruction("t", List.of())).isInstanceOf(RegleMetierViolee.class);
            List<String> lignes = new ArrayList<>(List.of("a"));
            AttestationDeDestruction.Rubrique rubrique = new AttestationDeDestruction.Rubrique("r", lignes);
            lignes.add("b");
            assertThat(rubrique.lignes()).containsExactly("a");
        }
    }
}
