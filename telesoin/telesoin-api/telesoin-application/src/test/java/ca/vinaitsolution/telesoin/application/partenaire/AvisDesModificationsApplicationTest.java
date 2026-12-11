package ca.vinaitsolution.telesoin.application.partenaire;

import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.ICI;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.JULIE;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.duPartenaire;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.pilote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueAvis;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.AvisEtrangerAuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.PlanDecrit;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * US-617 — critère 8.6 du Devis (ADR-0218) : le portail avise le partenaire des gestes de l'établissement sur ce qui
 * lui est confié — priorité ou échéance de la demande, pièce partagée ou retirée, décision sur un dépôt ou un service
 * déclaré, plan partagé modifié —, et jamais de ce qui concerne un autre partenaire (critère 8.3).
 */
@DisplayName("Avis au partenaire des modifications (critère 8.6, US-617)")
class AvisDesModificationsApplicationTest {

    private static final String RPA_JEAN = "rpa.jean";
    private static final byte[] PDF = "%PDF-1.7 rapport".getBytes(StandardCharsets.UTF_8);

    private final AtomicLong compteur = new AtomicLong();
    private MondeDesPartenaires monde;
    private UUID eesad;
    private DemandeDeService demande;
    private Mandat mandat;

    @BeforeEach
    void etablissement() {
        monde = new MondeDesPartenaires();
        eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
        monde.rattacher(eesad, JULIE);
        demande = monde.demande(monde.louise, monde.maintenant().plus(Duration.ofDays(20)));
        mandat = confier(demande, eesad, JULIE);
        monde.avancer(Duration.ofHours(1));
    }

    private Mandat confier(DemandeDeService laDemande, UUID partenaire, String compte) {
        OrientationDeDemande orientation = monde.orienter(laDemande, partenaire);
        monde.portail.repondre(duPartenaire(compte), orientation.identifiant().toString(), "ACCEPTEE", null);
        return monde.mandats.duPartenaire(pilote(), partenaire).stream()
                .filter(un -> un.demande().equals(laDemande.identifiant())).findFirst().orElseThrow();
    }

    private UUID nouveau() {
        return new UUID(0x617, compteur.incrementAndGet());
    }

    private List<VueAvis> avisDe(String compte) {
        return monde.portail.consulter(duPartenaire(compte)).avis();
    }

    private List<VueAvis> modificationsDe(String compte) {
        return avisDe(compte).stream().filter(un -> !List.of(NatureDAvis.FIN_D_ENTENTE.name(),
                NatureDAvis.ECHEANCE_DE_LA_DEMANDE.name()).contains(un.nature())).toList();
    }

    private void prioriser(DemandeDeService laDemande, String priorite) {
        DemandeDeService lue = monde.demandes.demande(pilote(), laDemande.identifiant()).orElseThrow();
        lue.prioriser(new IdentifiantValeur(monde.valeur(ReferentielsDesDemandes.PRIORITE, priorite)),
                "Chute à domicile", new DemandeDeService.Acte(nouveau(), "inf.gagnon", monde.maintenant()));
        monde.demandes.enregistrer(lue);
    }

    private void reporter(DemandeDeService laDemande, Instant echeance) {
        DemandeDeService lue = monde.demandes.demande(pilote(), laDemande.identifiant()).orElseThrow();
        lue.reporter(echeance, "Usager hospitalisé", new DemandeDeService.Acte(nouveau(), "inf.gagnon",
                monde.maintenant()));
        monde.demandes.enregistrer(lue);
    }

    private PartageDePiece partager(Mandat leMandat) {
        PartageDePiece partage = new PartageDePiece(nouveau(), ICI, leMandat.identifiant(), leMandat.partenaire(),
                leMandat.usager(), nouveau(), "inf.gagnon", monde.maintenant(), Optional.empty());
        monde.partagesDePieces.ajouter(partage);
        return partage;
    }

