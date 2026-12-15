package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReceptionICLSCEnMemoire;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Réception depuis I-CLSC et décisions de l'équipe (19.8, ADR-0112) : ce que les scénarios US-467 ne disent pas. */
@DisplayName("Recevoir d'I-CLSC (ADR-0112)")
class RecevoirDICLSCTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final IdentifiantValeur ICLSC = new IdentifiantValeur(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    private final ReceptionICLSCEnMemoire.Depot depot = new ReceptionICLSCEnMemoire.Depot();
    private final ReceptionICLSCEnMemoire.Faits faits = new ReceptionICLSCEnMemoire.Faits();
    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers,
            new FicheUsagerEnMemoire.Historique());
    private final List<ValeurDeReferentiel> systemes = new ArrayList<>();
    private final Set<IdentifiantUsager> horsPortee = new HashSet<>();
    private RecevoirDICLSC recevoir;
    private TraiterLesFaitsDICLSC traiter;
    private IdentifiantUsager louise;

    @BeforeEach
    void preparer() {
        systemes.add(new ValeurDeReferentiel(ICLSC, ICI, "systeme-source", "I", Libelles.francais("I-CLSC"), 1, true,
                null, new TreeMap<>(), "ICLSC"));
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        recevoir = new RecevoirDICLSC(new RecevoirDICLSC.Entrees(depot, journal, new InterfacesEnMemoire.Chiffrement(),
                new ContinuiteEnMemoire.Transaction()), new RecevoirDICLSC.Registres(faits, fiches, usagers,
                etablissement -> systemes), horloge, UUID::randomUUID);
        traiter = new TraiterLesFaitsDICLSC(new TraiterLesFaitsDICLSC.Sources(faits, usagers, fiches,
                new PorteeDAccesAuDossier() {
                    @Override
                    public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission,
                                                         IdentifiantUsager usager) {
                        exiger(contexte, permission, usager);
                        // Ces essais ne portent pas sur l'établissement de l'usager (C-2026-006) : tout usager y est inscrit.
                        return UsagerInscrit.exiger(contexte, usager, (session, vise) -> true);
                    }

                    @Override
                    public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             AccesAuDossier.Action action) {
                        exiger(contexte, action.permission(), usager);
                    }

                    @Override
                    public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
                        if (horsPortee.contains(usager)) {
                            throw new AccesRefuse("Hors de vos équipes.");
                        }
                    }
                }, new ContinuiteEnMemoire.Transaction()), recevoir, horloge);
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT,
                "a");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
    }

    private static String identifiant(String cle, String iclsc) {
        return "FA|IDENTIFIANT|" + cle + "|" + iclsc + "||2027-02-28T14:00:00Z||TREL48531216";
    }

    private MessageDInterface seul() {
        return journal.messages.values().iterator().next();
    }

    @Test
    @DisplayName("au dépôt commun, le lot d'un autre établissement de la plateforme l'attend, même altéré")
    void lotDAutrui() {
        IdentifiantEtablissement autre = new IdentifiantEtablissement("AUTRE");
        depot.deposer("A.tsi", ReceptionICLSCEnMemoire.lot("L-8", autre.code(), identifiant("K1", "I-1")));
        depot.deposer("B.tsi", "EN|TSI1|AUTRE|L-7");

        assertThat(recevoir.executer(ICI, Set.of(ICI, autre))).isEqualTo(new RecevoirDICLSC.Bilan(0, 0));
        assertThat(journal.messages).isEmpty();
        assertThat(depot.aRecevoir()).containsExactly("A.tsi", "B.tsi");

        assertThat(recevoir.executer(autre, Set.of(ICI, autre)).lots()).isEqualTo(2);
        assertThat(journal.messages.values()).extracting(MessageDInterface::etablissement).containsOnly(autre);
        assertThat(depot.aRecevoir()).isEmpty();
    }

    @Test
    @DisplayName("un lot d'un établissement inconnu de la plateforme est rejeté; un autre contenu sous le même numéro est refusé")
    void rejets() {
        depot.deposer("A.tsi", ReceptionICLSCEnMemoire.lot("L-9", "AUTRE", identifiant("K1", "I-1")));
        recevoir.executer(ICI, Set.of(ICI));
        assertThat(seul().statut()).isEqualTo(StatutDeMessage.REJETE);
        assertThat(seul().dernier().description()).contains("autre établissement");
        depot.deposer("B.tsi", ReceptionICLSCEnMemoire.lot("L-9", ICI.code(), identifiant("K2", "I-2")));
        assertThat(recevoir.executer(ICI, Set.of(ICI))).isEqualTo(new RecevoirDICLSC.Bilan(1, 0));
        assertThat(seul().traitements().getLast().description()).contains("autre contenu");
        depot.deposer("illisible.tsi", "rien");
        recevoir.executer(ICI, Set.of(ICI));
        assertThat(journal.messages.values()).extracting(message -> message.provenance().identifiantDeMessage())
                .contains("illisible");
        assertThat(faits.faits).isEmpty();
    }

    @Test
    @DisplayName("sans système I-CLSC déclaré, rien ne se rapproche; les lignes refusées sont dites")
    void sansSysteme() {
        systemes.clear();
        depot.deposer("L.tsi", ReceptionICLSCEnMemoire.lot("L-1", ICI.code(),
                "FA|STATUT|K1|I-1|D|2027-02-28T14:00:00Z||", "FA|INCONNUE|K2|I-1|D|2027-02-28T14:00:00Z||"));
        recevoir.executer(ICI, Set.of(ICI));
        assertThat(seul().statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        assertThat(seul().dernier().description()).contains("1 sans usager").contains("ligne 3");
        assertThat(recevoir.systemeICLSC(PILOTE)).isEmpty();
    }

    @Test
    @DisplayName("un identifiant porté par une autre fiche est un doublon; sans système, il ne se porte pas")
    void identifiantEnConflit() {
        depot.deposer("L.tsi", ReceptionICLSCEnMemoire.lot("L-1", ICI.code(), identifiant("K1", "I-1"),
                identifiant("K2", "I-2")));
        recevoir.executer(ICI, Set.of(ICI));
        Usager autre = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("GAGP48531216"), "Gagnon",
                "Paul", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "a");
        usagers.enregistrer(autre);
        new IdentifiantDeLIndex(systemes.getFirst(), "I-1", "a", MAINTENANT).porter(fiches, PILOTE,
                autre.identifiant());
        List<UUID> proposes = List.copyOf(faits.faits.keySet());
        assertThatThrownBy(() -> traiter.accepter(PILOTE, proposes.get(0), null)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("doublon");
        systemes.clear();
        assertThatThrownBy(() -> traiter.accepter(PILOTE, proposes.get(1), null)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ICLSC");
        assertThat(fiches.porteurDeLIdentifiant(PILOTE, new IdentifiantSource(ICLSC, "I-2"))).isEmpty();
    }

    @Test
    @DisplayName("un fait hors de portée ne se voit ni ne se décide; sans permission, rien; introuvable, dit")
    void portee() {
        depot.deposer("L.tsi", ReceptionICLSCEnMemoire.lot("L-1", ICI.code(), identifiant("K1", "I-1")));
        recevoir.executer(ICI, Set.of(ICI));
        UUID fait = faits.faits.keySet().iterator().next();
        assertThat(traiter.accepter(PILOTE, fait, "Vu").detail()).isEmpty();
        assertThat(traiter.faits(PILOTE, false)).singleElement().satisfies(vue -> {
            assertThat(vue.issue()).isEqualTo("ACCEPTE");
            assertThat(vue.motif()).isEqualTo("Vu");
        });
        assertThat(fiches.porteurDeLIdentifiant(PILOTE, new IdentifiantSource(ICLSC, "I-1"))).contains(louise);
        horsPortee.add(louise);
        assertThat(traiter.faits(PILOTE, false)).isEmpty();
        assertThatThrownBy(() -> traiter.ecarter(PILOTE, fait, "x")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> traiter.ecarter(PILOTE, UUID.randomUUID(), "x"))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> traiter.faits(new ContexteAutorisation("i", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT)), true)).isInstanceOf(AccesRefuse.class);
    }
}
