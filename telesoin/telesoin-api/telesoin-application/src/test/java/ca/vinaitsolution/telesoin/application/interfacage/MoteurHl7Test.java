package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.EnTeteHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.TraitementDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le moteur d'interface HL7 v2 : consigner, traiter, accuser, déjouer les doublons, reprendre (19.3 à 19.6). */
@DisplayName("Moteur d'interface HL7 v2 (ADR-0063)")
class MoteurHl7Test {

    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final Instant MAINTENANT = Instant.parse("2026-11-24T13:31:00Z");
    static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    static final FluxHl7 FLUX = new FluxHl7("adt-chu", ICI, Set.of("DCI_CHU"));

    static String adt(String evenement, String identifiant) {
        return "MSH|^~\\&|DCI_CHU|CHU|TELESOIN|CN|20261124083000-0500||ADT^" + evenement + "|" + identifiant + "|P|2.5\r"
                + "PID|1||R-77^^^DCI_CHU\rPV1|1|I\r";
    }

    private final InterfacesEnMemoire.Messages depot = new InterfacesEnMemoire.Messages();
    private final InterfacesEnMemoire.Compteur compteur = new InterfacesEnMemoire.Compteur();
    private final List<String> traites = new ArrayList<>();
    private Supplier<String> issue = () -> "Fait.";
    private boolean actif = true;
    private MoteurHl7 moteur;

