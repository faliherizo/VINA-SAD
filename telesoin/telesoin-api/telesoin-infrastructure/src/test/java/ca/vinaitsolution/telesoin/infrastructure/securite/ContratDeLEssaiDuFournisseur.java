package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur.Resultat;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur.Verification;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDuFournisseur;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link EssaiDuFournisseur} (ADR-0249, US-651) : face à un fournisseur joignable dont le secret est
 * fourni, l'essai réussit; un fournisseur injoignable ou un secret absent font échouer la vérification en cause sans
 * interrompre les suivantes, pour que l'écran d'exploitation montre tout ce qu'il faut corriger — jamais une exception.
 */
public abstract class ContratDeLEssaiDuFournisseur {

    /** L'essai, tel que la production le construit. */
    protected abstract EssaiDuFournisseur essai();

    /** Un fournisseur joignable, dont le secret est fourni. */
    protected abstract ConfigurationDeFederation configurationJoignable();

    /** Un fournisseur injoignable, dont le secret est fourni. */
    protected abstract ConfigurationDeFederation configurationInjoignable();

    /** Un fournisseur joignable, dont le secret n'est pas fourni au serveur. */
    protected abstract ConfigurationDeFederation configurationSansSecret();

    private static Verification verification(Resultat resultat, VerificationDuFournisseur code) {
        return resultat.verifications().stream().filter(verification -> verification.code() == code).findFirst()
                .orElseThrow(() -> new AssertionError("vérification absente : " + code));
    }

    @Test
    @DisplayName("contrat : un fournisseur joignable dont le secret est fourni passe toutes les vérifications")
    void reussi() {
        Resultat resultat = essai().essayer(configurationJoignable());

        assertThat(resultat.reussi()).isTrue();
        assertThat(resultat.verifications()).extracting(Verification::code).contains(
                VerificationDuFournisseur.DECOUVERTE, VerificationDuFournisseur.CLEFS_PUBLIEES,
                VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT);
    }

    @Test
    @DisplayName("contrat : un fournisseur injoignable échoue à la découverte, et les vérifications suivantes sont dites")
    void injoignable() {
        Resultat resultat = essai().essayer(configurationInjoignable());

        assertThat(resultat.reussi()).isFalse();
        assertThat(verification(resultat, VerificationDuFournisseur.DECOUVERTE).reussie()).isFalse();
        assertThat(verification(resultat, VerificationDuFournisseur.CLEFS_PUBLIEES).reussie()).isFalse();
        assertThat(verification(resultat, VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT).reussie()).isTrue();
    }

    @Test
    @DisplayName("contrat : un secret absent échoue seul; la découverte réussit")
    void sansSecret() {
        Resultat resultat = essai().essayer(configurationSansSecret());

        assertThat(resultat.reussi()).isFalse();
        assertThat(verification(resultat, VerificationDuFournisseur.DECOUVERTE).reussie()).isTrue();
        assertThat(verification(resultat, VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT).reussie()).isFalse();
    }
}
