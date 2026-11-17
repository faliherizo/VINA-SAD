package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * L'implantation par défaut : celle qui s'applique quand personne n'a rien configuré.
 *
 * <p>Elle ne fait rien, et c'est précisément ce qu'il faut éprouver. Une valeur de repli qui
 * pointerait vers un fournisseur ferait dépendre l'ouverture de session d'un service que personne
 * n'a choisi — et ce genre de défaut ne produit aucune panne, seulement un envoi silencieux.
 */
class AucuneFederationTest {

    private final FournisseurDIdentite fournisseur = new AucuneFederation();

    @Test
    void elle_ne_se_declare_pas_configuree() {
        assertThat(fournisseur.estConfigure()).isFalse();
    }

    @Test
    void elle_n_offre_aucun_libelle_a_afficher() {
        // L'écran de connexion s'en sert pour décider s'il montre un bouton : un libellé vide est
        // ce qui fait qu'il n'en montre aucun.
        assertThat(fournisseur.libelle()).isEmpty();
    }

    @Test
    void elle_refuse_d_indiquer_ou_envoyer_la_personne() {
        // Échouer bruyamment plutôt que rendre une adresse vide : une redirection vers « » laisse
        // la personne sur une page blanche, sans rien à dire à qui l'aide.
        assertThatThrownBy(() -> fournisseur.adresseDAutorisation("etat"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Aucun fournisseur");
    }

    @Test
    void elle_n_atteste_aucune_identite() {
        /*
         * Le contrôle qui compte.
         *
         * L'adresse de retour existe même sans fédération configurée. Si ce défaut attestait quoi
         * que ce soit, la plateforme entière s'ouvrirait sur une adresse que personne ne croit
         * active.
         */
        assertThat(fournisseur.identifiantAtteste("un-code", "un-etat")).isEmpty();
        assertThat(fournisseur.identifiantAtteste(null, null)).isEmpty();
    }
}
