package ca.vinaitsolution.telesoin.infrastructure.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauDUnAutreFournisseur;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link ServiceDeSignatureElectronique} (ADR-0093), éprouvé contre chaque implémentation : la
 * signature authentifiée interne, VinaSign simulé et le vrai serveur VinaSign. Une implémentation qui s'en écarte —
 * qui dirait valide un sceau sur un autre contenu, ou vérifierait le sceau d'un autre — casse la substitution.
 */
public abstract class ContratDuServiceDeSignatureElectronique {

    /** L'implémentation éprouvée. */
    protected abstract ServiceDeSignatureElectronique service();

    private static EmpreinteDuContenu empreinte() {
        return EmpreinteDuContenu.de("nature=fiche-de-formulaire\nidentifiant=" + UUID.randomUUID() + "\n");
    }

    @Test
    @DisplayName("contrat — le sceau nomme son fournisseur et porte exactement l'empreinte scellée")
    void sceller() {
        EmpreinteDuContenu empreinte = empreinte();

        SceauElectronique sceau = service().sceller(empreinte);

        assertThat(sceau.fournisseur()).isEqualTo(service().fournisseur());
        assertThat(sceau.empreinte()).isEqualTo(empreinte);
        assertThat(sceau.scelleLe()).isNotNull();
    }

    @Test
    @DisplayName("contrat — un sceau est valide sur l'empreinte qu'il scelle")
    void valideSurSonEmpreinte() {
        EmpreinteDuContenu empreinte = empreinte();

        VerificationDuSceau verification = service().verifier(empreinte, service().sceller(empreinte));

        assertThat(verification.valide()).isTrue();
    }

    @Test
    @DisplayName("contrat — un sceau est invalide sur toute autre empreinte : le contenu a changé")
    void invalideSurUnAutreContenu() {
        SceauElectronique sceau = service().sceller(empreinte());

        assertThat(service().verifier(empreinte(), sceau).valide()).isFalse();
    }

    @Test
    @DisplayName("contrat — deux sceaux ne se substituent pas l'un à l'autre")
    void sceauxDistincts() {
        EmpreinteDuContenu premiere = empreinte();
        EmpreinteDuContenu seconde = empreinte();
        SceauElectronique dePremiere = service().sceller(premiere);
        SceauElectronique deSeconde = service().sceller(seconde);

        assertThat(service().verifier(premiere, deSeconde).valide()).isFalse();
        assertThat(service().verifier(seconde, dePremiere).valide()).isFalse();
        assertThat(service().verifier(seconde, deSeconde).valide()).isTrue();
    }

    @Test
    @DisplayName("contrat — le sceau d'un autre fournisseur est refusé : seul celui qui l'a apposé le vérifie")
    void sceauDUnAutre() {
        EmpreinteDuContenu empreinte = empreinte();
        SceauElectronique etranger = new SceauElectronique("autre-fournisseur", empreinte, Optional.of("QUJD"), false,
                Instant.parse("2026-11-24T15:00:00Z"));

        assertThatThrownBy(() -> service().verifier(empreinte, etranger)).isInstanceOf(SceauDUnAutreFournisseur.class);
    }
}
