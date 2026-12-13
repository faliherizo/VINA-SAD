package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.EnrolerLeSecondFacteurALActivation;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.GererLeSecondFacteur;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

@DisplayName("Point d'entrée public de l'activation du compte du portail (US-643)")
class ActivationControllerTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");

    private final ActiverLeCompteDuPortail activation = mock(ActiverLeCompteDuPortail.class);
    private final EnrolerLeSecondFacteurALActivation enrolement = mock(EnrolerLeSecondFacteurALActivation.class);
    private final FreinDesTentatives frein = mock(FreinDesTentatives.class);
    private final AtomicReference<Instant> maintenant = new AtomicReference<>(MAINTENANT);
    private final ActivationController controleur = new ActivationController(activation, enrolement, frein,
            new Clock() {
                @Override
                public ZoneOffset getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(java.time.ZoneId zone) {
                    return this;
                }

                @Override
                public Instant instant() {
                    return maintenant.get();
                }
            });
    private final MockHttpServletRequest requete = new MockHttpServletRequest();

    private ActivationController.VueActivation activer(boolean impose) {
        when(activation.activer(any())).thenReturn(new ActiverLeCompteDuPortail.CompteActive("u7kq-3mpx-9w",
                NatureDInvitation.USAGER, impose, false));
        return controleur.activer(requete, new ActivationController.DemandeDActivation(" jeton ", "ABCD2345",
                LocalDate.of(1948, 5, 31), "un mot de passe assez long"));
    }

    @Test
    @DisplayName("freine par adresse et par empreinte du jeton, rend l'identifiant et retient le compte en session")
    void activer() {
        requete.setRemoteAddr("203.0.113.9");

        ActivationController.VueActivation vue = activer(true);

        assertThat(vue).isEqualTo(new ActivationController.VueActivation("u7kq-3mpx-9w", "USAGER", "IMPOSE"));
        verify(frein).exiger("203.0.113.9", "activation:" + EmpreinteDeSecret.de("jeton").hexadecimal());
        assertThat(requete.getSession(false).getAttribute(ActivationController.COMPTE_EN_ACTIVATION))
                .isEqualTo(new ActivationController.CompteEnActivation("u7kq-3mpx-9w",
                        MAINTENANT.plus(ActivationController.DUREE_DE_L_ENROLEMENT)));
        assertThat(activer(false).secondFacteur()).isEqualTo("PROPOSE");
    }

    @Test
    @DisplayName("US-645 : un compte repris qui a déjà son second facteur n'ouvre aucune session d'enrôlement")
    void secondFacteurInscrit() {
        when(activation.activer(any())).thenReturn(new ActiverLeCompteDuPortail.CompteActive("u7kq-3mpx-9w",
                NatureDInvitation.USAGER, true, true));

        ActivationController.VueActivation vue = controleur.activer(requete, new ActivationController
                .DemandeDActivation("jeton", "", LocalDate.of(1948, 5, 31), "un mot de passe assez long"));

        assertThat(vue).isEqualTo(new ActivationController.VueActivation("u7kq-3mpx-9w", "USAGER", "INSCRIT"));
        assertThat(requete.getSession(false)).isNull();
    }

    @Test
    @DisplayName("une session d'avant l'activation change d'identifiant; la demande ne montre aucun secret")
    void fixation() {
        MockHttpSession avant = new MockHttpSession();
        requete.setSession(avant);
        String identifiantAvant = avant.getId();

        activer(false);

        assertThat(requete.getSession(false).getId()).isNotEqualTo(identifiantAvant);
        assertThat(new ActivationController.DemandeDActivation("jeton", "ABCD2345", LocalDate.EPOCH, "secret")
                .toString()).doesNotContain("jeton=", "ABCD2345", "secret");
    }

    @Test
    @DisplayName("l'enrôlement vise le compte retenu, freine sa confirmation, puis clôt la session d'activation")
    void enrolement() {
        activer(true);
        GererLeSecondFacteur.Amorce amorce = new GererLeSecondFacteur.Amorce("SECRET", "otpauth://totp/x");
        when(enrolement.amorcer("u7kq-3mpx-9w")).thenReturn(amorce);
        when(enrolement.confirmer("u7kq-3mpx-9w", "123456")).thenReturn(List.of("SECOURS-1"));

        assertThat(controleur.amorcer(requete)).isSameAs(amorce);
        assertThat(controleur.confirmer(requete, new ActivationController.DemandeConfirmation("123456")))
                .containsExactly("SECOURS-1");

        verify(frein).exiger(requete.getRemoteAddr(), "u7kq-3mpx-9w");
        assertThat(requete.getSession(false).getAttribute(ActivationController.COMPTE_EN_ACTIVATION)).isNull();
        assertThatThrownBy(() -> controleur.amorcer(requete)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("sans activation, ou après quinze minutes, l'enrôlement est refusé")
    void sansActivation() {
        assertThatThrownBy(() -> controleur.amorcer(requete)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Reprenez depuis le lien");
        requete.setSession(new MockHttpSession());
        assertThatThrownBy(() -> controleur.amorcer(requete)).isInstanceOf(AccesRefuse.class);

        activer(true);
        maintenant.set(MAINTENANT.plus(ActivationController.DUREE_DE_L_ENROLEMENT));

        assertThatThrownBy(() -> controleur.confirmer(requete, new ActivationController.DemandeConfirmation("1")))
                .isInstanceOf(AccesRefuse.class);
        verify(enrolement, never()).amorcer(anyString());
        verify(enrolement, never()).confirmer(anyString(), eq("1"));
    }
}
