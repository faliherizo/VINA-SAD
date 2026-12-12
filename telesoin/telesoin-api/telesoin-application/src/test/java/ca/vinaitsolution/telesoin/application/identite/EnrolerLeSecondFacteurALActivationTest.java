package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Enrôlement du second facteur à l'activation du compte du portail (US-643)")
class EnrolerLeSecondFacteurALActivationTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");

    private final AuthentificationEnMemoire memoire = new AuthentificationEnMemoire();
    private final EnrolerLeSecondFacteurALActivation enrolement = new EnrolerLeSecondFacteurALActivation(
            memoire.comptes, new GererLeSecondFacteur(memoire.facteurs, AuthentificationEnMemoire.CALCUL,
                    AuthentificationEnMemoire.GENERATEUR, AuthentificationEnMemoire.EMPREINTES,
                    Clock.fixed(MAINTENANT, ZoneOffset.UTC)));

    private void ouvrir(String identifiant, boolean actif) {
        CompteUtilisateur compte = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant,
                "00000643-0000-4000-8000-000000000001", IdentifiantEtablissement.capitaleNationale(), "Rita Tremblay",
                Set.of(Role.ROLE_TS_USAGER), "empreinte", false), MAINTENANT);
        if (!actif) {
            compte.desactiver();
        }
        memoire.comptes.enregistrer(compte);
    }

    @Test
    @DisplayName("le facteur s'inscrit sous l'identifiant de connexion, celui que la connexion relit, non sous la fiche")
    void sousLIdentifiantDeConnexion() {
        ouvrir("u7kq-3mpx-9w", true);

        GererLeSecondFacteur.Amorce amorce = enrolement.amorcer("u7kq-3mpx-9w");
        List<String> secours = enrolement.confirmer("u7kq-3mpx-9w",
                AuthentificationEnMemoire.codeDe(MAINTENANT, 0));

        assertThat(amorce.adresseOtpauth()).contains("u7kq-3mpx-9w").doesNotContain("00000643");
        assertThat(secours).isNotEmpty();
        assertThat(memoire.facteurs.parCompte("u7kq-3mpx-9w")).hasValueSatisfying(facteur ->
                assertThat(facteur.estActif()).isTrue());
        assertThat(memoire.facteurs.parCompte("00000643-0000-4000-8000-000000000001")).isEmpty();
    }

    @Test
    @DisplayName("sans compte actif retenu, aucune inscription : reprendre depuis le lien")
    void sansCompte() {
        ouvrir("desactive-00-aa", false);

        assertThatThrownBy(() -> enrolement.amorcer("inconnu")).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Reprenez depuis le lien");
        assertThatThrownBy(() -> enrolement.confirmer("desactive-00-aa", "123456")).isInstanceOf(AccesRefuse.class);
    }
}
