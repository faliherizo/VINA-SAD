package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.GabaritHl7ICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La transmission des statistiques à I-CLSC (addenda 1, Q6, Q7, Q22, Q23; ADR-0170) : HL7 v2.x par MLLP vers l'engin
 * Mirth, repli par fichier de lot HL7, reprise à l'identique.
 */
@DisplayName("Transmission des statistiques à I-CLSC (ADR-0170)")
class TransmettreAICLSCTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T05:00:00Z");

    /** Les statistiques en attente; une réservation les retire, et deux réservations d'une même sont refusées. */
    private static final class Sources implements SourcesICLSC {
        final List<FaitICLSC> faits = new ArrayList<>();
        final Map<String, String> reserves = new LinkedHashMap<>();

        @Override
        public List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite) {
            return faits.stream().filter(fait -> !reserves.containsKey(fait.cle())).limit(limite).toList();
        }

        @Override
        public void reserver(IdentifiantEtablissement etablissement, FaitICLSC fait, String controle, UUID message) {
            if (reserves.putIfAbsent(fait.cle(), controle) != null) {
                throw new IllegalStateException("déjà réservé");
            }
        }
    }

    /** L'engin Mirth simulé : il accuse selon {@code reponse}, ou ne répond pas. */
    private static final class Mirth implements EmetteurHl7 {
        final List<String> recus = new ArrayList<>();
        Optional<CodeDAccuse> reponse = Optional.of(CodeDAccuse.AA);

        @Override
        public String envoyer(String message) {
            CodeDAccuse code = reponse.orElseThrow(() -> new IllegalStateException("Mirth ne répond pas"));
            recus.add(message);
            return "MSH|^~\\&|MIRTH|ICLSC|TELESOIN|SQ-CN|20270301||ACK|A1|P|2.5\rMSA|" + code + "|"
                    + MessageHl7.analyser(message).exiger("MSH").champ(10) + "|Segment FT1 incomplet\r";
        }
    }

    /** Le serveur de fichiers du repli; {@code enPanne} le rend injoignable. */
    private static final class Depot implements DepotDeFichiers {
        final Map<String, byte[]> fichiers = new LinkedHashMap<>();
        boolean enPanne;

        @Override
        public void deposer(String nom, byte[] contenu) {
            if (enPanne) {
                throw new IllegalStateException("serveur injoignable");
            }
            fichiers.put(nom, contenu);
        }

        String seul() {
            assertThat(fichiers).hasSize(1);
            return new String(fichiers.values().iterator().next(), StandardCharsets.UTF_8);
        }
    }

    private final Sources sources = new Sources();
    private final Mirth mirth = new Mirth();
    private final Depot depot = new Depot();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private TransmettreAICLSC transmettre;

    private static FaitICLSC fait(String cle, FaitICLSC.Nature nature) {
        return new FaitICLSC(cle, nature, "ICLSC-77", UUID.randomUUID(), MAINTENANT.minusSeconds(3600), "SAD|01",
                new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.DIRECTE, "inf.roy", "REALISE", 45));
    }

    @BeforeEach
    void preparer() {
        AtomicLong suite = new AtomicLong();
        transmettre = new TransmettreAICLSC(new TransmettreAICLSC.Sorties(sources, mirth, depot, journal,
                new InterfacesEnMemoire.Chiffrement()), new TransmettreAICLSC.Reglage(
                GabaritHl7ICLSC.hypotheseParDefaut(), etablissement -> ZoneId.of("America/Toronto"),
                () -> new UUID(0xA1B2C3D4E5F60718L, suite.incrementAndGet())), new ContinuiteEnMemoire.Transaction(),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private List<StatutDeMessage> statuts() {
        return journal.messages.values().stream().map(MessageDInterface::statut).toList();
    }

    @Test
    @DisplayName("Q6/Q7 : chaque statistique part en HL7 par MLLP, accusée AA, une seule fois; aucun fichier")
    void direct() {
        sources.faits.addAll(List.of(fait("SRV-VER:1", FaitICLSC.Nature.INTERVENTION),
                fait("SRV-VER:2", FaitICLSC.Nature.CORRECTION)));

        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(2, 0, 0));

        assertThat(mirth.recus).hasSize(2);
        assertThat(MessageHl7.analyser(mirth.recus.getFirst()).exiger("FT1").champ(6)).isEqualTo("CG");
        assertThat(MessageHl7.analyser(mirth.recus.getLast()).exiger("FT1").champ(6)).isEqualTo("AJ");
        assertThat(statuts()).containsExactly(StatutDeMessage.TRAITE, StatutDeMessage.TRAITE);
        MessageDInterface premier = journal.messages.values().iterator().next();
        assertThat(premier.direction()).isEqualTo(DirectionDeMessage.SORTANT);
        assertThat(premier.flux()).isEqualTo("iclsc");
        assertThat(premier.provenance().type()).isEqualTo("DFT^P03^DFT_P03");
        assertThat(premier.provenance().version()).isEqualTo("2.5");
        assertThat(premier.provenance().identifiantDeMessage()).isEqualTo("07180000000000000001")
                .isEqualTo(sources.reserves.get("SRV-VER:1"));
        assertThat(premier.dernier().description()).contains("accusé AA");
        assertThat(new String(journal.contenus.get(premier.identifiant()), StandardCharsets.UTF_8))
                .startsWith("chiffre:MSH|");
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(0, 0, 0));
        assertThat(mirth.recus).hasSize(2);
        assertThat(depot.fichiers).isEmpty();
    }

    @Test
    @DisplayName("un refus de l'engin (AE) reste en erreur avec son explication et se remet; AR est un rejet")
    void refusDeLEngin() {
        sources.faits.add(fait("SRV-VER:1", FaitICLSC.Nature.INTERVENTION));
        mirth.reponse = Optional.of(CodeDAccuse.AE);
        transmettre.executer(ICI);
        assertThat(statuts()).containsExactly(StatutDeMessage.EN_ERREUR);
        assertThat(journal.messages.values().iterator().next().dernier().description())
                .isEqualTo("Refusé par l'engin d'intégration (AE) : Segment FT1 incomplet");
        assertThat(depot.fichiers).as("un refus n'est pas une indisponibilité : pas de repli").isEmpty();

        mirth.reponse = Optional.of(CodeDAccuse.AA);
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(0, 1, 0));
        assertThat(statuts()).containsExactly(StatutDeMessage.TRAITE);
        assertThat(mirth.recus.get(0)).as("remis à l'identique").isEqualTo(mirth.recus.get(1));

        sources.faits.add(fait("SRV-VER:2", FaitICLSC.Nature.INTERVENTION));
        mirth.reponse = Optional.of(CodeDAccuse.AR);
        transmettre.executer(ICI);
        assertThat(statuts()).containsExactly(StatutDeMessage.TRAITE, StatutDeMessage.REJETE);
    }

    @Test
    @DisplayName("Q6 : l'engin injoignable, ce message et les suivants partent ensemble par fichier de lot HL7")
    void repliParFichier() {
        sources.faits.addAll(List.of(fait("SRV-VER:1", FaitICLSC.Nature.INTERVENTION),
                fait("SRV-VER:2", FaitICLSC.Nature.INTERVENTION)));
        mirth.reponse = Optional.empty();

        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(2, 0, 2));

        assertThat(mirth.recus).isEmpty();
        String nom = depot.fichiers.keySet().iterator().next();
        assertThat(nom).startsWith("ICLSC-SQ-CN-20270301050000-").endsWith(".hl7");
        String fichier = depot.seul();
        assertThat(fichier).startsWith("FHS|^~\\&|TELESOIN|SQ-CN|ICLSC|MIRTH|").contains("\rBTS|2\rFTS|1\r")
                .contains("07180000000000000001").contains("07180000000000000002");
        assertThat(statuts()).containsExactly(StatutDeMessage.TRAITE, StatutDeMessage.TRAITE);
        assertThat(journal.messages.values()).allSatisfy(message -> assertThat(message.dernier().description())
                .isEqualTo("Canal MLLP indisponible (IllegalStateException) : remis par fichier " + nom + "."));
    }

    @Test
    @DisplayName("l'engin et le dépôt indisponibles : les messages restent en erreur, puis sont remis par MLLP")
    void rienNeSePerd() {
        sources.faits.add(fait("SRV-VER:1", FaitICLSC.Nature.INTERVENTION));
        mirth.reponse = Optional.empty();
        depot.enPanne = true;
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(1, 0, 0));
        assertThat(statuts()).containsExactly(StatutDeMessage.EN_ERREUR);
        assertThat(journal.messages.values().iterator().next().dernier().description())
                .contains("Canal MLLP indisponible").contains("dépôt impossible (IllegalStateException)")
                .contains("conservé");
        assertThat(sources.reserves).containsKey("SRV-VER:1");

        mirth.reponse = Optional.of(CodeDAccuse.AA);
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(0, 1, 0));
        assertThat(statuts()).containsExactly(StatutDeMessage.TRAITE);
        assertThat(depot.fichiers).isEmpty();
    }

    @Test
    @DisplayName("le suivi montre le flux sortant et reprend un message par son flux, par fichier si l'engin se tait")
    void suiviEtReprise() {
        sources.faits.add(fait("SRV-VER:1", FaitICLSC.Nature.INTERVENTION));
        mirth.reponse = Optional.of(CodeDAccuse.AE);
        transmettre.executer(ICI);
        SuivreLesInterfaces suivre = new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(journal,
                new InterfacesEnMemoire.Chiffrement(), List.of(), etablissement -> 24L,
                Map.of(TransmettreAICLSC.FLUX, transmettre)), null, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        ContexteAutorisation pilote = new ContexteAutorisation("pil.roy", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
        assertThat(suivre.tableau(pilote, 7).flux()).singleElement().satisfies(flux -> {
            assertThat(flux.code()).isEqualTo("iclsc");
            assertThat(flux.direction()).isEqualTo("SORTANT");
            assertThat(flux.enErreur()).isEqualTo(1);
        });
        mirth.reponse = Optional.empty();
        UUID message = journal.messages.keySet().iterator().next();
        assertThat(suivre.reprendre(pilote, message).message().statut()).isEqualTo("TRAITE");
        assertThat(journal.messages.get(message).dernier().par()).isEqualTo("pil.roy");
        assertThat(depot.seul()).contains("\rBTS|1\r");
    }

    @Test
    @DisplayName("un lot TSI1 consigné avant l'ADR-0170 se redépose tel quel, jamais par MLLP")
    void lotTsi1Anterieur() {
        UUID lot = UUID.randomUUID();
        journal.consigner(new MessageDInterface(lot, ICI, TransmettreAICLSC.FLUX, DirectionDeMessage.SORTANT,
                new MessageDInterface.Provenance(MoteurHl7.APPLICATION, TransmettreAICLSC.TYPE_DU_LOT_TSI1, "ICLSC-L-1",
                        "TSI1", Optional.of(MAINTENANT)), MAINTENANT, "e".repeat(64), List.of(new MessageDInterface
                .Traitement(StatutDeMessage.EN_ATTENTE, CodeDAccuse.AE, Optional.empty(), "", "", "systeme",
                MAINTENANT))), new InterfacesEnMemoire.Chiffrement().chiffrer(ICI,
                "EN|TSI1|SQ-CN\n".getBytes(StandardCharsets.UTF_8)));
        depot.enPanne = true;
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(0, 1, 0));
        assertThat(journal.messages.get(lot).statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        assertThat(journal.messages.get(lot).dernier().description()).contains("Dépôt impossible");

        depot.enPanne = false;
        transmettre.executer(ICI);
        assertThat(journal.messages.get(lot).statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(depot.fichiers).containsOnlyKeys("ICLSC-L-1.tsi");
        assertThat(depot.seul()).isEqualTo("EN|TSI1|SQ-CN\n");
        assertThat(mirth.recus).isEmpty();
    }

    @Test
    @DisplayName("un identifiant de contrôle déjà employé arrête le passage avant tout envoi")
    void controleEnDouble() {
        sources.faits.add(fait("SRV-VER:1", FaitICLSC.Nature.INTERVENTION));
        journal.course = true;
        assertThatThrownBy(() -> transmettre.executer(ICI)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("déjà employé");
        assertThat(mirth.recus).isEmpty();
        assertThat(sources.reserves).isEmpty();
    }
}
