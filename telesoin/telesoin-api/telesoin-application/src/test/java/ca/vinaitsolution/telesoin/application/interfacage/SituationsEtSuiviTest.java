package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ComptesAuxChangementsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.TraitementDeMessage;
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
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Changements de situation reçus (5.4) et tableau de suivi des interfaces (19.12), ADR-0063. */
@DisplayName("Changements de situation et suivi des interfaces (ADR-0063)")
class SituationsEtSuiviTest {

    private static final IdentifiantEtablissement ICI = MoteurHl7Test.ICI;
    private static final Instant MAINTENANT = MoteurHl7Test.MAINTENANT;
    private static final IdentifiantValeur DCI = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur ANCIEN = new IdentifiantValeur(UUID.randomUUID());

    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private final InterfacesEnMemoire.Changements changements = new InterfacesEnMemoire.Changements();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final Map<IdentifiantSource, IdentifiantUsager> porteurs = new java.util.HashMap<>();
    private final Set<IdentifiantUsager> horsPortee = new HashSet<>();
    private final ContinuiteEnMemoire.Transaction transaction = new ContinuiteEnMemoire.Transaction();
    private final Clock horloge = Clock.fixed(MAINTENANT, MoteurHl7Test.TORONTO);
    private IdentifiantUsager louise;
    private SignalerLesChangementsDeSituation signaler;
    private final ComptesAuxChangementsEnMemoire comptesAuDeces = new ComptesAuxChangementsEnMemoire();
    private MoteurHl7 moteur;
    private SuivreLesInterfaces suivre;
    private GererLesChangementsDeSituation gerer;
    private SuspendreLesServices.CommandeSuspension suspendue;

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("pilote", ICI, Set.of(), EnumSet.of(role));
    }

    private static ValeurDeReferentiel systeme(IdentifiantValeur id, String code, boolean active, String externe) {
        return new ValeurDeReferentiel(id, ICI, "systeme-source", code, Libelles.francais(code), 1, active, null,
                new TreeMap<>(), externe);
    }

    @BeforeEach
    void preparer() {
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
        porteurs.put(new IdentifiantSource(DCI, "R-77"), louise);
        AtomicLong suite = new AtomicLong();
        signaler = new SignalerLesChangementsDeSituation(new SignalerLesChangementsDeSituation.Registres(changements,
                (contexte, identifiant) -> Optional.ofNullable(porteurs.get(identifiant)),
                etablissement -> List.of(systeme(ANCIEN, "ANCIEN", false, null), systeme(DCI, "DCI", true, "DCI_CHU"))),
                new SignalerLesChangementsDeSituation.Reglages(etablissement -> ReglesDesSituations.PAR_DEFAUT,
                        etablissement -> MoteurHl7Test.TORONTO), comptesAuDeces,
                () -> new UUID(0x54, suite.incrementAndGet()));
        moteur = new MoteurHl7(new MoteurHl7.Journal(journal, new InterfacesEnMemoire.Chiffrement(), transaction,
                new InterfacesEnMemoire.Compteur()), new MoteurHl7.Traitements(List.of(signaler),
                etablissement -> true, etablissement -> MoteurHl7Test.TORONTO), horloge,
                () -> new UUID(0x17, suite.incrementAndGet()));
        FluxHl7 autre = new FluxHl7("adt-abitibi", IdentifiantEtablissement.abitibiTemiscamingue(), Set.of("DCI"));
        suivre = new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(journal, new InterfacesEnMemoire.Chiffrement(),
                List.of(MoteurHl7Test.FLUX, new FluxHl7("adt-hebergement", ICI, Set.of("RLS")), autre),
                etablissement -> 24L, java.util.Map.of()), moteur, horloge);
        PorteeDAccesAuDossier portee = new PorteeDAccesAuDossier() {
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
                    throw new AccesRefuse("Usager hors de vos équipes.");
                }
            }
        };
        gerer = new GererLesChangementsDeSituation(new GererLesChangementsDeSituation.Sources(changements, usagers,
                portee, transaction), (contexte, usager, commande) -> {
                    suspendue = commande;
                    return new UUID(0x5A, 1);
                }, horloge);
    }

    private static String adt(String evenement, String pid, String pv1) {
        return "MSH|^~\\&|DCI_CHU|CHU|TELESOIN|CN|20261124083000||ADT^" + evenement + "|M-" + evenement + "|P|2.5\r"
                + "PID|1||" + pid + "\r" + pv1;
    }

    private TraitementDeMessage.Recu recu(String brut) {
        return new TraitementDeMessage.Recu(UUID.randomUUID(), MoteurHl7Test.FLUX, MessageHl7.analyser(brut), MAINTENANT);
    }

    @Test
    @DisplayName("une hospitalisation reçue est rapprochée par l'identifiant source (code externe) et signalée")
    void signaler() {
        assertThat(signaler.prendEnCharge(MessageHl7.analyser(adt("A01", "R-77^^^DCI_CHU", "")).entete())).isTrue();
        assertThat(signaler.prendEnCharge(MessageHl7.analyser(adt("A05", "R-77^^^DCI_CHU", "")).entete())).isFalse();
        String issue = signaler.traiter(ContexteAutorisation.systeme(ICI), recu(adt("A01",
                "X^^^ANCIEN~R-77^^^DCI_CHU", "PV1|1|I||||||||||||||||||||||||||||||||||||||||||20261124071500\r")));
        assertThat(issue).isEqualTo("Changement de situation signalé à l'équipe : Hospitalisation.");
        ChangementDeSituation signale = changements.changements.values().iterator().next();
        assertThat(signale.usager()).isEqualTo(louise);
        assertThat(signale.nature()).isEqualTo(NatureDeSituation.HOSPITALISATION);
        assertThat(signale.survenue()).isEqualTo(Instant.parse("2026-11-24T12:15:00Z"));
        assertThat(signale.signalement().source()).isEqualTo("DCI_CHU");
    }

    @Test
    @DisplayName("US-645 : un décès suspend le compte dès la réception, son annulation lève cette suspension seule")
    void decesAuCompte() {
        signaler.traiter(ContexteAutorisation.systeme(ICI), recu(adt("A01", "R-77^^^DCI_CHU", "PV1|1|I\r")));
        assertThat(comptesAuDeces.gestes).isEmpty();

        signaler.traiter(ContexteAutorisation.systeme(ICI), recu(adt("A03", "R-77^^^DCI_CHU",
                "PV1|1|I||||||||||||||||||||||||||||||||||20\r")));
        ChangementDeSituation deces = changements.changements.values().stream()
                .filter(changement -> changement.nature() == NatureDeSituation.DECES).findFirst().orElseThrow();
        assertThat(comptesAuDeces.gestes).containsExactly("décès " + louise + " " + deces.identifiant());

        signaler.traiter(ContexteAutorisation.systeme(ICI), recu(adt("A13", "R-77^^^DCI_CHU", "PV1|1|I\r")));
        assertThat(comptesAuDeces.gestes).containsExactly("décès " + louise + " " + deces.identifiant(),
                "décès annulé " + louise + " " + deces.identifiant());

        signaler.traiter(ContexteAutorisation.systeme(ICI), recu(adt("A11", "R-77^^^DCI_CHU", "PV1|1|I\r")));
        assertThat(comptesAuDeces.gestes).hasSize(2);
    }

    @Test
    @DisplayName("sans date propre, la survenue est la réception; sans incidence, rien n'est signalé")
    void survenueEtSansIncidence() {
        String sansDate = "MSH|^~\\&|DCI_CHU|CHU|TELESOIN|CN|||ADT^A03|M|P|2.5\rPID|1||R-77^^^DCI\r"
                + "PV1|1|I||||||||||||||||||||||||||||||||||01\r";
        signaler.traiter(ContexteAutorisation.systeme(ICI), recu(sansDate));
        assertThat(changements.changements.values().iterator().next().survenue()).isEqualTo(MAINTENANT);
        assertThat(signaler.traiter(ContexteAutorisation.systeme(ICI), recu(adt("A04", "R-77^^^DCI", "PV1|1|O\r"))))
                .isEqualTo("Sans incidence sur les services à domicile.");
        assertThat(changements.changements).hasSize(1);
    }

    @Test
    @DisplayName("un usager introuvable, ou un système désactivé, est une erreur 204 qui ne répète pas l'identifiant")
    void usagerIntrouvable() {
        assertThatThrownBy(() -> signaler.traiter(ContexteAutorisation.systeme(ICI),
                recu(adt("A01", "R-99^^^DCI_CHU~R-77^^^ANCIEN", "PV1|1|I\r"))))
                .isInstanceOf(RefusHl7.class).satisfies(refus -> {
                    assertThat(((RefusHl7) refus).code()).isEqualTo(CodeDErreurHl7.IDENTIFIANT_INCONNU);
                    assertThat(refus.getMessage()).doesNotContain("R-99");
                });
    }

    @Test
    @DisplayName("le tableau montre les flux déclarés de l'établissement, leurs volumes et les alertes qui en découlent")
    void tableau() {
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A01", "R-77^^^DCI_CHU", "PV1|1|I\r"));
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A01", "R-77^^^DCI_CHU", "PV1|1|I\r"));
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A08", "R-99^^^DCI_CHU|||||||||||||||||||||||||||Y", ""));
        moteur.recevoir(MoteurHl7Test.FLUX, "MSH|^~\\&|AUTRE|C|T|N|||ADT^A01|Z|P|2.5\rPID|1||R^^^DCI\r");
        SuivreLesInterfaces.VueTableau tableau = suivre.tableau(en(Role.ROLE_TS_PILOTAGE), 99);
        assertThat(tableau.flux()).extracting(SuivreLesInterfaces.VueFlux::code)
                .containsExactly("adt-chu", "adt-hebergement");
        SuivreLesInterfaces.VueFlux chu = tableau.flux().getFirst();
        assertThat(List.of(chu.recus(), chu.traites(), chu.enErreur(), chu.rejetes(), chu.doublons()))
                .containsExactly(3L, 1L, 1L, 1L, 1L);
        assertThat(chu.delaiMoyenMs()).isEqualTo(60_000L);
        assertThat(chu.sources()).containsExactly("DCI_CHU");
        assertThat(tableau.alertes()).extracting(SuivreLesInterfaces.VueAlerte::flux, SuivreLesInterfaces.VueAlerte::nature)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("adt-chu", "ERREURS"),
                        org.assertj.core.groups.Tuple.tuple("adt-chu", "REJETS"),
                        org.assertj.core.groups.Tuple.tuple("adt-hebergement", "SILENCE"));
        assertThat(tableau.flux().get(1).dernierRecu()).isNull();
        assertThat(Instant.parse(tableau.au()).minus(java.time.Duration.ofDays(31))).isEqualTo(Instant.parse(tableau.du()));
        assertThatThrownBy(() -> suivre.tableau(en(Role.ROLE_TS_INTERVENANT), 1)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un flux silencieux depuis plus longtemps que le silence admis alerte")
    void silence() {
        SuivreLesInterfaces tard = new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(journal,
                new InterfacesEnMemoire.Chiffrement(), List.of(MoteurHl7Test.FLUX), etablissement -> 24L,
                java.util.Map.of()), moteur,
                Clock.fixed(MAINTENANT.plus(java.time.Duration.ofHours(30)), MoteurHl7Test.TORONTO));
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A04", "R-77^^^DCI_CHU", "PV1|1|O\r"));
        assertThat(suivre.tableau(en(Role.ROLE_TS_PILOTAGE), 1).alertes()).extracting(SuivreLesInterfaces.VueAlerte::flux)
                .doesNotContain("adt-chu");
        assertThat(tard.tableau(en(Role.ROLE_TS_PILOTAGE), 7).alertes()).extracting(SuivreLesInterfaces.VueAlerte::nature)
                .containsExactly("SILENCE");
    }

    @Test
    @DisplayName("messages filtrés, détail des traitements, contenu journalisé, reprise d'un message en erreur")
    void messagesEtReprise() {
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A01", "R-99^^^DCI_CHU", "PV1|1|I\r"));
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A04", "R-77^^^DCI_CHU", "PV1|1|O\r"));
        ContexteAutorisation pilote = en(Role.ROLE_TS_PILOTAGE);
        List<SuivreLesInterfaces.VueMessage> enErreur = suivre.messages(pilote, "adt-chu", StatutDeMessage.EN_ERREUR, 0);
        assertThat(enErreur).singleElement().satisfies(vue -> {
            assertThat(vue.codeDErreur()).isEqualTo("204");
            assertThat(vue.peutEtreRepris()).isTrue();
            assertThat(vue.delaiMs()).isEqualTo(60_000L);
        });
        assertThat(suivre.messages(pilote, " ", null, 7)).hasSize(2);
        UUID id = UUID.fromString(enErreur.getFirst().identifiant());
        assertThat(suivre.contenu(pilote, id).segments()).hasSize(3).first().asString().startsWith("MSH|");
        porteurs.put(new IdentifiantSource(DCI, "R-99"), louise);
        SuivreLesInterfaces.VueDetail detail = suivre.reprendre(pilote, id);
        assertThat(detail.message().statut()).isEqualTo("TRAITE");
        assertThat(detail.traitements()).extracting(SuivreLesInterfaces.VueTraitement::par)
                .containsExactly("systeme", "pilote");
        assertThat(detail.traitements().getFirst().libelleDErreur()).isEqualTo("Unknown key identifier");
        assertThat(suivre.message(pilote, id).traitements()).hasSize(2);
        assertThatThrownBy(() -> suivre.reprendre(pilote, id)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> suivre.message(pilote, UUID.randomUUID())).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> suivre.contenu(en(Role.ROLE_TS_INTERVENANT), id)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un message d'un flux qui n'est plus déclaré, ou d'un autre établissement, ne se reprend pas")
    void repriseImpossible() {
        moteur.recevoir(new FluxHl7("ancien-flux", ICI, Set.of("DCI_CHU")), "illisible");
        UUID id = journal.messages.keySet().iterator().next();
        assertThatThrownBy(() -> suivre.reprendre(en(Role.ROLE_TS_PILOTAGE), id))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est plus déclaré");
        ContexteAutorisation ailleurs = new ContexteAutorisation("pilote", IdentifiantEtablissement.abitibiTemiscamingue(),
                Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
        assertThatThrownBy(() -> suivre.message(ailleurs, id)).isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("l'équipe suspend ou écarte un changement, une seule fois; hors de sa portée, elle ne le voit pas")
    void decider() {
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A01", "R-77^^^DCI_CHU", "PV1|1|I\r"));
        moteur.recevoir(MoteurHl7Test.FLUX, adt("A03", "R-77^^^DCI_CHU",
                "PV1|1|I||||||||||||||||||||||||||||||||||01\r"));
        ContexteAutorisation pilote = en(Role.ROLE_TS_PILOTAGE);
        List<GererLesChangementsDeSituation.VueChangement> aDecider = gerer.changements(pilote, true);
        assertThat(aDecider).extracting(GererLesChangementsDeSituation.VueChangement::libelleNature)
                .containsExactly("Hospitalisation", "Retour à domicile");
        assertThat(aDecider.getFirst().nomUsager()).contains("Tremblay");
        UUID hospitalisation = UUID.fromString(aDecider.getFirst().identifiant());
        SuspendreLesServices.CommandeSuspension commande = new SuspendreLesServices.CommandeSuspension(
                UUID.randomUUID(), "Hospitalisé au CHU", LocalDate.of(2026, 11, 24), null, List.of());
        GererLesChangementsDeSituation.VueChangement suspendu = gerer.suspendre(pilote, hospitalisation, commande);
        assertThat(suspendue).isSameAs(commande);
        assertThat(suspendu.issue()).isEqualTo("SUSPENDU");
        assertThat(suspendu.suspension()).isEqualTo(new UUID(0x5A, 1).toString());
        assertThat(suspendu.decidePar()).isEqualTo("pilote");
        assertThat(transaction.ouvertes).isPositive();
        UUID retour = UUID.fromString(aDecider.get(1).identifiant());
        assertThat(gerer.ecarter(pilote, retour, "Services déjà repris").motif()).isEqualTo("Services déjà repris");
        assertThatThrownBy(() -> gerer.ecarter(pilote, retour, "Encore")).isInstanceOf(RegleMetierViolee.class);
        assertThat(gerer.changements(pilote, true)).isEmpty();
        assertThat(gerer.changements(pilote, false)).hasSize(2).first()
                .satisfies(vue -> assertThat(vue.motif()).isEqualTo("Hospitalisé au CHU"));
        horsPortee.add(louise);
        assertThat(gerer.changements(pilote, false)).isEmpty();
        assertThatThrownBy(() -> gerer.ecarter(pilote, hospitalisation, "x")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.ecarter(pilote, UUID.randomUUID(), "x"))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.changements(en(Role.ROLE_TS_INTERVENANT), true)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un changement dont l'usager n'existe plus ne s'affiche pas, et sa décision le dit")
    void usagerDisparu() {
        IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
        ChangementDeSituation orphelin = new ChangementDeSituation(UUID.randomUUID(), ICI, inconnu,
                NatureDeSituation.DECES, MAINTENANT, new ChangementDeSituation.Signalement(UUID.randomUUID(), "DCI",
                MAINTENANT), Optional.empty());
        changements.signaler(orphelin);
        ContexteAutorisation pilote = en(Role.ROLE_TS_PILOTAGE);
        assertThat(gerer.changements(pilote, true)).isEmpty();
        assertThatThrownBy(() -> gerer.ecarter(pilote, orphelin.identifiant(), "Erreur"))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    private static String pv1(String classe, String type, String sejour) {
        return "PV1|1|" + classe + "|".repeat(16) + type + "|" + sejour + "\r";
    }

    private String traiter(String evenement, String pv1) {
        return signaler.traiter(ContexteAutorisation.systeme(ICI), recu(adt(evenement, "R-77^^^DCI_CHU", pv1)));
    }

    private List<ChangementDeSituation> signales() {
        return changements.changements.values().stream()
                .sorted(java.util.Comparator.comparing(changement -> changement.identifiant())).toList();
    }

    @Test
    @DisplayName("A02 : un transfert d'unité dans un séjour déjà signalé ne fait pas de seconde alerte; vers un "
            + "hébergement, ou dans un séjour inconnu, il en fait une (US-621)")
    void transfert() {
        assertThat(signaler.prendEnCharge(MessageHl7.analyser(adt("A02", "R-77^^^DCI_CHU", "")).entete())).isTrue();
        traiter("A01", pv1("I", "", "V-1"));
        assertThat(traiter("A02", pv1("I", "", "V-1")))
                .isEqualTo("Transfert sans nouvelle incidence, situation déjà signalée pour ce séjour : "
                        + "Hospitalisation.");
        assertThat(signales()).hasSize(1);
        assertThat(traiter("A02", pv1("I", "CHSLD", "V-1")))
                .isEqualTo("Changement de situation signalé à l'équipe : Admission en hébergement.");
        assertThat(traiter("A02", pv1("I", "CHSLD", "V-1"))).startsWith("Transfert sans nouvelle incidence");
        assertThat(traiter("A02", pv1("I", "", "V-2"))).endsWith("Hospitalisation.");
        assertThat(traiter("A02", pv1("I", "", ""))).endsWith("Hospitalisation.");
        assertThat(traiter("A02", pv1("O", "", "V-3"))).isEqualTo("Sans incidence sur les services à domicile.");
        assertThat(signales()).extracting(changement -> changement.signalement().evenement(),
                        changement -> changement.signalement().sejour(), ChangementDeSituation::nature)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("A01", "V-1", NatureDeSituation.HOSPITALISATION),
                        org.assertj.core.groups.Tuple.tuple("A02", "V-1", NatureDeSituation.HEBERGEMENT),
                        org.assertj.core.groups.Tuple.tuple("A02", "V-2", NatureDeSituation.HOSPITALISATION),
                        org.assertj.core.groups.Tuple.tuple("A02", "", NatureDeSituation.HOSPITALISATION));
    }

    @Test
    @DisplayName("A12 annule le transfert qui a signalé; celui qui n'avait rien signalé s'annule sans incidence; "
            + "sinon, il attend d'être repris (US-621)")
    void annulationDuTransfert() {
        traiter("A01", pv1("I", "", "V-1"));
        traiter("A02", pv1("I", "", "V-1"));
        assertThat(traiter("A12", pv1("I", "", "V-1"))).isEqualTo("Annulation sans incidence sur les services à "
                + "domicile.");
        traiter("A02", pv1("I", "CHSLD", "V-1"));
        assertThat(traiter("A12", pv1("I", "CHSLD", "V-1"))).isEqualTo("Changement de situation annulé par la source "
                + ": Admission en hébergement. Aucun service n'est repris d'office.");
        assertThat(signales()).filteredOn(changement -> changement.annulation().isPresent())
                .extracting(ChangementDeSituation::nature).containsExactly(NatureDeSituation.HEBERGEMENT);
        assertThatThrownBy(() -> traiter("A12", pv1("I", "", "V-9"))).isInstanceOf(RefusHl7.class)
                .satisfies(refus -> assertThat(((RefusHl7) refus).code()).isEqualTo(CodeDErreurHl7.IDENTIFIANT_INCONNU));
        assertThat(traiter("A12", pv1("O", "", "V-9"))).isEqualTo("Annulation sans incidence sur les services à "
                + "domicile.");
    }

    @Test
    @DisplayName("A21 et A22 : le départ en congé propose la suspension, le retour la reprise; A52 et A53 les "
            + "annulent, et une annulation sans son congé attend d'être reprise (US-621)")
    void congeTemporaire() {
        assertThat(traiter("A21", "")).isEqualTo("Changement de situation signalé à l'équipe : Départ en congé "
                + "temporaire.");
        assertThat(traiter("A22", pv1("I", "", "V-1"))).isEqualTo("Changement de situation signalé à l'équipe : "
                + "Retour de congé temporaire.");
        List<GererLesChangementsDeSituation.VueChangement> aDecider = gerer.changements(en(Role.ROLE_TS_PILOTAGE), true);
        assertThat(aDecider).extracting(GererLesChangementsDeSituation.VueChangement::nature,
                        GererLesChangementsDeSituation.VueChangement::proposeUneSuspension)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("CONGE_TEMPORAIRE", true),
                        org.assertj.core.groups.Tuple.tuple("RETOUR_DE_CONGE", false));
        assertThat(traiter("A52", "")).startsWith("Changement de situation annulé par la source : Départ en congé");
        assertThat(traiter("A53", pv1("I", "", "V-1"))).startsWith("Changement de situation annulé par la source : "
                + "Retour de congé");
        assertThatThrownBy(() -> traiter("A52", "")).isInstanceOf(RefusHl7.class)
                .satisfies(refus -> assertThat(((RefusHl7) refus).segment()).isEqualTo("PV1"));
    }

    @Test
    @DisplayName("deux alertes annulables : l'annulation vise celle du séjour qu'elle nomme, avant celle sans séjour")
    void annulationDuSejourNomme() {
        traiter("A01", pv1("I", "", ""));
        traiter("A01", pv1("I", "", "V-1"));
        traiter("A11", pv1("I", "", "V-1"));
        assertThat(signales()).filteredOn(changement -> changement.annulation().isPresent())
                .extracting(changement -> changement.signalement().sejour()).containsExactly("V-1");
    }
}
