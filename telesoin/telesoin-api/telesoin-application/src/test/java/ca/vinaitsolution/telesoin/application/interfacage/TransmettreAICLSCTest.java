package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.LotICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La transmission à I-CLSC par lots (critère 2.6, ADR-0064) : réserver, consigner, déposer, redéposer. */
@DisplayName("Transmission à I-CLSC (ADR-0064)")
class TransmettreAICLSCTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T05:00:00Z");

    /** Les faits en attente; une réservation les retire, et deux réservations d'un même fait sont refusées. */
    private static final class Sources implements SourcesICLSC {
        final List<FaitICLSC> faits = new ArrayList<>();
        final Map<String, UUID> reserves = new LinkedHashMap<>();

        @Override
        public List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite) {
            return faits.stream().filter(fait -> !reserves.containsKey(fait.cle())).limit(limite).toList();
        }

        @Override
        public void reserver(LotICLSC lot, UUID message) {
            lot.faits().forEach(fait -> {
                if (reserves.putIfAbsent(fait.cle(), message) != null) {
                    throw new IllegalStateException("déjà réservé");
                }
            });
        }
    }

    /** Le serveur de fichiers du partenaire; {@code enPanne} le rend injoignable. */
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
    }

    private final Sources sources = new Sources();
    private final Depot depot = new Depot();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private TransmettreAICLSC transmettre;

    private static FaitICLSC fait(String cle, FaitICLSC.Nature nature, String detail) {
        return new FaitICLSC(cle, nature, "ICLSC-77", UUID.randomUUID(), MAINTENANT.minusSeconds(3600), "SAD|01",
                detail);
    }

    @BeforeEach
    void preparer() {
        AtomicLong suite = new AtomicLong();
        transmettre = new TransmettreAICLSC(new TransmettreAICLSC.Sorties(sources, depot, journal,
                new InterfacesEnMemoire.Chiffrement()), new ContinuiteEnMemoire.Transaction(),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC), () -> new UUID(0xA1, suite.incrementAndGet()));
    }

    private MessageDInterface seul() {
        assertThat(journal.messages).hasSize(1);
        return journal.messages.values().iterator().next();
    }

    @Test
    @DisplayName("les faits nouveaux partent en un lot déposé, consigné traité; un second passage n'envoie rien")
    void transmettre() {
        sources.faits.addAll(List.of(fait("DEM-EVT:1", FaitICLSC.Nature.OUVERTURE, "NOUVELLE"),
                fait("SRV-VER:1", FaitICLSC.Nature.INTERVENTION, "45")));
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(2, 0));
        MessageDInterface lot = seul();
        assertThat(lot.statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(lot.traitements()).extracting(MessageDInterface.Traitement::statut)
                .containsExactly(StatutDeMessage.EN_ATTENTE, StatutDeMessage.TRAITE);
        String fichier = lot.provenance().identifiantDeMessage() + ".tsi";
        assertThat(fichier).startsWith("ICLSC-SQ-CN-20270301050000-");
        String contenu = new String(depot.fichiers.get(fichier), StandardCharsets.UTF_8);
        assertThat(contenu).startsWith("EN|TSI1|SQ-CN|").contains("FA|OUVERTURE|DEM-EVT:1|ICLSC-77|")
                .contains("|SAD/01|45\n").contains("FIN|2|");
        assertThat(new String(journal.contenus.get(lot.identifiant()), StandardCharsets.UTF_8))
                .startsWith("chiffre:EN|TSI1");
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(0, 0));
        assertThat(depot.fichiers).hasSize(1);
    }

    @Test
    @DisplayName("un dépôt impossible laisse le lot en erreur, ses faits réservés; le passage suivant le redépose")
    void redeposer() {
        sources.faits.add(fait("DEM-EVT:1", FaitICLSC.Nature.OUVERTURE, "NOUVELLE"));
        depot.enPanne = true;
        transmettre.executer(ICI);
        MessageDInterface enErreur = seul();
        assertThat(enErreur.statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        assertThat(enErreur.dernier().description()).contains("IllegalStateException").doesNotContain("injoignable");
        assertThat(sources.reserves).containsKey("DEM-EVT:1");
        depot.enPanne = false;
        sources.faits.add(fait("DEM-EVT:2", FaitICLSC.Nature.FERMETURE, "FERMEE"));
        assertThat(transmettre.executer(ICI)).isEqualTo(new TransmettreAICLSC.Bilan(1, 1));
        assertThat(journal.messages.get(enErreur.identifiant()).statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(depot.fichiers).hasSize(2);
    }

    @Test
    @DisplayName("le suivi montre le flux sortant sans alerte de silence, et reprend un lot en erreur par son flux")
    void suiviEtReprise() {
        sources.faits.add(fait("DEM-EVT:1", FaitICLSC.Nature.OUVERTURE, "NOUVELLE"));
        depot.enPanne = true;
        transmettre.executer(ICI);
        SuivreLesInterfaces suivre = new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(journal,
                new InterfacesEnMemoire.Chiffrement(), List.of(), etablissement -> 24L,
                Map.of(TransmettreAICLSC.FLUX, transmettre)), null, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        ContexteAutorisation pilote = new ContexteAutorisation("pil.roy", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
        SuivreLesInterfaces.VueTableau tableau = suivre.tableau(pilote, 7);
        assertThat(tableau.flux()).singleElement().satisfies(flux -> {
            assertThat(flux.code()).isEqualTo("iclsc");
            assertThat(flux.direction()).isEqualTo("SORTANT");
            assertThat(flux.enErreur()).isEqualTo(1);
        });
        assertThat(tableau.alertes()).extracting(SuivreLesInterfaces.VueAlerte::nature).containsExactly("ERREURS");
        depot.enPanne = false;
        UUID lot = seul().identifiant();
        assertThat(suivre.reprendre(pilote, lot).message().statut()).isEqualTo("TRAITE");
        assertThat(seul().traitements().getLast().par()).isEqualTo("pil.roy");
        SuivreLesInterfaces sansFlux = new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(journal,
                new InterfacesEnMemoire.Chiffrement(), List.of(), etablissement -> 24L, null), null,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        depot.enPanne = true;
        sources.faits.add(fait("DEM-EVT:2", FaitICLSC.Nature.STATUT, "EN_COURS"));
        transmettre.executer(ICI);
        UUID second = journal.messages.values().stream().filter(MessageDInterface::peutEtreRepris).findFirst()
                .orElseThrow().identifiant();
        assertThatThrownBy(() -> sansFlux.reprendre(pilote, second)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("n'est plus offert");
    }

    @Test
    @DisplayName("un numéro de lot déjà employé arrête le passage avant tout dépôt")
    void numeroEnDouble() {
        sources.faits.add(fait("DEM-EVT:1", FaitICLSC.Nature.OUVERTURE, "NOUVELLE"));
        journal.course = true;
        assertThatThrownBy(() -> transmettre.executer(ICI)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("déjà employé");
        assertThat(depot.fichiers).isEmpty();
    }
}
