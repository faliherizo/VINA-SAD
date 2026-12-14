package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.AdresseDActivation;
import ca.vinaitsolution.telesoin.application.usager.AvisDeFusionParCourriel;
import ca.vinaitsolution.telesoin.application.usager.ExpediteurDesInvitationsParParametre;
import ca.vinaitsolution.telesoin.application.usager.RemettreLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParCourriel;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParTextoSimule;
import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Les canaux à distance des invitations au portail (US-644, ADR-0244). Le courriel suit le canal des notifications :
 * relais SMTP de l'établissement. Le texto n'a pas de fournisseur tant que l'organisme n'en a pas choisi (⛔ Q-638e) :
 * il se dit indisponible, et le démarrage l'écrit une fois au journal technique. En démonstration, un simulateur le
 * dépose dans la boîte Mailpit; une production refuse ce simulateur, pour qu'aucun établissement ne croie texter ses
 * usagers.
 *
 * <p>Une production, c'est le profil prod <strong>sans</strong> le jeu de démonstration (ADR-0265) : la démonstration
 * OVH tourne sous le profil prod — TLS, coffre, comptes séparés — mais porte le contexte Liquibase {@code demo}, que
 * nulle production ne charge (Devis 16.12, ADR-0086). Ses usagers sont fictifs; le simulateur y est admis (US-651).
 */
@Configuration
public class ConfigurationRemiseDesInvitations {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationRemiseDesInvitations.class);

    /** Les contextes Liquibase de l'instance : {@code demo} y nomme le jeu de démonstration. */
    static final String CONTEXTES = "spring.liquibase.contexts";

    /** Les réglages de l'environnement qui décident des canaux. */
    record Reglages(String canalDesNotifications, String expediteur, String texto, boolean production) {
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque réglage arrive par injection.
    public RemettreLInvitation remettreLInvitation(@Value("${telesoin.notifications.canal:aucun}") String canal,
                                                   @Value("${telesoin.notifications.expediteur:}") String expediteur,
                                                   @Value("${telesoin.invitations.texto:aucun}") String texto,
                                                   @Value("${telesoin.invitations.adresse-publique:}") String adresse,
                                                   ObjectProvider<JavaMailSender> relais,
                                                   ParametresDEtablissement parametres, Environment environnement) {
        Reglages reglages = new Reglages(canal, expediteur, texto, estUneProduction(environnement));
        JavaMailSender relaisConfigure = relais.getIfAvailable();
        List<MessagerieDesInvitations> messageries = List.of(courriel(reglages, relaisConfigure),
                texto(reglages, relaisConfigure));
        AdresseDActivation activation = new AdresseDActivation(adresse);
        if (!activation.estConfiguree()) {
            JOURNAL.warn("telesoin.invitations.adresse-publique est vide : les invitations au portail ne partent ni "
                    + "par courriel ni par texto; la lettre et la remise à l'écran restent offertes.");
        }
        return new RemettreLInvitation(messageries, activation, new ExpediteurDesInvitationsParParametre(parametres));
    }

    /**
     * US-647 : l'avis par courriel au titulaire d'un compte suspendu par une fusion de dossiers, par le même relais,
     * la même adresse publique et le même expéditeur que les invitations — aucun canal nouveau.
     */
    @Bean
    public AvisDeFusionParCourriel avisDeFusionParCourriel(
            @Value("${telesoin.notifications.canal:aucun}") String canal,
            @Value("${telesoin.notifications.expediteur:}") String expediteur,
            @Value("${telesoin.invitations.adresse-publique:}") String adresse, ObjectProvider<JavaMailSender> relais,
            ParametresDEtablissement parametres) {
        return new AvisDeFusionParCourriel(courriel(new Reglages(canal, expediteur, "aucun", false),
                relais.getIfAvailable()), new AdresseDActivation(adresse),
                new ExpediteurDesInvitationsParParametre(parametres));
    }

    /** Le profil prod sans le jeu de démonstration : une instance qui sert de vrais usagers (ADR-0086, ADR-0265). */
    static boolean estUneProduction(Environment environnement) {
        return environnement.acceptsProfiles(Profiles.of("prod"))
                && !porteLeJeuDeDemonstration(environnement.getProperty(CONTEXTES, ""));
    }

    /** Vrai si les contextes Liquibase nomment {@code demo}, quelle qu'en soit la casse ou la place dans la liste. */
    static boolean porteLeJeuDeDemonstration(String contextes) {
        return Arrays.stream(contextes.split(",")).map(String::strip).anyMatch("demo"::equalsIgnoreCase);
    }

    /** Le courriel, si le canal des notifications est le courriel et qu'un relais est configuré. */
    static MessagerieDesInvitations courriel(Reglages reglages, JavaMailSender relais) {
        if (!"courriel".equalsIgnoreCase(reglages.canalDesNotifications().strip()) || relais == null) {
            return new MessagerieDesInvitationsIndisponible(CanalDeRemise.COURRIEL);
        }
        return new MessagerieDesInvitationsParCourriel(relais, reglages.expediteur());
    }

    /** Le texto : indisponible par défaut, simulé en démonstration, jamais simulé en production. */
    static MessagerieDesInvitations texto(Reglages reglages, JavaMailSender relais) {
        String choix = reglages.texto().strip().toLowerCase(java.util.Locale.ROOT);
        if ("aucun".equals(choix)) {
            JOURNAL.warn("⛔ Aucun fournisseur de textos (Q-638e) : les invitations au portail ne partent pas par "
                    + "texto. telesoin.invitations.texto=simule ne vaut qu'en démonstration.");
            return new MessagerieDesInvitationsIndisponible(CanalDeRemise.TEXTO);
        }
        if (!"simule".equals(choix)) {
            throw new IllegalStateException("telesoin.invitations.texto=" + reglages.texto() + " : valeur inconnue. "
                    + "Valeurs admises : « aucun », ou « simule » hors production.");
        }
        return simulateur(reglages, relais);
    }

    private static MessagerieDesInvitations simulateur(Reglages reglages, JavaMailSender relais) {
        if (reglages.production()) {
            throw new IllegalStateException("telesoin.invitations.texto=simule est refusé avec le profil prod hors "
                    + "démonstration (contexte Liquibase demo absent) : un établissement croirait texter ses usagers "
                    + "alors que rien ne part (⛔ Q-638e).");
        }
        MessagerieDesInvitationsParTextoSimule simulateur = new MessagerieDesInvitationsParTextoSimule(relais,
                reglages.expediteur());
        if (!simulateur.estDisponible()) {
            throw new IllegalStateException("telesoin.invitations.texto=simule exige la boîte de démonstration : un "
                    + "relais SMTP (spring.mail.host) et une adresse d'expédition (telesoin.notifications.expediteur).");
        }
        return simulateur;
    }
}