    private PieceDeposeeParLePartenaire deposer(Mandat leMandat) {
        PieceDeposeeParLePartenaire depot = PieceDeposeeParLePartenaire.deposer(nouveau(), leMandat,
                PieceDeposeeParLePartenaire.Fichier.recu("Rapport de visite", "rapport.pdf", "application/pdf", PDF),
                Analyse.nonAnalysee("Aucun analyseur"), new PieceDeposeeParLePartenaire.Trace(JULIE,
                        monde.maintenant()));
        monde.piecesDeposees.ajouter(depot);
        return depot;
    }

    private ServiceDeclareParLePartenaire declarer(Mandat leMandat) {
        ServiceDeclareParLePartenaire service = ServiceDeclareParLePartenaire.declarer(nouveau(), leMandat,
                new ServiceDeclareParLePartenaire.Prestation(MondeDesPartenaires.AUJOURDHUI, 60, "Aide au bain"),
                new ServiceDeclareParLePartenaire.Declaration(JULIE, monde.maintenant(), MondeDesPartenaires.AUJOURDHUI,
                        MondeDesPartenaires.AUJOURDHUI));
        monde.servicesDeclares.declarer(service);
        return service;
    }

    private ServiceDeclareParLePartenaire.Decision decision(boolean reconnu) {
        return new ServiceDeclareParLePartenaire.Decision(reconnu, reconnu ? null : "Aucune visite ce jour-là",
                "inf.gagnon", monde.maintenant());
    }

    @Nested
    @DisplayName("ce dont le partenaire est avisé")
    class Avises {

        @Test
        @DisplayName("la priorité et l'échéance changées après que la demande a été confiée, sur le mandat")
        void prioriteEtEcheance() {
            prioriser(demande, "URGENTE");
            monde.avancer(Duration.ofMinutes(5));
            reporter(demande, monde.maintenant().plus(Duration.ofDays(30)));

            assertThat(modificationsDe(JULIE)).extracting(VueAvis::nature, VueAvis::reference).containsExactly(
                    tuple(NatureDAvis.ECHEANCE_DE_LA_DEMANDE_MODIFIEE.name(),
                            mandat.identifiant()),
                    tuple(NatureDAvis.PRIORITE_DE_LA_DEMANDE_MODIFIEE.name(),
                            mandat.identifiant()));
        }

        @Test
        @DisplayName("ce qui a changé à la demande avant qu'elle soit confiée ne s'avise pas")
        void avantLeMandat() {
            DemandeDeService autre = monde.demande(monde.louise, monde.maintenant().plus(Duration.ofDays(20)));
            prioriser(autre, "URGENTE");
            monde.avancer(Duration.ofMinutes(1));
            confier(autre, eesad, JULIE);

            assertThat(modificationsDe(JULIE)).isEmpty();
        }

        @Test
        @DisplayName("une pièce partagée, puis retirée du partage")
        void piecePartageePuisRetiree() {
            PartageDePiece partage = partager(mandat);
            monde.avancer(Duration.ofMinutes(10));
            monde.partagesDePieces.retirer(partage.retirer(new PartageDePiece.Retrait("inf.gagnon",
                    monde.maintenant(), "Mauvaise pièce")));

            assertThat(modificationsDe(JULIE)).extracting(VueAvis::nature).containsExactly(
                    NatureDAvis.PIECE_RETIREE_DU_PARTAGE.name(), NatureDAvis.PIECE_PARTAGEE.name());
        }

        @Test
        @DisplayName("un dépôt refusé attend un geste et passe avant un dépôt accepté; un dépôt en quarantaine se tait")
        void decisionsSurLesDepots() {
            PieceDeposeeParLePartenaire accepte = deposer(mandat);
            PieceDeposeeParLePartenaire refuse = deposer(mandat);
            deposer(mandat);
            monde.avancer(Duration.ofMinutes(10));
            monde.piecesDeposees.decider(refuse.refuser("Illisible", "inf.gagnon", monde.maintenant()));
            monde.avancer(Duration.ofMinutes(10));
            monde.piecesDeposees.decider(accepte.accepter(nouveau(), MondeDesPartenaires.CATEGORIE_DEPOSABLE.valeur(),
                    "inf.gagnon", monde.maintenant()));

            List<VueAvis> avis = modificationsDe(JULIE);
            assertThat(avis).extracting(VueAvis::nature).containsExactly(NatureDAvis.DEPOT_REFUSE.name(),
                    NatureDAvis.DEPOT_ACCEPTE.name());
            assertThat(avis.getFirst().actionRequise()).isTrue();
        }

