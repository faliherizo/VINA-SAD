package ca.vinaitsolution.telesoin.application.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueAvis;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.PlanDecrit;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Avis au partenaire des modifications » (US-617, CE-01 à CE-03), sur les cas d'utilisation, les sources
 * inscrites et des doubles en mémoire (ADR-0218).
 */
public class EtapesDesAvisDesModifications {

    private static final String JULIE = MondeDesPartenaires.JULIE;
    private static final String JEAN = "rpa.jean";

    private final MondeDesPartenaires monde = new MondeDesPartenaires();
    private final AtomicLong compteur = new AtomicLong();
    private UUID eesad;
    private DemandeDeService demande;
    private Mandat mandat;
    private Mandat mandatDeLaResidence;
    private PlanDecrit psi;
    private AccesAuPlan acces;

    private UUID nouveau() {
        return new UUID(0x617, compteur.incrementAndGet());
    }

    private Mandat confier(DemandeDeService laDemande, UUID partenaire, String compte) {
        OrientationDeDemande orientation = monde.orienter(laDemande, partenaire);
        monde.portail.repondre(MondeDesPartenaires.duPartenaire(compte), orientation.identifiant().toString(),
                "ACCEPTEE", null);
        return monde.mandats.duPartenaire(MondeDesPartenaires.pilote(), partenaire).stream()
                .filter(un -> un.demande().equals(laDemande.identifiant())).findFirst().orElseThrow();
    }

    private void partager(Mandat leMandat) {
        monde.partagesDePieces.ajouter(new PartageDePiece(nouveau(), MondeDesPartenaires.ICI, leMandat.identifiant(),
                leMandat.partenaire(), leMandat.usager(), nouveau(), "inf.gagnon", monde.maintenant(),
                Optional.empty()));
    }

    private List<VueAvis> modifications() {
        return monde.portail.consulter(MondeDesPartenaires.duPartenaire(JULIE)).avis().stream()
                .filter(un -> !un.nature().equals(NatureDAvis.FIN_D_ENTENTE.name())).toList();
    }

    @Etantdonné("l'EÉSAD de la Côte, à qui la demande de Louise est confiée")
    public void eesadMandatee() {
        eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
        monde.rattacher(eesad, JULIE);
        demande = monde.demande(monde.louise, null);
        mandat = confier(demande, eesad, JULIE);
        monde.avancer(Duration.ofHours(1));
    }

    @Etantdonné("la Résidence du Phare, à qui une autre demande de Louise est confiée")
    public void residenceMandatee() {
        UUID residence = monde.partenaireAvecEntente("Résidence du Phare", "RPA");
        monde.rattacher(residence, JEAN);
        mandatDeLaResidence = confier(monde.demande(monde.louise, null), residence, JEAN);
        monde.avancer(Duration.ofMinutes(5));
    }

    @Quand("l'équipe Nord rend la demande urgente, partage une pièce et conteste un service déclaré par l'EÉSAD")
    public void modifierCeQuiEstConfie() {
        DemandeDeService lue = monde.demandes.demande(MondeDesPartenaires.pilote(), demande.identifiant())
                .orElseThrow();
        lue.prioriser(new IdentifiantValeur(monde.valeur(ReferentielsDesDemandes.PRIORITE, "URGENTE")), "Chute",
                new DemandeDeService.Acte(nouveau(), "inf.gagnon", monde.maintenant()));
        monde.demandes.enregistrer(lue);
        monde.avancer(Duration.ofMinutes(1));
        partager(mandat);
        ServiceDeclareParLePartenaire service = ServiceDeclareParLePartenaire.declarer(nouveau(), mandat,
                new ServiceDeclareParLePartenaire.Prestation(MondeDesPartenaires.AUJOURDHUI, 45, "Aide au bain"),
                new ServiceDeclareParLePartenaire.Declaration(JULIE, monde.maintenant(),
                        MondeDesPartenaires.AUJOURDHUI, MondeDesPartenaires.AUJOURDHUI));
        monde.avancer(Duration.ofMinutes(1));
        monde.servicesDeclares.declarer(service.decider(new ServiceDeclareParLePartenaire.Decision(false,
                "Aucune visite ce jour-là", "inf.gagnon", monde.maintenant())));
    }

    @Quand("l'équipe Nord partage une pièce et refuse un dépôt sur le mandat de la Résidence du Phare")
    public void modifierLeMandatDeLaResidence() {
        partager(mandatDeLaResidence);
        PieceDeposeeParLePartenaire depot = PieceDeposeeParLePartenaire.deposer(nouveau(), mandatDeLaResidence,
                PieceDeposeeParLePartenaire.Fichier.recu("Rapport", "rapport.pdf", "application/pdf",
                        "%PDF-1.7 rapport".getBytes(StandardCharsets.UTF_8)), Analyse.nonAnalysee("Aucun analyseur"),
                new PieceDeposeeParLePartenaire.Trace(JEAN, monde.maintenant()));
        monde.piecesDeposees.ajouter(depot.refuser("Illisible", "inf.gagnon", monde.maintenant()));
    }

    @Etantdonné("un accès en vigueur de l'EÉSAD au PSI de Louise")
    public void accesAuPsi() {
        psi = monde.plans.plan(monde.louise, "PSI", "PSI de Louise", true);
        monde.plans.enVigueur(psi, 1, List.of());
        acces = new AccesAuPlan(nouveau(), MondeDesPartenaires.ICI, nouveau(), new PlanVise(psi.plan(), monde.louise),
                eesad, new AccesAuPlan.Lecture(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT,
                MondeDesPartenaires.AUJOURDHUI.plusDays(30)), new InscriptionAuPlan("inf.gagnon", monde.maintenant()),
                Optional.empty());
        monde.plansPartages.accorder(acces);
    }

    @Quand("une nouvelle version du PSI entre en vigueur deux jours plus tard")
    public void nouvelleVersion() {
        monde.avancer(Duration.ofDays(2));
        monde.plans.enVigueur(psi, 2, List.of(), LocalDate.ofInstant(monde.maintenant(), ZoneOffset.UTC));
    }

    @Alors("le portail de Julie avise, dans l'ordre, {string}, {string} et {string}")
    public void avisDansLOrdre(String premier, String deuxieme, String troisieme) {
        assertThat(modifications()).extracting(VueAvis::nature).containsExactly(premier, deuxieme, troisieme);
    }

    @Alors("chacun de ces avis désigne le mandat de l'EÉSAD")
    public void surLeMandat() {
        assertThat(modifications()).extracting(VueAvis::reference).containsOnly(mandat.identifiant());
    }

    @Alors("le portail de Julie n'avise aucune modification")
    public void aucuneModification() {
        assertThat(modifications()).isEmpty();
    }

    @Alors("le portail de Julie avise {string} sur l'accès au plan")
    public void planModifie(String nature) {
        assertThat(modifications()).singleElement().satisfies(avis -> {
            assertThat(avis.nature()).isEqualTo(nature);
            assertThat(avis.reference()).isEqualTo(acces.identifiant());
        });
    }
}