    @BeforeEach
    void preparer() {
        AtomicLong suite = new AtomicLong();
        TraitementDeMessage traitement = new TraitementDeMessage() {
            @Override
            public boolean prendEnCharge(EnTeteHl7 entete) {
                return "ADT".equals(entete.type());
            }

            @Override
            public String traiter(ContexteAutorisation contexte, Recu recu) {
                traites.add(recu.message().entete().identifiant());
                return issue.get();
            }
        };
        moteur = new MoteurHl7(new MoteurHl7.Journal(depot, new InterfacesEnMemoire.Chiffrement(),
                new ContinuiteEnMemoire.Transaction(), compteur), new MoteurHl7.Traitements(List.of(traitement),
                etablissement -> actif, etablissement -> TORONTO), Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0x17, suite.incrementAndGet()));
    }

    private MessageDInterface seul() {
        assertThat(depot.messages).hasSize(1);
        return depot.messages.values().iterator().next();
    }

    @Test
    @DisplayName("un message admis est traité, consigné chiffré, compté, puis accusé AA")
    void accepte() {
        String accuse = moteur.recevoir(FLUX, adt("A01", "M1"));
        assertThat(accuse).startsWith("MSH|^~\\&|TELESOIN|CN|DCI_CHU|CHU|20261124083100-0500||ACK^A01^ACK|")
                .contains("\rMSA|AA|M1|\r").doesNotContain("ERR");
        MessageDInterface message = seul();
        assertThat(message.statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(message.provenance().dateDuMessage()).contains(Instant.parse("2026-11-24T13:30:00Z"));
        assertThat(message.dernier().description()).isEqualTo("Fait.");
        assertThat(new String(depot.contenus.get(message.identifiant()), StandardCharsets.UTF_8))
                .startsWith("chiffre:MSH|");
        assertThat(message.empreinte()).isEqualTo(MoteurHl7.empreinte(adt("A01", "M1")));
        assertThat(compteur.comptes).containsExactly("adt-chu:TRAITE");
    }

    @Test
    @DisplayName("illisible, version, source, module, type : rejet AR consigné avec son code et son segment")
    void rejets() {
        assertThat(moteur.recevoir(FLUX, "bonjour")).contains("MSA|AR||Le message doit commencer");
        assertThat(seul().provenance().source()).isEqualTo("inconnue");
        assertThat(seul().provenance().identifiantDeMessage()).startsWith("illisible-");
        depot.messages.clear();
        assertThat(moteur.recevoir(FLUX, adt("A01", "M2").replace("|2.5\r", "|2.2\r")))
                .as("ADR-0152 : MSH-10 lu, repris en MSA-2 malgré l'en-tête refusé")
                .contains("MSA|AR|M2|Version HL7").contains("203^Unsupported version id");
        assertThat(seul().provenance().source()).isEqualTo("DCI_CHU");
        assertThat(seul().statut()).isEqualTo(StatutDeMessage.REJETE);
        assertThat(moteur.recevoir(FLUX, adt("A01", ""))).as("sans MSH-10, rien à reprendre")
                .contains("MSA|AR||MSH-10 (identifiant de contrôle) est requis.");
        assertThat(moteur.recevoir(FLUX, adt("A01", "M3").replace("|DCI_CHU|CHU|", "|AUTRE|CHU|")))
                .contains("MSA|AR|M3|Application émettrice « AUTRE » non autorisée");
        assertThat(moteur.recevoir(FLUX, adt("A01", "M4").replace("ADT^A01", "ORU^R01")))
                .contains("MSA|AR|M4|Type de message « ORU\\S\\R01 » non pris en charge")
                .contains("200^Unsupported message type");
        assertThat(moteur.recevoir(new FluxHl7("ipm", ICI, Set.of("DCI_CHU"), "index-patient"), adt("A01", "M6")))
                .contains("MSA|AR|M6|Type de message").contains("200^Unsupported message type");
        actif = false;
        assertThat(moteur.recevoir(FLUX, adt("A01", "M5"))).contains("MSA|AR|M5|Les interfaces ne sont pas activées");
        assertThat(traites).isEmpty();
        assertThat(depot.messages.values()).extracting(MessageDInterface::statut).containsOnly(StatutDeMessage.REJETE);
    }

    @Test
    @DisplayName("un contenu en défaut est consigné en erreur (AE avec ERR); une panne du traitement aussi (207)")
    void erreurs() {
        issue = () -> {
            throw RefusHl7.erreur(CodeDErreurHl7.IDENTIFIANT_INCONNU, "PID", "Usager inconnu.");
        };
        assertThat(moteur.recevoir(FLUX, adt("A01", "M1"))).contains("MSA|AE|M1|Usager inconnu.")
                .contains("ERR|PID^1^^204&Unknown key identifier");
        assertThat(seul().statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        depot.messages.clear();
        issue = () -> {
            throw new IllegalStateException("base clinique indisponible");
        };
        assertThat(moteur.recevoir(FLUX, adt("A01", "M2"))).contains("MSA|AE|M2|Erreur interne au traitement")
                .doesNotContain("base clinique");
        assertThat(seul().dernier().code()).contains(CodeDErreurHl7.ERREUR_INTERNE);
        assertThat(compteur.comptes).contains("adt-chu:PANNE:IllegalStateException");
    }

    @Test
    @DisplayName("un message déjà traité qui revient : même accusé, doublon consigné, rien de retraité")
    void doublon() {
        moteur.recevoir(FLUX, adt("A01", "M1"));
        assertThat(moteur.recevoir(FLUX, adt("A01", "M1"))).contains("MSA|AA|M1|");
        assertThat(traites).containsExactly("M1");
        assertThat(seul().doublons()).isEqualTo(1);
        assertThat(seul().statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(moteur.recevoir(FLUX, adt("A01", "M1").replace("PV1|1|I", "PV1|1|O")))
                .contains("MSA|AR|M1|MSH-10 déjà employé");
        assertThat(seul().doublons()).isEqualTo(2);
        assertThat(seul().dernier().description()).isEqualTo("Fait.");
    }

    @Test
    @DisplayName("un message en erreur que l'émetteur réémet est repris; le manuel aussi, et une nouvelle erreur s'y ajoute")
    void reprises() {
        issue = () -> {
            throw RefusHl7.erreur(CodeDErreurHl7.IDENTIFIANT_INCONNU, "PID", "Usager inconnu.");
        };
        moteur.recevoir(FLUX, adt("A01", "M1"));
        assertThat(moteur.recevoir(FLUX, adt("A01", "M1"))).contains("MSA|AE|M1|");
        assertThat(seul().reprises()).isEqualTo(1);
        issue = () -> {
            throw new IllegalStateException("panne");
        };
        assertThat(moteur.reprendre(FLUX, seul(), "pilote").dernier().code()).contains(CodeDErreurHl7.ERREUR_INTERNE);
        issue = () -> "Changement signalé.";
        assertThat(moteur.recevoir(FLUX, adt("A01", "M1"))).contains("MSA|AA|M1|");
        MessageDInterface repris = seul();
        assertThat(repris.statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(repris.reprises()).isEqualTo(3);
        assertThat(repris.traitements().getLast().par()).isEqualTo("systeme");
        assertThat(traites).containsExactly("M1", "M1", "M1", "M1");
    }

    @Test
    @DisplayName("journal indisponible ou course perdue : AR « réémettez », rien de perdu ni d'accusé AA")
    void indisponible() {
        depot.enPanne = true;
        assertThat(moteur.recevoir(FLUX, adt("A01", "M1"))).contains("MSA|AR|M1|Réception momentanément impossible");
        assertThat(moteur.recevoir(FLUX, "illisible")).contains("MSA|AR||Réception momentanément impossible");
        assertThat(compteur.comptes).containsExactly("adt-chu:PANNE:IllegalStateException", "adt-chu:INDISPONIBLE",
                "adt-chu:INDISPONIBLE");
        depot.enPanne = false;
        depot.course = true;
        assertThat(moteur.recevoir(FLUX, adt("A01", "M2"))).contains("MSA|AR|M2|");
        assertThat(depot.messages).isEmpty();
    }

    @Test
    @DisplayName("un horodatage MSH-7 illisible n'empêche pas le traitement : la date reste inconnue")
    void horodatageIllisible() {
        assertThat(moteur.recevoir(FLUX, adt("A01", "M1").replace("20261124083000-0500", "hier")))
                .contains("MSA|AA|M1|");
        assertThat(seul().provenance().dateDuMessage()).isEmpty();
    }
}