        @Test
        @DisplayName("un service déclaré contesté attend un geste; reconnu, il se lit; non décidé, il se tait")
        void decisionsSurLesServices() {
            ServiceDeclareParLePartenaire reconnu = declarer(mandat);
            ServiceDeclareParLePartenaire conteste = declarer(mandat);
            declarer(mandat);
            monde.avancer(Duration.ofMinutes(10));
            monde.servicesDeclares.decider(reconnu.decider(decision(true)));
            monde.servicesDeclares.decider(conteste.decider(decision(false)));

            assertThat(modificationsDe(JULIE)).extracting(VueAvis::nature, VueAvis::actionRequise).containsExactly(
                    tuple(NatureDAvis.SERVICE_DECLARE_CONTESTE.name(), true),
                    tuple(NatureDAvis.SERVICE_DECLARE_RECONNU.name(), false));
        }

        @Test
        @DisplayName("aucune modification sur un mandat terminé, ni sur celui d'un usager qui refuse le partage")
        void horsDesMandatsSuivis() {
            monde.mandats.terminer(mandat.terminer(new Mandat.Fin("inf.gagnon", monde.maintenant(), "Service rendu")));
            partager(mandat);
            DemandeDeService deMarc = monde.demande(monde.marc, null);
            monde.consentementsEnVigueur = ConsentementsParFinaliteDEssai.toutAdmis();
            Mandat mandatDeMarc = confier(deMarc, eesad, JULIE);
            monde.consentementsEnVigueur = ConsentementsParFinaliteDEssai.refuse(
                    TraitementSoumisAuConsentement.PARTENAIRES, monde.marc);
            monde.avancer(Duration.ofMinutes(1));
            partager(mandatDeMarc);

            assertThat(avisDe(JULIE)).extracting(VueAvis::nature)
                    .doesNotContain(NatureDAvis.PIECE_PARTAGEE.name());
        }
    }

    @Nested
    @DisplayName("plan partagé modifié")
    class PlanPartage {

        private PlanDecrit psi;
        private AccesAuPlan acces;

        @BeforeEach
        void plan() {
            psi = monde.plans.plan(monde.louise, "PSI", "PSI de Louise", true);
            acces = accorder(psi, monde.louise);
        }

        private AccesAuPlan accorder(PlanDecrit plan, IdentifiantUsager usager) {
            AccesAuPlan ouvert = new AccesAuPlan(nouveau(), ICI, nouveau(), new PlanVise(plan.plan(), usager), eesad,
                    new AccesAuPlan.Lecture(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT,
                            MondeDesPartenaires.AUJOURDHUI.plusDays(30)),
                    new InscriptionAuPlan("inf.gagnon", monde.maintenant()), Optional.empty());
            monde.plansPartages.accorder(ouvert);
            return ouvert;
        }

        private LocalDate dansDeuxJours() {
            monde.avancer(Duration.ofDays(2));
            return LocalDate.ofInstant(monde.maintenant(), ZoneOffset.UTC);
        }

        @Test
        @DisplayName("une version entrée en vigueur après l'accès s'avise, sur l'accès au plan")
        void nouvelleVersion() {
            monde.plans.enVigueur(psi, 3, List.of(), dansDeuxJours());

            assertThat(modificationsDe(JULIE)).singleElement().satisfies(avis -> {
                assertThat(avis.nature()).isEqualTo(NatureDAvis.PLAN_PARTAGE_MODIFIE.name());
                assertThat(avis.reference()).isEqualTo(acces.identifiant());
            });
        }

        @Test
        @DisplayName("la version que le partenaire a reçue avec l'accès ne s'avise pas")
        void versionDeLAcces() {
            monde.plans.enVigueur(psi, 2, List.of());
            dansDeuxJours();

            assertThat(modificationsDe(JULIE)).isEmpty();
        }

