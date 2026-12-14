package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.ConsignerLInaptitude;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaRepresentation;
import ca.vinaitsolution.telesoin.application.usager.DesignerUnRepresentant;
import ca.vinaitsolution.telesoin.application.usager.TenirLaRepresentation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée de la représentation aiguille chaque demande vers son cas d'utilisation (US-646). */
@DisplayName("Point d'entrée de la représentation de l'usager (US-646)")
class RepresentationDeLUsagerControllerTest {

    private final ConsulterLaRepresentation consulter = mock(ConsulterLaRepresentation.class);
    private final ConsignerLInaptitude inaptitude = mock(ConsignerLInaptitude.class);
    private final DesignerUnRepresentant designer = mock(DesignerUnRepresentant.class);
    private final TenirLaRepresentation tenir = mock(TenirLaRepresentation.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("infirmiere",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final UUID dossier = UUID.randomUUID();
    private final IdentifiantUsager usager = new IdentifiantUsager(dossier);
    private final UUID qualite = UUID.randomUUID();
    private final RepresentationDeLUsagerController controleur = new RepresentationDeLUsagerController(consulter,
            inaptitude, designer, tenir, fournisseur);

    RepresentationDeLUsagerControllerTest() {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
    }

    private RepresentationDeLUsagerController.DemandeTitre titre() {
        return new RepresentationDeLUsagerController.DemandeTitre(qualite, "Jugement", "500-14-1",
                LocalDate.of(2027, 12, 1));
    }

    private DesignerUnRepresentant.CommandeTitre commandeTitre() {
        return new DesignerUnRepresentant.CommandeTitre(qualite, "Jugement", "500-14-1", LocalDate.of(2027, 12, 1));
    }

    @Test
    @DisplayName("la carte se consulte; l'inaptitude se consigne, rend son identifiant, et se lève")
    void inaptitude() {
        ConsulterLaRepresentation.VueRepresentation vue = mock(ConsulterLaRepresentation.VueRepresentation.class);
        when(consulter.consulter(contexte, usager)).thenReturn(vue);
        UUID consignee = UUID.randomUUID();
        when(inaptitude.consigner(contexte, usager, new ConsignerLInaptitude.CommandeInaptitude(
                LocalDate.of(2026, 12, 1), "Évaluation médicale"))).thenReturn(consignee);

        assertThat(controleur.lireLaRepresentation(requete, dossier)).isSameAs(vue);
        assertThat(controleur.consignerLInaptitude(requete, dossier, new RepresentationDeLUsagerController
                .DemandeInaptitude(LocalDate.of(2026, 12, 1), "Évaluation médicale")))
                .isEqualTo(new RepresentationDeLUsagerController.Inaptitude(consignee.toString()));
        controleur.leverLInaptitude(requete, dossier);
        verify(inaptitude).lever(contexte, usager);
    }

    @Test
    @DisplayName("le représentant se désigne par son compte, ou s'invite — à l'écran sans canaux, sinon à distance")
    void designation() {
        DesignerUnRepresentant.Designation designation = new DesignerUnRepresentant.Designation("r", "c");
        when(designer.designer(contexte, usager, new DesignerUnRepresentant.CommandeDesignation("paul.roy",
                commandeTitre()))).thenReturn(designation);
        DesignerUnRepresentant.InvitationDuRepresentant enPersonne =
                mock(DesignerUnRepresentant.InvitationDuRepresentant.class);
        DesignerUnRepresentant.InvitationDuRepresentant aDistance =
                mock(DesignerUnRepresentant.InvitationDuRepresentant.class);
        when(designer.inviter(contexte, usager, new DesignerUnRepresentant.CommandeInvitation("Hélène Côté",
                commandeTitre(), CommandeDeRemise.EN_PERSONNE))).thenReturn(enPersonne);
        when(designer.inviter(contexte, usager, new DesignerUnRepresentant.CommandeInvitation("Hélène Côté",
                commandeTitre(), new CommandeDeRemise(new RemiseDeLInvitation(CanalDeRemise.COURRIEL,
                        CanalDeRemise.LETTRE), LangueDeLInvitation.ANGLAIS)))).thenReturn(aDistance);

        assertThat(controleur.designerUnRepresentant(requete, dossier, new RepresentationDeLUsagerController.DemandeDesignation(
                "paul.roy", titre()))).isSameAs(designation);
        assertThat(controleur.inviterUnRepresentant(requete, dossier, new RepresentationDeLUsagerController.DemandeInvitation(
                "Hélène Côté", titre(), null, null, null))).isSameAs(enPersonne);
        assertThat(controleur.inviterUnRepresentant(requete, dossier, new RepresentationDeLUsagerController.DemandeInvitation(
                "Hélène Côté", titre(), CanalDeRemise.COURRIEL, CanalDeRemise.LETTRE, "en-CA"))).isSameAs(aDistance);
    }

    @Test
    @DisplayName("la revue et la fin passent au cas d'utilisation, pour la représentation nommée")
    void tenue() {
        UUID representation = UUID.randomUUID();

        controleur.reviserLeTitre(requete, dossier, representation, titre());
        controleur.mettreFinALaRepresentation(requete, dossier, representation);

        verify(tenir).reviser(contexte, usager, representation, commandeTitre());
        verify(tenir).mettreFin(contexte, usager, representation);
    }
}
