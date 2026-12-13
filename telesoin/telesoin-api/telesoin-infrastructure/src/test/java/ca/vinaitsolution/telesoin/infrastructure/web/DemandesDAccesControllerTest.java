package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.usager.DeposerUneDemandeDAcces;
import ca.vinaitsolution.telesoin.application.usager.EtablissementsDesDemandesDAcces;
import ca.vinaitsolution.telesoin.application.usager.GererLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.infrastructure.securite.DefiAntiRobot;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

@DisplayName("Points d'entrée de la demande d'accès au portail (US-650)")
class DemandesDAccesControllerTest {

    private static final IdentifiantEtablissement CISSS = new IdentifiantEtablissement("CISSS-A");

    private final DeposerUneDemandeDAcces deposer = mock(DeposerUneDemandeDAcces.class);
    private final EtablissementsDesDemandesDAcces etablissements = mock(EtablissementsDesDemandesDAcces.class);
    private final GererLesDemandesDAcces gerer = mock(GererLesDemandesDAcces.class);
    private final DefiAntiRobot defi = mock(DefiAntiRobot.class);
    private final FreinDesTentatives frein = mock(FreinDesTentatives.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final DemandesDAccesController controleur = new DemandesDAccesController(deposer, etablissements, gerer,
            new DemandesDAccesController.Garde(defi, frein), fournisseur);
    private final MockHttpServletRequest requete = new MockHttpServletRequest();

    private static DemandesDAccesController.DemandePublique demande(String etablissement, String piege) {
        return new DemandesDAccesController.DemandePublique(etablissement, "Rita", "Tremblay",
                LocalDate.of(1948, 5, 31), "rita@exemple.invalid", true, "en-CA", "defi", "42", piege);
    }

    @Test
    @DisplayName("dépôt admis : freiné par adresse et pour toutes, déposé sous le contexte système de l'établissement")
    void deposeAdmis() {
        requete.setRemoteAddr("203.0.113.9");
        when(defi.admet("defi", "42", null)).thenReturn(true);
        when(etablissements.enServiceSous("CISSS-A")).thenReturn(Optional.of(CISSS));

        DemandesDAccesController.Accuse accuse = controleur.deposer(requete, demande("CISSS-A", null));

        assertThat(accuse).isEqualTo(new DemandesDAccesController.Accuse("RECUE"));
        verify(frein).exiger("demande-d-acces:203.0.113.9", DemandesDAccesController.TOUTES_LES_DEMANDES);
        ArgumentCaptor<DemandeDAccesAuPortail.Saisie> saisie = ArgumentCaptor.forClass(
                DemandeDAccesAuPortail.Saisie.class);
        verify(deposer).deposer(eq(ContexteAutorisation.systeme(CISSS)), saisie.capture());
        assertThat(saisie.getValue().identite().nom()).isEqualTo("Tremblay");
        assertThat(saisie.getValue().courriel().valeur()).isEqualTo("rita@exemple.invalid");
        assertThat(saisie.getValue().langue()).isEqualTo(LangueDeLInvitation.ANGLAIS);
    }

    @Test
    @DisplayName("défi refusé ou établissement hors service : rien n'est déposé, l'accusé est le même")
    void rienDepose() {
        when(defi.admet(anyString(), anyString(), any())).thenReturn(false);
        assertThat(controleur.deposer(requete, demande("CISSS-A", "robot"))).isEqualTo(DemandesDAccesController.RECUE);

        when(defi.admet(anyString(), anyString(), any())).thenReturn(true);
        when(etablissements.enServiceSous("INCONNU")).thenReturn(Optional.empty());
        assertThat(controleur.deposer(requete, demande("INCONNU", null))).isEqualTo(DemandesDAccesController.RECUE);

        verify(deposer, never()).deposer(any(), any());
    }

    @Test
    @DisplayName("le frein levé arrête tout avant le défi")
    void freinLeve() {
        AccesRefuse trop = new AccesRefuse("trop d'envois");
        doThrow(trop).when(frein).exiger(any(), any());

        assertThatThrownBy(() -> controleur.deposer(requete, demande("CISSS-A", null))).isSameAs(trop);
        verify(defi, never()).admet(any(), any(), any());
    }

    @Test
    @DisplayName("la saisie publique se masque dans les journaux")
    void masquee() {
        assertThat(demande("CISSS-A", null)).hasToString("DemandePublique[masquée]");
    }

    @Test
    @DisplayName("les établissements et le défi publics viennent de leurs sources")
    void publics() {
        List<EtablissementsDesDemandesDAcces.VueEtablissement> liste = List.of(
                new EtablissementsDesDemandesDAcces.VueEtablissement("CISSS-A", "CISSS A"));
        when(etablissements.enService()).thenReturn(liste);
        DefiAntiRobot.Defi servi = new DefiAntiRobot.Defi("1.a.b", 16);
        when(defi.emettre()).thenReturn(servi);

        assertThat(controleur.etablissements()).isEqualTo(liste);
        assertThat(controleur.defi()).isEqualTo(servi);
    }

    @Test
    @DisplayName("la file, l'acceptation et le rejet passent le contexte de la requête au cas d'utilisation")
    void personnel() {
        ContexteAutorisation contexte = ContexteAutorisation.systeme(CISSS);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        Page<GererLesDemandesDAcces.VueDemande> page = new Page<>(List.of(), 1, 10, 0);
        when(gerer.consulter(contexte, new Pagination(1, 10))).thenReturn(page);
        UUID demande = UUID.randomUUID();
        UUID usager = UUID.randomUUID();

        assertThat(controleur.file(requete, 1, 10)).isSameAs(page);
        controleur.accepter(requete, demande, new DemandesDAccesController.Rapprochement(usager));
        controleur.rejeter(requete, demande, new DemandesDAccesController.Rejet("Aucun dossier."));

        verify(gerer).accepter(contexte, new IdentifiantUsager(usager), demande);
        verify(gerer).rejeter(contexte, demande, "Aucun dossier.");
    }
}
