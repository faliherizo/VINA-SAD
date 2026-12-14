package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.CompteurDeTentatives;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.usager.AccordDeLaDemande;
import ca.vinaitsolution.telesoin.application.usager.AccordDeLaDemandeParFinalite;
import ca.vinaitsolution.telesoin.application.usager.AccorderLAccesDeLaDemande;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortail;
import ca.vinaitsolution.telesoin.application.usager.DelaiDesDemandesDAccesParParametre;
import ca.vinaitsolution.telesoin.application.usager.DelaisDesDemandesDAcces;
import ca.vinaitsolution.telesoin.application.usager.DeposerUneDemandeDAcces;
import ca.vinaitsolution.telesoin.application.usager.DureesDesInvitations;
import ca.vinaitsolution.telesoin.application.usager.EtablissementsDesDemandesDAcces;
import ca.vinaitsolution.telesoin.application.usager.GererLesDemandesDAcces;
import ca.vinaitsolution.telesoin.application.usager.ReemissionEnLibreService;
import ca.vinaitsolution.telesoin.application.usager.RemettreLInvitation;
import ca.vinaitsolution.telesoin.application.usager.SituationsDesUsagers;
import ca.vinaitsolution.telesoin.application.usager.TraiterLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.DepotDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.FichesParNaissance;
import ca.vinaitsolution.telesoin.infrastructure.securite.DefiAntiRobot;
import ca.vinaitsolution.telesoin.infrastructure.web.DemandesDAccesController;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * La demande d'accès au portail par l'usager (US-650, ADR-0244) : le dépôt public, la file de l'établissement, et
 * l'examen hors requête qui accepte une concordance unique.
 */
@Configuration
public class ConfigurationDemandesDAcces {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationDemandesDAcces.class);
    private static final int OCTETS_DE_CLE = 32;

    /** Les réglages de la porte publique : clé et difficulté du défi, limites du frein. */
    record Reglages(String cle, int difficulte, long validiteMinutes, FreinDesTentatives.Limite parAdresse,
                    FreinDesTentatives.Limite toutes) {
    }

    /** DYN-05 : le délai au bout duquel une demande non traitée s'efface, paramètre du module « usager ». */
    @Bean
    public DelaisDesDemandesDAcces delaisDesDemandesDAcces(ParametresDEtablissement parametres) {
        return new DelaiDesDemandesDAccesParParametre(parametres);
    }

    @Bean
    public AccordDeLaDemande accordDeLaDemande(ConsulterLesReferentiels referentiels,
                                               DepotDeclarationsDeConsentement declarations, Clock horloge) {
        return new AccordDeLaDemandeParFinalite(referentiels, declarations, horloge, UUID::randomUUID);
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public AccorderLAccesDeLaDemande accorderLAccesDeLaDemande(DepotDemandesDAcces demandes,
                                                               DepotInvitationsAuPortailDeLUsager invitations,
                                                               DepotComptes comptes, AccordDeLaDemande accord,
                                                               ConsentementAuPortail consentement,
                                                               DureesDesInvitations durees, AleaDesInvitations alea,
                                                               ReemissionEnLibreService libreService,
                                                               Clock horloge, RemettreLInvitation remettre,
                                                               SituationsDesUsagers situations) {
        return new AccorderLAccesDeLaDemande(new AccorderLAccesDeLaDemande.Sources(demandes, invitations, comptes),
                new AccorderLAccesDeLaDemande.Regles(accord, consentement, durees, alea, libreService, horloge,
                        situations),
                remettre);
    }

    @Bean
    public DeposerUneDemandeDAcces deposerUneDemandeDAcces(DepotDemandesDAcces demandes,
                                                           DelaisDesDemandesDAcces delais, Clock horloge) {
        return new DeposerUneDemandeDAcces(demandes, delais, horloge, UUID::randomUUID);
    }

    @Bean
    public GererLesDemandesDAcces gererLesDemandesDAcces(DepotDemandesDAcces demandes, DepotUsagers usagers,
                                                         AccorderLAccesDeLaDemande accorder, Clock horloge) {
        return new GererLesDemandesDAcces(demandes, usagers, accorder, horloge);
    }

    @Bean
    public TraiterLesDemandesDAcces traiterLesDemandesDAcces(DepotDemandesDAcces demandes, FichesParNaissance fiches,
                                                             GererLesDemandesDAcces gerer, Clock horloge) {
        return new TraiterLesDemandesDAcces(demandes, fiches, gerer, horloge);
    }

    @Bean
    public EtablissementsDesDemandesDAcces etablissementsDesDemandesDAcces(DepotEtablissements etablissements) {
        return new EtablissementsDesDemandesDAcces(etablissements);
    }

    /**
     * Le défi anti-robot et le frein des envois. Le frein est une instance à part, non un second bean du type : le
     * frein des connexions s'injecte par son type, et ses limites ne sont pas celles d'un formulaire public.
     */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque réglage arrive par injection.
    public DemandesDAccesController.Garde gardeDesDemandesDAcces(
            CompteurDeTentatives compteur, Clock horloge,
            @Value("${telesoin.demandes-d-acces.cle-du-defi:}") String cle,
            @Value("${telesoin.demandes-d-acces.difficulte:16}") int difficulte,
            @Value("${telesoin.demandes-d-acces.validite-minutes:10}") long validite,
            @Value("${telesoin.demandes-d-acces.frein.adresse-envois:5}") int parAdresse,
            @Value("${telesoin.demandes-d-acces.frein.adresse-fenetre-minutes:60}") long fenetreAdresse,
            @Value("${telesoin.demandes-d-acces.frein.toutes-envois:500}") int toutes,
            @Value("${telesoin.demandes-d-acces.frein.toutes-fenetre-minutes:60}") long fenetreToutes) {
        return garde(new Reglages(cle, difficulte, validite,
                new FreinDesTentatives.Limite(parAdresse, Duration.ofMinutes(fenetreAdresse)),
                new FreinDesTentatives.Limite(toutes, Duration.ofMinutes(fenetreToutes))), compteur, horloge);
    }

    static DemandesDAccesController.Garde garde(Reglages reglages, CompteurDeTentatives compteur, Clock horloge) {
        DefiAntiRobot defi = new DefiAntiRobot(cle(reglages.cle()),
                new DefiAntiRobot.Regles(reglages.difficulte(), Duration.ofMinutes(reglages.validiteMinutes())),
                compteur, horloge);
        return new DemandesDAccesController.Garde(defi,
                new FreinDesTentatives(compteur, reglages.parAdresse(), reglages.toutes()));
    }

    /**
     * La clé de signature des défis. Absente, une clé aléatoire par instance : un défi émis par une instance n'est
     * alors admis que par elle. Avec plusieurs instances, la clé partagée vient du coffre.
     */
    static byte[] cle(String encodee) {
        if (encodee == null || encodee.isBlank()) {
            JOURNAL.warn("telesoin.demandes-d-acces.cle-du-defi est vide : clé aléatoire propre à cette instance. "
                    + "Avec plusieurs instances, la définir (32 caractères au moins) pour toutes.");
            byte[] cle = new byte[OCTETS_DE_CLE];
            new SecureRandom().nextBytes(cle);
            return cle;
        }
        byte[] cle = encodee.strip().getBytes(StandardCharsets.UTF_8);
        if (cle.length < OCTETS_DE_CLE) {
            throw new IllegalStateException("telesoin.demandes-d-acces.cle-du-defi : au moins 32 caractères.");
        }
        return cle;
    }
}
