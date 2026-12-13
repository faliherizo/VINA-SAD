package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.communication.EnregistrerUnAppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-634 : l'inscription et le retrait du téléphone passent au cas d'utilisation sous le contexte de la session. */
@DisplayName("Appareils de sonnerie : adresses de l'application mobile (US-634)")
class AppareilsDeSonnerieControllerTest {

    private static final String USAGER = "11111111-1111-4111-8111-111111111111";

    @Test
    @DisplayName("inscrire et retirer passent le contexte de la session, le dossier, le jeton et la voie")
    void inscrireEtRetirer() {
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation(USAGER, IdentifiantEtablissement.capitaleNationale(),
                Set.of(), EnumSet.of(Role.ROLE_TS_USAGER));
        FournisseurContexte contextes = mock(FournisseurContexte.class);
        when(contextes.depuis(requete)).thenReturn(contexte);
        EnregistrerUnAppareilDeSonnerie inscription = mock(EnregistrerUnAppareilDeSonnerie.class);
        AppareilsDeSonnerieController controleur = new AppareilsDeSonnerieController(inscription, contextes);
        String jeton = "ab".repeat(32);

        controleur.inscrire(requete, new AppareilsDeSonnerieController.DemandeInscription(UUID.fromString(USAGER),
                jeton, "APNS_VOIP"));
        controleur.retirer(requete, new AppareilsDeSonnerieController.DemandeRetrait(jeton));

        verify(inscription).enregistrer(contexte, IdentifiantUsager.de(USAGER), jeton, "APNS_VOIP");
        verify(inscription).retirer(contexte, jeton);
    }
}
