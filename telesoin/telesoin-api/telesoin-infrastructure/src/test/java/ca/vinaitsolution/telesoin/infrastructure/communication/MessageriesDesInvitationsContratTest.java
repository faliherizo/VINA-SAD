package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;

/** Le contrat {@link ContratDeLaMessagerieDesInvitations} joué contre chaque implémentation du port (US-644). */
@DisplayName("Messageries des invitations : un même contrat pour chaque implémentation (US-644)")
class MessageriesDesInvitationsContratTest {

    /** Une implémentation sur relais d'essai, configurée ou non. */
    abstract static class SurRelais implements ContratDeLaMessagerieDesInvitations {

        final RelaisDEssai relais = new RelaisDEssai();

        @Override
        public void tomberEnPanne() {
            relais.tomberEnPanne();
        }

        @Override
        public List<String> remis() {
            return relais.textes();
        }
    }

    @Nested
    @DisplayName("courriel par le relais SMTP")
    class Courriel extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsParCourriel(relais,
                "telesoin@demonstration.invalid");

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return true;
        }
    }

    @Nested
    @DisplayName("courriel sans adresse d'expédition")
    class CourrielSansExpediteur extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsParCourriel(relais, " ");

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return false;
        }
    }

    @Nested
    @DisplayName("courriel sans relais")
    class CourrielSansRelais extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsParCourriel(null,
                "telesoin@demonstration.invalid");

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return false;
        }
    }

    @Nested
    @DisplayName("texto simulé dans la boîte de démonstration")
    class TextoSimule extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsParTextoSimule(relais,
                "telesoin@demonstration.invalid");

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return true;
        }
    }

    @Nested
    @DisplayName("texto simulé sans boîte")
    class TextoSimuleSansBoite extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsParTextoSimule(null, null);

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return false;
        }
    }

    @Nested
    @DisplayName("texto simulé sans adresse d'expédition")
    class TextoSimuleSansExpediteur extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsParTextoSimule(relais, "");

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return false;
        }
    }

    @Nested
    @DisplayName("courriel indisponible")
    class CourrielIndisponible extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsIndisponible(
                CanalDeRemise.COURRIEL);

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return false;
        }
    }

    @Nested
    @DisplayName("texto indisponible (⛔ fournisseur de l'organisme)")
    class TextoIndisponible extends SurRelais {

        private final MessagerieDesInvitations messagerie = new MessagerieDesInvitationsIndisponible(
                CanalDeRemise.TEXTO);

        @Override
        public MessagerieDesInvitations messagerie() {
            return messagerie;
        }

        @Override
        public boolean configuree() {
            return false;
        }
    }
}
