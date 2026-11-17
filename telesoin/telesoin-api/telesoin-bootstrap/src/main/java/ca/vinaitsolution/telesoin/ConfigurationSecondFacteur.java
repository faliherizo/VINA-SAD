package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.GererLeSecondFacteur;
import ca.vinaitsolution.telesoin.application.identite.GererLesQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDeSecret;
import ca.vinaitsolution.telesoin.infrastructure.securite.CalculTotpHmac;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.infrastructure.securite.GenerateurDEtatSecurise;
import ca.vinaitsolution.telesoin.infrastructure.securite.GenerateurDeSecretSecurise;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Second facteur d'authentification.
 *
 * <p>Aucun réglage : ni fournisseur à choisir, ni clef à obtenir. C'est l'intérêt du code temporel
 * face à un envoi par message texte — il ne dépend d'aucun tiers, ne coûte rien par personne, et
 * fonctionne là où le réseau cellulaire ne passe pas. En Abitibi-Témiscamingue, cette dernière
 * propriété n'est pas théorique.
 */
@Configuration
public class ConfigurationSecondFacteur {

    @Bean
    public CalculTotp calculTotp() {
        return new CalculTotpHmac();
    }

    @Bean
    public GenerateurDeSecret generateurDeSecret() {
        return new GenerateurDeSecretSecurise();
    }

    /**
     * État de fédération — même exigence d'imprévisibilité qu'un identifiant de session.
     *
     * <p>Déclaré ici, auprès de l'autre source d'aléa : les regrouper rend visible, en un seul
     * endroit, tout ce dont la sécurité dépend d'un tirage — et rend voyant le jour où l'un
     * d'eux serait remplacé par quelque chose de prévisible.
     */
    @Bean
    public GenerateurDEtat generateurDEtat() {
        return new GenerateurDEtatSecurise();
    }

    @Bean
    public GererLesQuestionsDeRecuperation gererLesQuestionsDeRecuperation(
            DepotQuestionsDeRecuperation depotQuestions, EmpreinteMotDePasse empreintes,
            Clock horloge) {
        return new GererLesQuestionsDeRecuperation(depotQuestions, empreintes, horloge);
    }

    @Bean
    public GererLeSecondFacteur gererLeSecondFacteur(DepotSecondsFacteurs depotFacteurs,
                                                     CalculTotp calcul,
                                                     GenerateurDeSecret generateur,
                                                     EmpreinteMotDePasse empreintes,
                                                     Clock horloge) {
        return new GererLeSecondFacteur(depotFacteurs, calcul, generateur, empreintes, horloge);
    }
}
