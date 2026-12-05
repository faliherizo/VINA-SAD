package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.billetterie.BilletterieEnMemoire;
import ca.vinaitsolution.telesoin.application.billetterie.ConsulterLeRapportDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.DemanderDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.PortesDeLaBilletterie;
import ca.vinaitsolution.telesoin.application.billetterie.TraiterLesDemandesDeSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.VueDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.EtatDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.billetterie.ReglesDuSoutienParametrees;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * ADR-0105 — les points d'entrée de la billetterie du soutien, sur le double en mémoire : la requête traverse le
 * contrôleur jusqu'au cas d'utilisation, au contexte de la session. La sécurité (permission, rôle) et la validation
 * sont éprouvées sur l'application démarrée (BDD US-457).
 */
@DisplayName("Points d'entrée de la billetterie du soutien (ADR-0105)")
class BilletterieControllersTest {

    private static final IdentifiantEtablissement CN = IdentifiantEtablissement.capitaleNationale();

    private static FournisseurContexte session(String qui, Role role) {
        return new FournisseurContexte(null) {
            @Override
            public ContexteAutorisation depuis(HttpServletRequest requete) {
                return new ContexteAutorisation(qui, CN, Set.of(), EnumSet.of(role));
            }
        };
    }

    @Test
    @DisplayName("l'établissement ouvre et suit; le soutien qualifie, prend en charge, commente, résout et ferme; "
            + "le rapport du mois en rend compte")
    void parcours() {
        BilletterieEnMemoire billetterie = new BilletterieEnMemoire();
        PortesDeLaBilletterie portes = new PortesDeLaBilletterie(billetterie, billetterie,
                ReglesDuSoutienParametrees.lire(Map.of("telesoin.billetterie.prise-en-charge-generale",
                        "ouvrables:PT2H")::get, ZoneId.of("America/Toronto"), JoursFeries.aucun()),
                Clock.fixed(Instant.parse("2026-11-24T15:00:00Z"), ZoneOffset.UTC), UUID::randomUUID);
        DemandesDeSoutienController etablissement = new DemandesDeSoutienController(new DemanderDuSoutien(portes),
                session("louise", Role.ROLE_TS_INTERVENANT));
        BilletterieDuSoutienController soutien = new BilletterieDuSoutienController(
                new TraiterLesDemandesDeSoutien(portes), new ConsulterLeRapportDuSoutien(portes),
                session("soutien.a", Role.ROLE_TS_SUPER_ADMIN));
        MockHttpServletRequest requete = new MockHttpServletRequest();

        VueDuBillet ouverte = etablissement.ouvrir(requete, new DemandesDeSoutienController.Demande(
                CategorieDeDemande.UTILISATION, "Exporter le rapport", "Où est le bouton ?", PrioriteDeSoutien.P4));
        UUID id = ouverte.identifiant();
        assertThat(ouverte.numero()).isEqualTo("SOU-2026-000001");
        assertThat(etablissement.lister(requete)).hasSize(1);
        assertThat(soutien.file(requete)).hasSize(1);
        soutien.qualifier(requete, id, new BilletterieDuSoutienController.Qualification(PrioriteDeSoutien.P4));
        soutien.prendreEnCharge(requete, id);
        soutien.commenter(requete, id, new BilletterieDuSoutienController.Commentaire("Note.", true));
        etablissement.commenter(requete, id, new DemandesDeSoutienController.Texte("Merci."));
        soutien.resoudre(requete, id, new BilletterieDuSoutienController.Solution("Menu Rapports, puis Exporter."));
        etablissement.rouvrir(requete, id, new DemandesDeSoutienController.Texte("Le bouton est grisé."));
        soutien.resoudre(requete, id, new BilletterieDuSoutienController.Solution("Droit ajouté."));
        assertThat(etablissement.fermer(requete, id).etat()).isEqualTo(EtatDuBillet.FERME);
        assertThat(etablissement.consulter(requete, id).faits()).noneMatch(VueDuBillet.Fait::interne);
        assertThat(soutien.consulter(requete, id).faits()).anyMatch(VueDuBillet.Fait::interne);

        VueDuBillet autre = etablissement.ouvrir(requete, new DemandesDeSoutienController.Demande(
                CategorieDeDemande.ANOMALIE, "Erreur", "Erreur à l'enregistrement.", PrioriteDeSoutien.P3));
        soutien.prendreEnCharge(requete, autre.identifiant());
        soutien.resoudre(requete, autre.identifiant(), new BilletterieDuSoutienController.Solution("Corrigé."));
        assertThat(soutien.fermer(requete, autre.identifiant()).etat()).isEqualTo(EtatDuBillet.FERME);
        assertThat(soutien.rapport(requete, YearMonth.of(2026, 11)).demandes()).isEqualTo(2);
    }
}