        @Test
        @DisplayName("ni sur un accès retiré, ni sur le plan d'un usager qui refuse le partage, ni sans version")
        void horsDesAccesEnVigueur() {
            LocalDate jour = dansDeuxJours();
            monde.plansPartages.retirer(acces.retirer(new RetraitAuPlan("inf.gagnon", monde.maintenant(), "Fin")));
            monde.plans.enVigueur(psi, 3, List.of(), jour);
            PlanDecrit deMarc = monde.plans.plan(monde.marc, "PSI", "PSI de Marc", true);
            accorder(deMarc, monde.marc);
            monde.plans.enVigueur(deMarc, 2, List.of(), jour);
            accorder(monde.plans.plan(monde.louise, "PI", "Sans version", true), monde.louise);

            assertThat(modificationsDe(JULIE)).isEmpty();
        }
    }

    @Nested
    @DisplayName("séparation stricte entre partenaires (8.3)")
    class Isolation {

        @Test
        @DisplayName("les gestes sur le mandat de la RPA ne s'avisent jamais à l'EÉSAD, et inversement")
        void chacunSesModifications() {
            UUID rpa = monde.partenaireAvecEntente("Résidence du Phare", "RPA");
            monde.rattacher(rpa, RPA_JEAN);
            DemandeDeService deLaRpa = monde.demande(monde.louise, monde.maintenant().plus(Duration.ofDays(20)));
            Mandat mandatDeLaRpa = confier(deLaRpa, rpa, RPA_JEAN);
            monde.avancer(Duration.ofMinutes(1));
            partager(mandatDeLaRpa);
            prioriser(deLaRpa, "URGENTE");
            monde.servicesDeclares.decider(declarer(mandatDeLaRpa).decider(decision(false)));
            partager(mandat);

            assertThat(modificationsDe(JULIE)).extracting(VueAvis::nature, VueAvis::reference).containsExactly(
                    tuple(NatureDAvis.PIECE_PARTAGEE.name(), mandat.identifiant()));
            assertThat(modificationsDe(RPA_JEAN)).extracting(VueAvis::reference).containsOnly(
                    mandatDeLaRpa.identifiant());
            assertThat(modificationsDe(RPA_JEAN)).extracting(VueAvis::nature).containsExactlyInAnyOrder(
                    NatureDAvis.SERVICE_DECLARE_CONTESTE.name(), NatureDAvis.PIECE_PARTAGEE.name(),
                    NatureDAvis.PRIORITE_DE_LA_DEMANDE_MODIFIEE.name());
        }

        @Test
        @DisplayName("une source qui rendrait la modification d'un autre partenaire arrête le portail, sans rien aviser")
        void sourceFautive() {
            UUID autre = new UUID(0xBAD, 1);
            PortailDuPartenaire fautif = new PortailDuPartenaire(monde.sources, new SourcesDesAvis(List.of(
                    (contexte, suivi) -> List.of(new ModificationAAviser(NatureDAvis.PIECE_PARTAGEE, autre,
                            mandat.identifiant(), monde.maintenant())))));

            assertThatThrownBy(() -> fautif.consulter(duPartenaire(JULIE)))
                    .isInstanceOf(AvisEtrangerAuPartenaire.class);
        }

        @Test
        @DisplayName("une source ne reçoit que les mandats en cours du partenaire du portail")
        void suiviDuSeulPartenaire() {
            List<SourceDesAvis.SuiviDuPartenaire> recus = new java.util.ArrayList<>();
            new PortailDuPartenaire(monde.sources, new SourcesDesAvis(List.of((contexte, suivi) -> {
                recus.add(suivi);
                return List.of();
            }))).consulter(duPartenaire(JULIE));

            assertThat(recus).singleElement().satisfies(suivi -> {
                assertThat(suivi.partenaire()).isEqualTo(eesad);
                assertThat(suivi.identifiants()).containsExactly(mandat.identifiant());
                assertThat(suivi.mandats()).allSatisfy(un -> assertThat(un.partenaire()).isEqualTo(eesad));
            });
            assertThat(SourcesDesAvis.aucune().sources()).isEmpty();
        }
    }
}
