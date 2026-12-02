package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.communication.echanges.AppelerDansUnFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.ConsulterLesEchanges;
import ca.vinaitsolution.telesoin.application.communication.echanges.EchangerDansUnFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.GererLesGroupesDEchange;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.ContenuDePiece;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAccesAppel;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAnnuaireDesEchanges;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAppelDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDesDiscussions;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDuFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueFilOuvert;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueMessageDEchange;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

/** Le point d'entrée des échanges entre intervenants traduit HTTP et rien d'autre (addenda 1, Q35; ADR-0182). */
@DisplayName("Point d'entrée des échanges entre intervenants (ADR-0182)")
class EchangesControllerTest {

    private final ConsulterLesEchanges consulter = mock(ConsulterLesEchanges.class);
    private final EchangerDansUnFil echanger = mock(EchangerDansUnFil.class);
    private final GererLesGroupesDEchange gerer = mock(GererLesGroupesDEchange.class);
    private final AppelerDansUnFil appeler = mock(AppelerDansUnFil.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.roy",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final EchangesController controleur = new EchangesController(
            new EchangesController.CasDesEchanges(consulter, echanger, gerer, appeler), fournisseur);

    @Test
    @DisplayName("lectures : discussions, annuaire, recherche, appels entrants, fil, pièce sans cache")
    void lectures() {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        VueDesDiscussions discussions = new VueDesDiscussions(List.of(), 0, false, true);
        VueAnnuaireDesEchanges annuaire = new VueAnnuaireDesEchanges(List.of(), List.of());
        VueDuFil fil = mock(VueDuFil.class);
        when(consulter.discussions(contexte)).thenReturn(discussions);
        when(consulter.annuaire(contexte)).thenReturn(annuaire);
        when(consulter.rechercher(contexte, "plaie")).thenReturn(List.of());
        when(appeler.entrants(contexte)).thenReturn(List.of());
        when(consulter.fil(contexte, "f-1")).thenReturn(fil);
        when(consulter.piece(contexte, "f-1", "p-1")).thenReturn(new ContenuDePiece("plaie é.pdf", "application/pdf",
                "%PDF".getBytes(StandardCharsets.UTF_8)));

        assertThat(controleur.discussionsDesEchanges(requete)).isSameAs(discussions);
        assertThat(controleur.annuaireDesEchanges(requete)).isSameAs(annuaire);
        assertThat(controleur.rechercherDansLesEchanges(requete, "plaie")).isEmpty();
        assertThat(controleur.appelsEntrantsDesEchanges(requete)).isEmpty();
        assertThat(controleur.lireUnFilDEchange(requete, "f-1")).isSameAs(fil);
        var piece = controleur.telechargerUnePieceDEchange(requete, "f-1", "p-1");
        assertThat(piece.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(piece.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment");
        assertThat(piece.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    @DisplayName("groupes et fil à deux : 201 à la naissance du fil à deux, 200 quand il existait")
    void groupes() {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        VueFilOuvert cree = new VueFilOuvert("f-2", true);
        VueFilOuvert existant = new VueFilOuvert("f-2", false);
        when(gerer.creer(eq(contexte), any())).thenReturn(cree);
        when(gerer.ouvrirADeux(contexte, "inf.gagnon")).thenReturn(cree, existant);
        when(gerer.inviter(eq(contexte), eq("f-1"), any())).thenReturn(existant);
        when(gerer.changerLeRole(eq(contexte), eq("f-1"), any())).thenReturn(existant);
        when(gerer.retirer(contexte, "f-1", "inf.roy")).thenReturn(existant);
        when(gerer.archiver(contexte, "f-1")).thenReturn(existant);
        when(echanger.marquerLu(contexte, "f-1")).thenReturn(existant);

        assertThat(controleur.creerUnGroupeDEchange(requete, new EchangesController.DemandeGroupe("Comité",
                List.of("inf.roy")))).isSameAs(cree);
        assertThat(controleur.ouvrirUnFilADeux(requete, new EchangesController.DemandeADeux("inf.gagnon"))
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(controleur.ouvrirUnFilADeux(requete, new EchangesController.DemandeADeux("inf.gagnon"))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(controleur.inviterDansUnFil(requete, "f-1", new EchangesController.DemandeParticipant("inf.tiers",
                "MEMBRE"))).isSameAs(existant);
        assertThat(controleur.changerUnRoleDansUnFil(requete, "f-1", "inf.roy",
                new EchangesController.DemandeRole("MODERATEUR"))).isSameAs(existant);
        assertThat(controleur.retirerDUnFil(requete, "f-1", "inf.roy")).isSameAs(existant);
        assertThat(controleur.archiverUnFil(requete, "f-1")).isSameAs(existant);
        assertThat(controleur.marquerUnFilLu(requete, "f-1")).isSameAs(existant);
    }

    @Test
    @DisplayName("messages : JSON ou multipartie, modification, suppression, réaction; un fichier illisible est refusé")
    void messages() throws IOException {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        VueMessageDEchange vue = mock(VueMessageDEchange.class);
        when(echanger.envoyer(eq(contexte), eq("f-1"), argThat(envoi -> envoi.fichiers().isEmpty()))).thenReturn(vue);
        when(echanger.envoyer(eq(contexte), eq("f-1"), argThat(envoi -> envoi.fichiers().size() == 1
                && envoi.fichiers().get(0).nom().equals("cr.pdf")))).thenReturn(vue);
        when(echanger.modifier(contexte, "f-1", "m-1", "Neuf")).thenReturn(vue);
        when(echanger.supprimer(contexte, "f-1", "m-1")).thenReturn(vue);
        when(echanger.reagir(contexte, "f-1", "m-1", "merci")).thenReturn(vue);

        assertThat(controleur.envoyerUnEchange(requete, "f-1", new EchangesController.DemandeMessageDEchange("Bonjour",
                null, null))).isSameAs(vue);
        assertThat(controleur.envoyerUnEchangeAvecPieces(requete, "f-1", "Voir", null, null, List.of(
                new MockMultipartFile("fichiers", "cr.pdf", "application/pdf", "%PDF".getBytes(StandardCharsets.UTF_8)))))
                .isSameAs(vue);
        assertThat(controleur.envoyerUnEchangeAvecPieces(requete, "f-1", "Sans pièce", null, null, null)).isSameAs(vue);
        assertThat(controleur.modifierUnEchange(requete, "f-1", "m-1",
                new EchangesController.DemandeModificationDEchange("Neuf"))).isSameAs(vue);
        assertThat(controleur.supprimerUnEchange(requete, "f-1", "m-1")).isSameAs(vue);
        assertThat(controleur.reagirAUnEchange(requete, "f-1", "m-1", new EchangesController.DemandeReaction("merci")))
                .isSameAs(vue);
        MultipartFile illisible = mock(MultipartFile.class);
        when(illisible.getBytes()).thenThrow(new IOException("coupé"));
        assertThatThrownBy(() -> controleur.envoyerUnEchangeAvecPieces(requete, "f-1", "x", null, null,
                List.of(illisible))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Réessayez");
    }

    @Test
    @DisplayName("appels de fil : lancer, rejoindre, quitter, laisser sonner")
    void appels() {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        VueAccesAppel acces = mock(VueAccesAppel.class);
        VueAppelDeFil appel = mock(VueAppelDeFil.class);
        when(appeler.lancer(contexte, "f-1", true)).thenReturn(acces);
        when(appeler.rejoindre(contexte, "f-1", "a-1")).thenReturn(acces);
        when(appeler.quitter(contexte, "f-1", "a-1")).thenReturn(appel);
        when(appeler.ignorer(contexte, "f-1", "a-1")).thenReturn(appel);

        assertThat(controleur.lancerUnAppelDeFil(requete, "f-1", new EchangesController.DemandeAppelDeFil(true)))
                .isSameAs(acces);
        assertThat(controleur.rejoindreUnAppelDeFil(requete, "f-1", "a-1")).isSameAs(acces);
        assertThat(controleur.quitterUnAppelDeFil(requete, "f-1", "a-1")).isSameAs(appel);
        assertThat(controleur.ignorerUnAppelDeFil(requete, "f-1", "a-1")).isSameAs(appel);
    }
}
