package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.communication.EnregistrerUnAppareilDeSonnerie;
import ca.vinaitsolution.telesoin.application.communication.FaireSonnerLesAppareils;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.DepotAppareilsDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.PasserelleApnsVoip;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.PasserelleDeSonnerieSimulee;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.PasserelleFcm;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.SonnerieDesAppareils;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.DiffuseurTempsReel;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.SignauxPersonnels;
import ca.vinaitsolution.telesoin.infrastructure.web.AppelController;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * US-634 (ADR-0251) — la sonnerie des appels sur le téléphone de l'usager par notification poussée.
 *
 * <p>{@code telesoin.sonnerie.mode} choisit les passerelles : {@code simulee} (défaut — développement, démonstration,
 * essais : bac à sable en mémoire, aucun service externe) ou {@code reelle} (APNs VoIP et FCM; chaque réglage exigé est
 * vérifié au démarrage, qui échoue s'il manque). Les clés viennent de fichiers montés depuis le coffre, jamais du
 * dépôt.
 */
@Configuration
public class ConfigurationSonnerieDesAppels {

    /** Réglages de la voie iOS : adresse, équipe, clé et paquet. */
    record ReglagesApns(String adresse, String equipe, String identifiantDeCle, String fichierDeCle, String paquet) {
    }

    /** Réglages de la voie Android : adresse et fichier du compte de service. */
    record ReglagesFcm(String adresse, String compteDeService) {
    }

    @Bean
    public EnregistrerUnAppareilDeSonnerie enregistrerUnAppareilDeSonnerie(DepotAppareilsDeSonnerie appareils,
                                                                           DepotConsentements consentements,
                                                                           Clock horloge) {
        return new EnregistrerUnAppareilDeSonnerie(appareils, consentements, horloge);
    }

    @Bean
    public List<PasserelleDeSonnerie> passerellesDeSonnerie(
            @Value("${telesoin.sonnerie.mode:simulee}") String mode,
            @Value("${telesoin.sonnerie.apns.adresse:https://api.push.apple.com}") String apns,
            @Value("${telesoin.sonnerie.apns.equipe:}") String equipe,
            @Value("${telesoin.sonnerie.apns.identifiant-de-cle:}") String identifiantDeCle,
            @Value("${telesoin.sonnerie.apns.fichier-de-cle:}") String fichierDeCle,
            @Value("${telesoin.sonnerie.apns.paquet:ca.vinaitsolution.telesoin}") String paquet,
            @Value("${telesoin.sonnerie.fcm.adresse:https://fcm.googleapis.com}") String fcm,
            @Value("${telesoin.sonnerie.fcm.compte-de-service:}") String compteDeService, Clock horloge) {
        return passerelles(mode, new ReglagesApns(apns, equipe, identifiantDeCle, fichierDeCle, paquet),
                new ReglagesFcm(fcm, compteDeService), horloge);
    }

    static List<PasserelleDeSonnerie> passerelles(String mode, ReglagesApns apns, ReglagesFcm fcm, Clock horloge) {
        if ("simulee".equals(mode)) {
            return List.of(new PasserelleDeSonnerieSimulee(VoieDeSonnerie.APNS_VOIP),
                    new PasserelleDeSonnerieSimulee(VoieDeSonnerie.FCM));
        }
        if (!"reelle".equals(mode)) {
            throw new IllegalStateException("telesoin.sonnerie.mode : « simulee » ou « reelle », non « " + mode + " ».");
        }
        HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(5)).build();
        return List.of(
                new PasserelleApnsVoip(URI.create(apns.adresse()), new PasserelleApnsVoip.Fournisseur(
                        exige("telesoin.sonnerie.apns.equipe", apns.equipe()),
                        exige("telesoin.sonnerie.apns.identifiant-de-cle", apns.identifiantDeCle()),
                        exige("telesoin.sonnerie.apns.paquet", apns.paquet()),
                        PasserelleApnsVoip.cle(lire("telesoin.sonnerie.apns.fichier-de-cle", apns.fichierDeCle()))),
                        client, horloge),
                new PasserelleFcm(URI.create(fcm.adresse()), PasserelleFcm.CompteDeService.lire(
                        lire("telesoin.sonnerie.fcm.compte-de-service", fcm.compteDeService())), client, horloge));
    }

    private static String exige(String reglage, String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalStateException("Sonnerie réelle : le réglage " + reglage + " manque.");
        }
        return valeur.strip();
    }

    private static String lire(String reglage, String fichier) {
        try {
            return Files.readString(Path.of(exige(reglage, fichier)));
        } catch (IOException illisible) {
            throw new UncheckedIOException("Sonnerie réelle : " + reglage + " illisible.", illisible);
        }
    }

    @Bean
    public FaireSonnerLesAppareils faireSonnerLesAppareils(DepotAppareilsDeSonnerie appareils,
                                                           DepotConsentements consentements,
                                                           List<PasserelleDeSonnerie> passerellesDeSonnerie,
                                                           Clock horloge) {
        return new FaireSonnerLesAppareils(appareils, consentements, passerellesDeSonnerie, horloge);
    }

    /**
     * Deux fils et une file de cinq cents poussées : une voie lente ne retient jamais une requête, et une file pleine
     * abandonne la poussée (la veille temps réel et le relevé demeurent) plutôt que d'accumuler sans fin.
     */
    @Bean(destroyMethod = "shutdown")
    public ThreadPoolExecutor executeurDeLaSonnerie() {
        ThreadPoolExecutor executeur = new ThreadPoolExecutor(2, 2, 60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(500), Thread.ofPlatform().name("sonnerie-", 0).daemon().factory());
        executeur.allowCoreThreadTimeOut(true);
        return executeur;
    }

    @Bean
    public SonnerieDesAppareils sonnerieDesAppareils(FaireSonnerLesAppareils sonnerie,
                                                     CloisonnementDeLaBase cloisonnement,
                                                     ThreadPoolExecutor executeurDeLaSonnerie) {
        return new SonnerieDesAppareils(sonnerie, cloisonnement, executeurDeLaSonnerie);
    }

    @Bean
    public AppelController.Annonces annoncesDesAppels(DiffuseurTempsReel diffuseur, SignauxPersonnels signaux,
                                                      SonnerieDesAppareils sonnerieDesAppareils) {
        return new AppelController.Annonces(diffuseur, signaux, sonnerieDesAppareils);
    }
}
