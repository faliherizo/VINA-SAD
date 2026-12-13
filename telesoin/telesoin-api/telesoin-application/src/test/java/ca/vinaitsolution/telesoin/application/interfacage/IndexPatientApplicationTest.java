package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.TraitementDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le dossier tenu à jour par l'index patient (3.1, 19.9) et la file des doublons (19.7), ADR-0065. */
@DisplayName("Index patient maître et doublons d'usagers (ADR-0065)")
class IndexPatientApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final IdentifiantValeur IPM = new IdentifiantValeur(UUID.randomUUID());
    private static final String NAM_LOUISE = "TREL48531216";
    private static final String NAM_PAUL = "GAGP48531216";
    private static final ContexteAutorisation SYSTEME = ContexteAutorisation.systeme(ICI);

    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Historique historique = new FicheUsagerEnMemoire.Historique();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers, historique);
    private final InterfacesEnMemoire.Doublons doublons = new InterfacesEnMemoire.Doublons();
    private final List<ValeurDeReferentiel> systemes = new ArrayList<>();
    private SynchroniserAvecLIndexPatient synchroniser;

    @BeforeEach
    void preparer() {
        systemes.add(new ValeurDeReferentiel(IPM, ICI, "systeme-source", "IPM", Libelles.francais("Index patient"), 1,
                true, null, new TreeMap<>(), null));
        synchroniser = new SynchroniserAvecLIndexPatient(new SynchroniserAvecLIndexPatient.Registres(usagers, fiches,
                historique, doublons), etablissement -> systemes, UUID::randomUUID);
    }

    private static String pid(String ipm, String nam, String nom) {
        return "PID|1||" + ipm + "^^^IPM^PI" + (nam == null ? "" : "~" + nam + "^^^RAMQ^JHN") + "||" + nom
                + "^Louise||19480312\r";
    }

    private String traiter(String evenement, String suite) {
        MessageHl7 message = MessageHl7.analyser("MSH|^~\\&|IPM|RSS|TELESOIN|CN|20270301100000||ADT^" + evenement
                + "|M-" + UUID.randomUUID() + "|P|2.5\r" + suite);
        return synchroniser.traiter(SYSTEME, new TraitementDeMessage.Recu(UUID.randomUUID(),
                new FluxHl7("ipm", ICI, Set.of("IPM"), SynchroniserAvecLIndexPatient.CODE), message, MAINTENANT));
    }

    private Usager inscrire(String nam, String nom) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, "Louise",
                LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        return usager;
    }

    private IdentifiantUsager porteur(String ipm) {
        return fiches.porteurDeLIdentifiant(SYSTEME, new IdentifiantSource(IPM, ipm)).orElseThrow();
    }

    @Test
    @DisplayName("A28 crée le dossier et porte l'identifiant de l'index; A31 met à jour l'identité, historisée")
    void creerPuisMettreAJour() {
        assertThat(synchroniser.code()).isEqualTo("index-patient");
        assertThat(traiter("A28", pid("P-1", NAM_LOUISE, "Tremblay"))).isEqualTo("Dossier créé depuis l'index patient.");
        IdentifiantUsager louise = porteur("P-1");
        assertThat(usagers.parIdentifiant(SYSTEME, louise).orElseThrow().source()).isEqualTo(SourceUsager.INDEX_PATIENT);
        assertThat(traiter("A31", pid("P-1", NAM_LOUISE, "Tremblay-Côté"))).startsWith("Identité mise à jour (1");
        assertThat(usagers.parIdentifiant(SYSTEME, louise).orElseThrow().nom()).isEqualTo("Tremblay-Côté");
        assertThat(historique.modifications).anyMatch(modification -> modification.auteur().equals(
                "systeme:index-patient"));
        assertThat(traiter("A08", pid("P-1", NAM_LOUISE, "Tremblay-Côté"))).isEqualTo("Identité inchangée.");
        assertThat(traiter("A08", pid("P-1", null, "Tremblay"))).contains("Identité incomplète");
    }

    @Test
    @DisplayName("A04 rapproche par le NAM un dossier existant et y porte l'identifiant; sans NAM, rien ne se crée")
    void rapprocher() {
        Usager louise = inscrire(NAM_LOUISE, "Tremblay");
        assertThat(traiter("A04", pid("P-7", NAM_LOUISE, "Tremblay"))).startsWith("Dossier rapproché par le NAM");
        assertThat(porteur("P-7")).isEqualTo(louise.identifiant());
        assertThatThrownBy(() -> traiter("A28", pid("P-9", null, "Inconnue"))).isInstanceOf(RefusHl7.class)
                .hasMessageContaining("NAM, nom, prénom");
    }

    @Test
    @DisplayName("un NAM reçu qui est celui d'un autre dossier n'écrase rien : il propose un doublon, une fois")
    void namDUnAutre() {
        traiter("A28", pid("P-1", NAM_LOUISE, "Tremblay"));
        Usager paul = inscrire(NAM_PAUL, "Gagnon");
        assertThat(traiter("A31", pid("P-1", NAM_PAUL, "Gagnon"))).contains("Doublon proposé")
                .contains("n'est pas mise à jour");
        assertThat(traiter("A31", pid("P-1", NAM_PAUL, "Gagnon"))).contains("déjà connu");
        assertThat(doublons.doublons.values()).singleElement().satisfies(doublon -> {
            assertThat(doublon.origine()).isEqualTo(DoublonDUsagers.Origine.RAPPROCHEMENT);
            assertThat(doublon.verse()).isEqualTo(paul.identifiant());
        });
    }

    @Test
    @DisplayName("A47 remplace l'identifiant de l'index; un identifiant précédent inconnu est une erreur 204")
    void changerDIdentifiant() {
        traiter("A28", pid("P-1", NAM_LOUISE, "Tremblay"));
        IdentifiantUsager louise = porteur("P-1");
        assertThat(traiter("A47", pid("P-2", NAM_LOUISE, "Tremblay") + "MRG|P-1^^^IPM\r"))
                .isEqualTo("Identifiant de l'index remplacé.");
        assertThat(porteur("P-2")).isEqualTo(louise);
        assertThat(fiches.porteurDeLIdentifiant(SYSTEME, new IdentifiantSource(IPM, "P-1"))).isEmpty();
        assertThat(traiter("A47", pid("P-3", null, "Tremblay") + "MRG|P-2^^^IPM\r")).contains("remplacé");
        assertThatThrownBy(() -> traiter("A47", pid("P-4", null, "X") + "MRG|P-404^^^IPM\r"))
                .isInstanceOf(RefusHl7.class).hasMessageContaining("MRG-1");
    }

    @Test
    @DisplayName("A40 : doublon proposé si les deux dossiers sont ici; rattachement si seul le versé l'est; sinon rien")
    void fusion() {
        traiter("A28", pid("P-1", NAM_LOUISE, "Tremblay"));
        traiter("A28", pid("P-2", NAM_PAUL, "Gagnon"));
        assertThat(traiter("A40", pid("P-1", null, "Tremblay") + "MRG|P-2^^^IPM\r")).contains("Fusion reçue");
        assertThat(doublons.doublons.values()).singleElement().satisfies(doublon -> {
            assertThat(doublon.conserve()).isEqualTo(porteur("P-1"));
            assertThat(doublon.verse()).isEqualTo(porteur("P-2"));
            assertThat(doublon.message()).isPresent();
        });
        assertThat(traiter("A40", pid("P-8", null, "X") + "MRG|P-404^^^IPM\r")).startsWith("Sans incidence");
        IdentifiantUsager paul = porteur("P-2");
        assertThat(traiter("A40", pid("P-9", null, "Gagnon") + "MRG|P-2^^^IPM\r")).contains("rattaché");
        assertThat(porteur("P-9")).isEqualTo(paul);
    }

    @Test
    @DisplayName("A24 lie deux dossiers en un doublon proposé; A37 l'écarte, ou annule la fusion décidée")
    void lienEtDeliaison() {
        traiter("A28", pid("P-1", NAM_LOUISE, "Tremblay"));
        traiter("A28", pid("P-2", NAM_PAUL, "Gagnon"));
        assertThat(traiter("A24", pid("P-1", null, "T") + pid("P-404", null, "X"))).startsWith("Sans incidence");
        assertThat(traiter("A24", pid("P-1", null, "T") + pid("P-1", null, "T"))).startsWith("Sans incidence");
        assertThat(traiter("A24", pid("P-1", null, "T") + pid("P-2", null, "G"))).contains("A24");
        assertThat(traiter("A37", pid("P-1", null, "T") + pid("P-2", null, "G"))).startsWith("1 doublon(s) défait(s)");
        assertThat(doublons.doublons.values()).singleElement().extracting(DoublonDUsagers::etat)
                .isEqualTo(DoublonDUsagers.Etat.ECARTE);
        traiter("A40", pid("P-1", null, "T") + "MRG|P-2^^^IPM\r");
        DoublonDUsagers propose = doublons.doublons.values().stream()
                .filter(doublon -> doublon.etat() == DoublonDUsagers.Etat.PROPOSE).findFirst().orElseThrow();
        doublons.decider(propose.fusionner("Même personne", "pil", MAINTENANT));
        assertThat(traiter("A37", pid("P-1", null, "T") + pid("P-2", null, "G"))).startsWith("1 doublon(s)");
        assertThat(doublons.doublons.get(propose.identifiant()).etat()).isEqualTo(DoublonDUsagers.Etat.ANNULE);
        assertThat(traiter("A37", pid("P-1", null, "T") + pid("P-404", null, "X"))).startsWith("Sans incidence");
    }

    @Test
    @DisplayName("sans système source IPM actif au référentiel, le message est en erreur")
    void sansSystemeIpm() {
        systemes.clear();
        systemes.add(new ValeurDeReferentiel(IPM, ICI, "systeme-source", "IPM", Libelles.francais("Index"), 1, false,
                null, new TreeMap<>(), null));
        assertThatThrownBy(() -> traiter("A28", pid("P-1", NAM_LOUISE, "Tremblay"))).isInstanceOf(RefusHl7.class)
                .hasMessageContaining("IPM");
        systemes.clear();
        systemes.add(new ValeurDeReferentiel(IPM, ICI, "systeme-source", "INDEX", Libelles.francais("Index"), 1, true,
                null, new TreeMap<>(), "IPM"));
        assertThat(traiter("A28", "PID|1||P-1^^^IPM~" + NAM_LOUISE + "^^^RAMQ||Tremblay^Louise||19480312\r"))
                .contains("créé");
    }

    @Test
    @DisplayName("la file des doublons : fusionner, écarter, annuler, chaque geste motivé, sous permission")
    void fileDesDoublons() {
        Usager louise = inscrire(NAM_LOUISE, "Tremblay");
        Usager paul = inscrire(NAM_PAUL, "Gagnon");
        DoublonDUsagers doublon = new DoublonDUsagers(UUID.randomUUID(), ICI, louise.identifiant(), paul.identifiant(),
                DoublonDUsagers.Origine.LIEN_A24, null, MAINTENANT, null);
        DoublonDUsagers orphelin = new DoublonDUsagers(UUID.randomUUID(), ICI, louise.identifiant(),
                new IdentifiantUsager(UUID.randomUUID()), DoublonDUsagers.Origine.FUSION_A40, null, MAINTENANT, null);
        doublons.signaler(doublon);
        doublons.signaler(orphelin);
        GererLesDoublonsDUsagers gerer = new GererLesDoublonsDUsagers(doublons, usagers,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC),
                ca.vinaitsolution.telesoin.application.doubles.CompteEtFusionEnMemoire.sansConsequence());
        ContexteAutorisation commis = new ContexteAutorisation("commis", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INSCRIPTION));
        List<GererLesDoublonsDUsagers.VueDoublon> file = gerer.doublons(commis, true);
        assertThat(file).hasSize(2);
        assertThat(file.getFirst().conserve().nom()).isEqualTo("Tremblay, Louise");
        assertThat(file.getLast().verse().nom()).isEqualTo("Dossier introuvable");
        UUID id = doublon.identifiant();
        assertThat(gerer.fusionner(commis, id, "Même NAM au DCI").etat()).isEqualTo("FUSIONNE");
        GererLesDoublonsDUsagers.VueDoublon annule = gerer.annuler(commis, id, "Jumelles");
        assertThat(annule.etat()).isEqualTo("ANNULE");
        assertThat(annule.decisions()).extracting(GererLesDoublonsDUsagers.VueDecision::par)
                .containsExactly("commis", "commis");
        assertThat(gerer.ecarter(commis, orphelin.identifiant(), "Erreur de l'index").libelleEtat()).contains("distinctes");
        assertThat(gerer.doublons(commis, true)).isEmpty();
        assertThatThrownBy(() -> gerer.ecarter(commis, id, "x")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> gerer.fusionner(commis, UUID.randomUUID(), "x"))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.doublons(new ContexteAutorisation("inf", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT)), false)).isInstanceOf(AccesRefuse.class);
    }
}
